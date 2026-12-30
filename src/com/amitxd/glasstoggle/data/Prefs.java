package com.amitxd.glasstoggle.data;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String NAME = "glass_prefs";
    private static final String KEY_ENABLED = "glass_enabled";
    private static final String KEY_PAIRED = "adb_paired";
    private static final String KEY_AUTO_BOOT = "auto_boot";
    private static final String KEY_ANIM_LEVEL = "root_anim_level";
    private static final String KEY_PERSIST_PIN = "root_persist_pin";
    private static final String KEY_NEW_UNLOCK_ANIM = "root_new_unlock_anim";

    private Prefs() {}

    private static SharedPreferences sp(Context ctx) {
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean isBootTargetEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_ENABLED, false);
    }

    public static void setBootTargetEnabled(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_ENABLED, val).commit();
    }

    public static boolean isPaired(Context ctx) {
        return sp(ctx).getBoolean(KEY_PAIRED, false);
    }

    public static void setPaired(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_PAIRED, val).commit();
    }

    public static boolean isAutoBootEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_AUTO_BOOT, true);
    }

    public static void setAutoBootEnabled(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_AUTO_BOOT, val).commit();
    }

    public static int getAnimLevel(Context ctx) {
        return sp(ctx).getInt(KEY_ANIM_LEVEL, 3);
    }

    public static void setAnimLevel(Context ctx, int level) {
        sp(ctx).edit().putInt(KEY_ANIM_LEVEL, level).commit();
    }

    public static boolean isPersistPinEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_PERSIST_PIN, false);
    }

    public static void setPersistPinEnabled(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_PERSIST_PIN, val).commit();
    }

    public static boolean isNewUnlockAnimEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_NEW_UNLOCK_ANIM, true);
    }

    public static void setNewUnlockAnimEnabled(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_NEW_UNLOCK_ANIM, val).commit();
    }

    public static boolean getOpt(Context ctx, String key, boolean def) {
        return sp(ctx).getBoolean(key, def);
    }

    public static void setOpt(Context ctx, String key, boolean val) {
        sp(ctx).edit().putBoolean(key, val).commit();
    }
}
