package com.amitxd.glasstoggle.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.amitxd.glasstoggle.adb.RootRunner;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FeaturePinStore {
    private static final String DB_PATH = "/data/system/config_feature.db";
    private static final String BAK_PATH = "/data/system/config_feature.db.recolor_bak";
    private static final long IO_TIMEOUT_SEC = 10;

    private static final String SQL_CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS recolor_pinned ("
                    + "featurename TEXT PRIMARY KEY, "
                    + "parameters TEXT, "
                    + "lists TEXT)";

    private static final String SQL_TRIGGER_DELETE =
            "CREATE TRIGGER recolor_keep_after_delete "
                    + "AFTER DELETE ON app_feature "
                    + "WHEN EXISTS (SELECT 1 FROM recolor_pinned p WHERE p.featurename = OLD.featurename) "
                    + " AND NOT EXISTS (SELECT 1 FROM app_feature WHERE featurename = OLD.featurename) "
                    + "BEGIN "
                    + "  INSERT INTO app_feature (featurename, parameters, lists) "
                    + "  SELECT p.featurename, p.parameters, p.lists "
                    + "  FROM recolor_pinned p "
                    + "  WHERE p.featurename = OLD.featurename; "
                    + "END";

    private static final String SQL_TRIGGER_INSERT =
            "CREATE TRIGGER recolor_override_after_insert "
                    + "AFTER INSERT ON app_feature "
                    + "WHEN EXISTS ( "
                    + "  SELECT 1 FROM recolor_pinned p "
                    + "  WHERE p.featurename = NEW.featurename "
                    + "    AND (p.parameters IS NOT NEW.parameters OR p.lists IS NOT NEW.lists) "
                    + ") "
                    + "BEGIN "
                    + "  DELETE FROM app_feature WHERE featurename = NEW.featurename AND _id != NEW._id; "
                    + "  UPDATE app_feature "
                    + "  SET parameters = (SELECT p.parameters FROM recolor_pinned p WHERE p.featurename = NEW.featurename), "
                    + "      lists      = (SELECT p.lists      FROM recolor_pinned p WHERE p.featurename = NEW.featurename) "
                    + "  WHERE _id = NEW._id; "
                    + "END";

    private FeaturePinStore() {}

    public static List<String> syncPinned(Context ctx, Map<String, String> pinFeatures,
                                          Set<String> unpinFeatures, boolean fullReset,
                                          RootRunner.LogListener logger) {
        List<String> pruned = new ArrayList<>();
        if (!fullReset && (pinFeatures == null || pinFeatures.isEmpty())
                && (unpinFeatures == null || unpinFeatures.isEmpty())) {
            return pruned;
        }
        File workFile = new File(ctx.getFilesDir(), "config_feature_work.db");
        String workPath = workFile.getAbsolutePath();
        int uid = ctx.getApplicationInfo().uid;

        String pullScript = "if [ ! -f '" + BAK_PATH + "' ]; then "
                + "cp -p '" + DB_PATH + "' '" + BAK_PATH + "' && echo '[BAK] Saved config_feature.db backup'; fi\n"
                + "cp '" + DB_PATH + "' '" + workPath + "' && "
                + "chown " + uid + ":" + uid + " '" + workPath + "' && "
                + "chmod 600 '" + workPath + "'\n";
        RootRunner.ShellResult pullRes = RootRunner.execShell(true, pullScript, IO_TIMEOUT_SEC, logger);
        if (pullRes.timedOut || pullRes.exitCode != 0 || !workFile.exists()) {
            emit(logger, "[ERR] Failed to stage config_feature.db for persistence");
            return null;
        }

        boolean dbOk = false;
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(workPath, null, SQLiteDatabase.OPEN_READWRITE);
            db.beginTransaction();
            try {
                if (fullReset) {
                    db.execSQL("DROP TRIGGER IF EXISTS recolor_keep_after_delete");
                    db.execSQL("DROP TRIGGER IF EXISTS recolor_override_after_insert");
                    db.execSQL("DROP TABLE IF EXISTS recolor_pinned");
                } else {
                    db.execSQL(SQL_CREATE_TABLE);
                    Set<String> valid = new HashSet<>();
                    for (Tweak t : TweakCatalog.allRootTweaks()) {
                        for (String f : t.features) valid.add(f);
                    }
                    try (Cursor c = db.rawQuery("SELECT featurename FROM recolor_pinned", null)) {
                        while (c.moveToNext()) {
                            String name = c.getString(0);
                            if (name != null && !valid.contains(name)) pruned.add(name);
                        }
                    }
                    for (String stale : pruned) {
                        db.execSQL("DELETE FROM recolor_pinned WHERE featurename = ?", new Object[]{stale});
                        db.execSQL("DELETE FROM app_feature WHERE featurename = ?", new Object[]{stale});
                    }
                    if (unpinFeatures != null) {
                        for (String f : unpinFeatures) {
                            db.execSQL("DELETE FROM recolor_pinned WHERE featurename = ?", new Object[]{f});
                        }
                    }
                    if (pinFeatures != null) {
                        for (Map.Entry<String, String> e : pinFeatures.entrySet()) {
                            String param = e.getValue() == null ? "" : e.getValue();
                            db.execSQL("INSERT OR REPLACE INTO recolor_pinned (featurename, parameters, lists) VALUES (?, ?, ?)",
                                    new Object[]{e.getKey(), param, "[]"});
                        }
                    }
                    db.execSQL("DROP TRIGGER IF EXISTS recolor_keep_after_delete");
                    db.execSQL(SQL_TRIGGER_DELETE);
                    db.execSQL("DROP TRIGGER IF EXISTS recolor_override_after_insert");
                    db.execSQL(SQL_TRIGGER_INSERT);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }

            try (Cursor c = db.rawQuery("PRAGMA integrity_check", null)) {
                dbOk = c.moveToFirst() && "ok".equalsIgnoreCase(c.getString(0));
            }
        } catch (Throwable t) {
            emit(logger, "[ERR] SQLite pin error: " + t.getMessage());
            dbOk = false;
        } finally {
            if (db != null) db.close();
        }

        if (!dbOk) {
            emit(logger, "[ERR] DB integrity check failed; aborting writeback");
            workFile.delete();
            return null;
        }

        String pushScript = "cp '" + workPath + "' '" + DB_PATH + "' && "
                + "chown system:system '" + DB_PATH + "' && "
                + "chmod 660 '" + DB_PATH + "' && "
                + "restorecon '" + DB_PATH + "' >/dev/null 2>&1 || true\n"
                + "sync\n";
        RootRunner.ShellResult pushRes;
        try {
            pushRes = RootRunner.execShell(true, pushScript, IO_TIMEOUT_SEC, logger);
        } finally {
            workFile.delete();
        }
        if (pushRes.timedOut || pushRes.exitCode != 0) {
            emit(logger, "[ERR] Failed to write config_feature.db back");
            return null;
        }
        if (fullReset) {
            emit(logger, "[PIN] Removed boot persistence triggers");
        } else {
            if (!pruned.isEmpty()) {
                emit(logger, "[DEL] Pruned " + pruned.size() + " deprecated pinned flag(s)");
            }
            int pinned = pinFeatures == null ? 0 : pinFeatures.size();
            int unpinned = unpinFeatures == null ? 0 : unpinFeatures.size();
            emit(logger, "[PIN] Persisted +" + pinned + " / -" + unpinned + " flag(s) across reboots");
        }
        return pruned;
    }

    private static void emit(RootRunner.LogListener logger, String line) {
        if (logger != null) logger.onLine(line);
    }
}
