package com.amitxd.glasstoggle.adb;

import android.content.Context;
import android.content.pm.PackageInfo;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

public final class AppUpdater {
    private static final String LATEST_RELEASE_URL =
            "https://api.github.com/repos/amitxd75/ReColor/releases/latest";
    private static final String TMP_INSTALL_PATH = "/data/local/tmp/recolor-update.apk";
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "recolor-updater");
        t.setDaemon(true);
        return t;
    });

    public static final class ReleaseInfo {
        public final String tagName;
        public final String notes;
        public final String apkUrl;
        public final long apkSize;

        public ReleaseInfo(String tagName, String notes, String apkUrl, long apkSize) {
            this.tagName = tagName;
            this.notes = notes;
            this.apkUrl = apkUrl;
            this.apkSize = apkSize;
        }
    }

    public interface CheckCallback {
        void onResult(ReleaseInfo info, boolean hasUpdate, String error);
    }

    public interface DownloadProgress {
        void onProgress(int percent);
    }

    public interface DownloadCallback {
        void onDone(File apkFile, String error);
    }

    private AppUpdater() {}

    public static String currentVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName == null ? "0.0.0" : pi.versionName;
        } catch (Throwable ignored) {
            return "0.0.0";
        }
    }

    public static void checkLatestAsync(final Context ctx, final CheckCallback cb) {
        final String current = currentVersion(ctx);
        WORKER.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(LATEST_RELEASE_URL).openConnection();
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(15000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "ReColor/" + current);
                int code = conn.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    throw new IOException("HTTP " + code);
                }
                String json = readAll(conn.getInputStream());
                JSONObject obj = new JSONObject(json);
                String tag = obj.optString("tag_name", "").trim();
                String body = obj.optString("body", "").trim();
                JSONArray assets = obj.optJSONArray("assets");
                String apkUrl = "";
                long apkSize = 0L;
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a == null) continue;
                        String name = a.optString("name", "");
                        if (name.endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url", "");
                            apkSize = a.optLong("size", 0L);
                            break;
                        }
                    }
                }
                if (tag.isEmpty() || apkUrl.isEmpty()) {
                    throw new IOException("No APK asset found in latest release");
                }
                ReleaseInfo info = new ReleaseInfo(tag, body, apkUrl, apkSize);
                boolean newer = isNewer(tag, current);
                if (cb != null) cb.onResult(info, newer, null);
            } catch (Throwable t) {
                if (cb != null) cb.onResult(null, false, t.getMessage() == null ? "Check failed" : t.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    public static void downloadApkAsync(final Context ctx, final ReleaseInfo info,
                                        final DownloadProgress progress, final DownloadCallback cb) {
        final Context appCtx = ctx.getApplicationContext();
        WORKER.execute(() -> {
            File dir = appCtx.getExternalCacheDir();
            if (dir == null) dir = appCtx.getCacheDir();
            File out = new File(dir, "recolor-update.apk");
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(info.apkUrl).openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(45000);
                conn.setInstanceFollowRedirects(true);
                int code = conn.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    throw new IOException("HTTP " + code);
                }
                long total = info.apkSize > 0 ? info.apkSize : conn.getContentLengthLong();
                long downloaded = 0L;
                int lastPct = -1;
                byte[] buf = new byte[16384];
                try (InputStream in = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(out)) {
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        fos.write(buf, 0, n);
                        downloaded += n;
                        if (progress != null && total > 0) {
                            int pct = (int) Math.min(100L, (downloaded * 100L) / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                progress.onProgress(pct);
                            }
                        }
                    }
                }
                if (out.length() == 0L) {
                    throw new IOException("Downloaded file is empty");
                }
                out.setReadable(true, false);
                if (cb != null) cb.onDone(out, null);
            } catch (Throwable t) {
                out.delete();
                if (cb != null) cb.onDone(null, t.getMessage() == null ? "Download failed" : t.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    public static void installAsync(final Context ctx, final File apkFile,
                                    final GlassRunner.ProgressListener progress,
                                    final GlassRunner.Callback cb) {
        String src = apkFile.getAbsolutePath().replace("'", "'\\''");
        String cmd = "set -e\n"
                + "if [ ! -f '" + src + "' ]; then echo '[ERR] Missing update APK'; exit 1; fi\n"
                + "cp '" + src + "' '" + TMP_INSTALL_PATH + "'\n"
                + "chmod 644 '" + TMP_INSTALL_PATH + "'\n"
                + "rm -f '" + src + "'\n"
                + "PKG='" + ctx.getPackageName() + "'\n"
                + "(nohup sh -c \"sleep 1 && pm install -r '" + TMP_INSTALL_PATH + "' && rm -f '" + TMP_INSTALL_PATH + "' && am start -n $PKG/.MainActivity\" >/dev/null 2>&1 &)\n"
                + "echo '[OK] Installing update…'\n";
        GlassRunner.runStepsAsync(
                ctx.getApplicationContext(),
                new String[]{"Installing update"},
                new String[]{cmd},
                new int[]{60},
                null,
                progress,
                null,
                (ok, msg) -> {
                    if (cb != null) {
                        cb.onDone(ok, ok ? "Installing update — ReColor will restart…" : msg);
                    }
                });
    }

    public static boolean isNewer(String remoteTag, String currentVersion) {
        int[] r = parseSemver(remoteTag);
        int[] c = parseSemver(currentVersion);
        int len = Math.max(r.length, c.length);
        for (int i = 0; i < len; i++) {
            int rv = i < r.length ? r[i] : 0;
            int cv = i < c.length ? c[i] : 0;
            if (rv != cv) return rv > cv;
        }
        return false;
    }

    private static int[] parseSemver(String raw) {
        if (raw == null) return new int[]{0};
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int dash = s.indexOf('-');
        if (dash >= 0) s = s.substring(0, dash);
        String[] parts = s.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException ignored) {
                out[i] = 0;
            }
        }
        return out;
    }

    private static String readAll(InputStream in) throws IOException {
        try (InputStream is = in; ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            return bos.toString(StandardCharsets.UTF_8.name());
        }
    }
}
