package com.amitxd.glasstoggle.adb;

import android.content.Context;
import com.amitxd.glasstoggle.data.HiddenAppCatalog;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class HiddenAppRunner {
    private static final long CHECK_TIMEOUT_SEC = 8;
    private static final long ACTION_TIMEOUT_SEC = 120;
    private static final long MOUNT_TIMEOUT_SEC = 16;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "recolor-hidden-apps");
        t.setDaemon(true);
        return t;
    });

    public static final class HiddenAppState {
        public final boolean installed;
        public final boolean libsPresent;
        public final boolean helperInstalled;
        public final boolean featureMounted;
        public final boolean romApkExists;
        public final boolean featureXmlExists;

        public HiddenAppState(boolean installed, boolean libsPresent, boolean helperInstalled,
                              boolean featureMounted, boolean romApkExists, boolean featureXmlExists) {
            this.installed = installed;
            this.libsPresent = libsPresent;
            this.helperInstalled = helperInstalled;
            this.featureMounted = featureMounted;
            this.romApkExists = romApkExists;
            this.featureXmlExists = featureXmlExists;
        }
    }

    private HiddenAppRunner() {}

    public static HiddenAppState readState(HiddenAppCatalog.HiddenApp app) {
        final StringBuilder sb = new StringBuilder();
        String script = "INST=0; LIBS=0; HELP=0; FEAT=0; ROM=0; XML=0\n"
                + "[ -f \"" + app.romApkPath + "\" ] && ROM=1\n"
                + "[ -f \"" + HiddenAppCatalog.OPLUS_FEATURE_XML + "\" ] && XML=1\n"
                + "P=$(pm path \"" + app.pkg + "\" 2>/dev/null | head -n 1 | cut -d: -f2)\n"
                + "if [ -n \"$P\" ]; then INST=1; D=$(dirname \"$P\"); [ -d \"$D/lib/arm64\" ] && [ -n \"$(ls -A \"$D/lib/arm64\" 2>/dev/null)\" ] && LIBS=1; fi\n"
                + "if [ -z \"" + app.helperPkg + "\" ] || [ -n \"$(pm path \"" + app.helperPkg + "\" 2>/dev/null)\" ]; then HELP=1; fi\n"
                + "if [ \"$XML\" = \"1\" ] && [ -n \"" + app.oplusFeature + "\" ] && grep -q \"" + app.oplusFeature + "\" /proc/1/root" + HiddenAppCatalog.OPLUS_FEATURE_XML + " 2>/dev/null; then FEAT=1; fi\n"
                + "echo \"$INST|$LIBS|$HELP|$FEAT|$ROM|$XML\"\n";
        RootRunner.ShellResult res = RootRunner.execShell(true, script, CHECK_TIMEOUT_SEC, line -> {
            if (sb.length() == 0 && line.contains("|")) sb.append(line.trim());
        });
        if (res.timedOut || res.exitCode != 0 || sb.length() == 0) {
            return new HiddenAppState(false, false, false, false, false, false);
        }
        String[] parts = sb.toString().split("\\|");
        if (parts.length < 6) {
            return new HiddenAppState(false, false, false, false, false, false);
        }
        return new HiddenAppState(
                "1".equals(parts[0]),
                "1".equals(parts[1]),
                "1".equals(parts[2]),
                "1".equals(parts[3]),
                "1".equals(parts[4]),
                "1".equals(parts[5])
        );
    }

    public static void install(final Context ctx,
                               final HiddenAppCatalog.HiddenApp app,
                               final RootRunner.LogListener logger,
                               final GlassRunner.Callback cb) {
        WORKER.execute(() -> {
            File tmpHelper = null;
            String helperStage = "";
            if (app.helperPkg != null && !app.helperPkg.isEmpty()
                    && app.helperUrl != null && !app.helperUrl.isEmpty()
                    && !isPackageInstalled(app.helperPkg)) {
                try {
                    if (logger != null) logger.onLine("[DL] Fetching " + app.helperLabel + "...");
                    tmpHelper = downloadAndVerify(ctx, app.helperUrl, app.helperPkg + ".apk", app.helperSha256);
                    helperStage = tmpHelper.getAbsolutePath();
                    if (logger != null) logger.onLine("[OK] Verified download");
                } catch (Exception e) {
                    if (logger != null) logger.onLine("[WARN] Helper download failed: " + e.getMessage());
                }
            }
            String helperInstallBlock = "";
            if (app.helperPkg != null && !app.helperPkg.isEmpty()) {
                helperInstallBlock = "if [ -z \"$(pm path \"" + app.helperPkg + "\" 2>/dev/null)\" ]; then\n"
                        + (!helperStage.isEmpty()
                                ? "  echo \"[INSTALL] " + app.helperPkg + "...\"\n"
                                        + "  cp \"" + helperStage + "\" \"/data/local/tmp/" + app.helperPkg + ".apk\"\n"
                                        + "  chmod 644 \"/data/local/tmp/" + app.helperPkg + ".apk\"\n"
                                        + "  pm install -r --user 0 \"/data/local/tmp/" + app.helperPkg + ".apk\"\n"
                                        + "  rm -f \"/data/local/tmp/" + app.helperPkg + ".apk\"\n"
                                : "  echo \"[WARN] Missing helper: " + app.helperPkg + "\"\n")
                        + "fi\n"
                        + "if [ -n \"$(pm path \"" + app.helperPkg + "\" 2>/dev/null)\" ]; then\n"
                        + "  pm grant \"" + app.helperPkg + "\" android.permission.READ_MEDIA_IMAGES >/dev/null 2>&1 || true\n"
                        + "  echo \"[OK] Helper ready: " + app.helperPkg + "\"\n"
                        + "fi\n";
            }
            String script = "set -e\n"
                    + "if [ ! -f \"" + app.romApkPath + "\" ]; then echo \"[ERR] Missing " + app.romApkPath + "\"; exit 1; fi\n"
                    + "echo \"[INSTALL] " + app.pkg + "...\"\n"
                    + "pm install -r --user 0 \"" + app.romApkPath + "\"\n"
                    + "P=$(pm path \"" + app.pkg + "\" | head -n 1 | cut -d: -f2)\n"
                    + "if [ -z \"$P\" ]; then echo \"[ERR] Failed to resolve installed APK path\"; exit 1; fi\n"
                    + "D=$(dirname \"$P\")\n"
                    + "if [ -d \"" + app.romLibDir + "\" ] && [ -n \"$(ls -A \"" + app.romLibDir + "\"/*.so 2>/dev/null)\" ]; then\n"
                    + "  echo \"[LIBS] Copying native libs...\"\n"
                    + "  mkdir -p \"$D/lib/arm64\"\n"
                    + "  cp -a \"" + app.romLibDir + "\"/*.so \"$D/lib/arm64/\"\n"
                    + "  chmod 755 \"$D/lib\" \"$D/lib/arm64\"\n"
                    + "  chmod 644 \"$D/lib/arm64\"/*.so\n"
                    + "  chcon -R u:object_r:apk_data_file:s0 \"$D/lib\"\n"
                    + "  chown -R system:system \"$D/lib\"\n"
                    + "fi\n"
                    + "pm grant com.coloros.colordirectservice android.permission.READ_MEDIA_IMAGES >/dev/null 2>&1 || true\n"
                    + helperInstallBlock
                    + "am force-stop \"" + app.pkg + "\" >/dev/null 2>&1 || true\n"
                    + "echo \"[OK] " + app.title + " ready\"\n";
            RootRunner.ShellResult res = RootRunner.execShell(true, script, ACTION_TIMEOUT_SEC, logger);
            if (tmpHelper != null) tmpHelper.delete();
            boolean ok = !res.timedOut && res.exitCode == 0;
            if (cb != null) {
                cb.onDone(ok, ok ? app.title + " installed" : "Install failed (see Logs)");
            }
        });
    }

    private static boolean isPackageInstalled(String pkg) {
        final StringBuilder sb = new StringBuilder();
        RootRunner.ShellResult res = RootRunner.execShell(true, "pm path \"" + pkg + "\" 2>/dev/null | head -n 1", CHECK_TIMEOUT_SEC, line -> {
            if (sb.length() == 0 && line.startsWith("package:")) sb.append(line.trim());
        });
        return !res.timedOut && res.exitCode == 0 && sb.length() > 0;
    }

    private static File downloadAndVerify(Context ctx, String urlStr, String outName, String expectedSha256) throws Exception {
        File out = new File(ctx.getCacheDir(), outName);
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        int code = conn.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            conn.disconnect();
            throw new IOException("HTTP " + code);
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] buf = new byte[16384];
        try (InputStream in = conn.getInputStream();
             FileOutputStream fos = new FileOutputStream(out)) {
            int n;
            while ((n = in.read(buf)) != -1) {
                fos.write(buf, 0, n);
                md.update(buf, 0, n);
            }
        } finally {
            conn.disconnect();
        }
        if (expectedSha256 != null && !expectedSha256.isEmpty()) {
            StringBuilder hex = new StringBuilder();
            for (byte b : md.digest()) {
                hex.append(String.format("%02x", b));
            }
            if (!expectedSha256.equalsIgnoreCase(hex.toString())) {
                out.delete();
                throw new IOException("SHA-256 mismatch");
            }
        }
        out.setReadable(true, false);
        return out;
    }

    public static void remove(final HiddenAppCatalog.HiddenApp app,
                              final RootRunner.LogListener logger,
                              final GlassRunner.Callback cb) {
        WORKER.execute(() -> {
            String xml = HiddenAppCatalog.OPLUS_FEATURE_XML;
            String tmp = HiddenAppCatalog.OPLUS_FEATURE_TMP;
            String script = "if [ -n '" + app.oplusFeature + "' ] && grep -Fq '" + app.oplusFeature
                    + "' /proc/1/root" + xml + " 2>/dev/null; then\n"
                    + FlagshipTierScript.unmountNsCmd(xml)
                    + "  rm -f '" + tmp + "'\n"
                    + "  echo '[UMOUNT] Cleared oplus-feature bind-mount'\n"
                    + "fi\n"
                    + "pm uninstall '" + app.pkg + "' 2>&1 || true\n"
                    + "echo '[OK] Removed " + app.pkg + "'\n";
            RootRunner.ShellResult res = RootRunner.execShell(true, script, ACTION_TIMEOUT_SEC, logger);
            boolean ok = !res.timedOut && res.exitCode == 0;
            if (cb != null) {
                cb.onDone(ok, ok ? app.title + " removed" : "Remove failed (see Logs)");
            }
        });
    }

    public static void applyOplusFeatureAndSoftReboot(final String feature,
                                                      final boolean enable,
                                                      final RootRunner.LogListener logger,
                                                      final GlassRunner.Callback cb) {
        WORKER.execute(() -> {
            String src = HiddenAppCatalog.OPLUS_FEATURE_XML;
            String dst = HiddenAppCatalog.OPLUS_FEATURE_TMP;
            String body = enable
                    ? "if [ ! -f '" + dst + "' ]; then cp '" + src + "' '" + dst + "'; fi\n"
                            + "if ! grep -Fq '" + feature + "' '" + dst + "'; then\n"
                            + "  awk -f - '" + dst + "' > '" + dst + ".tmp' <<'EOF'\n"
                            + "/<\\/oplus-config>/ { print \"\\t<oplus-feature name=\\\"" + feature + "\\\"/>\" }\n"
                            + "{ print }\n"
                            + "EOF\n"
                            + "  mv -f '" + dst + ".tmp' '" + dst + "'\n"
                            + "fi\n"
                            + "chown \"$(stat -c '%u:%g' '" + src + "')\" '" + dst + "'\n"
                            + "chmod \"$(stat -c '%a' '" + src + "')\" '" + dst + "'\n"
                            + "chcon \"$(ls -Zd '" + src + "' | awk 'NR==1{print $1}')\" '" + dst + "'\n"
                            + FlagshipTierScript.mountBindNsCmd(dst, src)
                            + "grep -Fq '" + feature + "' /proc/1/root" + src + "\n"
                            + "echo '[MOUNT] " + feature + " active'\n"
                    : FlagshipTierScript.unmountNsCmd(src)
                            + "rm -f '" + dst + "'\n"
                            + "echo '[UMOUNT] Cleared " + feature + "'\n";
            String script = FlagshipTierScript.withSoftRebootLog(
                    enable ? "Gesture hook (enable)" : "Gesture hook (revert)",
                    "set -e\n" + body,
                    "setprop ctl.restart zygote");
            RootRunner.ShellResult res = RootRunner.execShell(true, script, MOUNT_TIMEOUT_SEC, logger);
            if (res.timedOut || res.exitCode != 0) {
                if (cb != null) cb.onDone(false, "Gesture mount failed (see Logs)");
            } else {
                if (cb != null) cb.onDone(true, enable ? "Soft rebooting with 3-finger gesture…" : "Soft rebooting to stock gesture…");
            }
        });
    }
}
