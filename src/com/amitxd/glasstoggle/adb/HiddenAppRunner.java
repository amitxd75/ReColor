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
        public final boolean roleActive;
        public final boolean persisted;

        public HiddenAppState(boolean installed, boolean libsPresent, boolean helperInstalled,
                              boolean featureMounted, boolean romApkExists, boolean featureXmlExists,
                              boolean roleActive, boolean persisted) {
            this.installed = installed;
            this.libsPresent = libsPresent;
            this.helperInstalled = helperInstalled;
            this.featureMounted = featureMounted;
            this.romApkExists = romApkExists;
            this.featureXmlExists = featureXmlExists;
            this.roleActive = roleActive;
            this.persisted = persisted;
        }
    }

    private static final HiddenAppState EMPTY_STATE = new HiddenAppState(
            false, false, false, false, false, false, false, false);

    private HiddenAppRunner() {}

    public static HiddenAppState readState(HiddenAppCatalog.HiddenApp app) {
        final StringBuilder sb = new StringBuilder();
        String script;
        if (app.usesAppV2Mount()) {
            String appV2 = HiddenAppCatalog.APP_V2_XML;
            script = "INST=0; LIBS=1; HELP=0; FEAT=0; ROM=0; XML=0; ROLE=0; PERS=0\n"
                    + "[ -f \"" + app.romApkPath + "\" ] && ROM=1\n"
                    + "[ -f \"" + appV2 + "\" ] && XML=1\n"
                    + "if [ \"$XML\" = \"1\" ] && ! grep -Fq 'pkg=\"" + app.pkg + "\"' /proc/1/root" + appV2 + " 2>/dev/null && ! grep -Fq 'pkg=\"" + app.helperPkg + "\"' /proc/1/root" + appV2 + " 2>/dev/null; then FEAT=1; fi\n"
                    + "MP=$(pm path \"" + app.pkg + "\" 2>/dev/null | head -n 1)\n"
                    + "HP=$(pm path \"" + app.helperPkg + "\" 2>/dev/null | head -n 1)\n"
                    + "[ -n \"$MP\" ] && INST=1\n"
                    + "[ -n \"$HP\" ] && HELP=1\n"
                    + "case \"$MP\" in */data/app/*) case \"$HP\" in */data/app/*) PERS=1 ;; esac ;; esac\n"
                    + "if [ -n \"" + app.roleToSet + "\" ] && cmd role get-role-holders \"" + app.roleToSet + "\" 2>/dev/null | grep -Fq \"" + app.pkg + "\"; then ROLE=1; fi\n"
                    + "echo \"$INST|$LIBS|$HELP|$FEAT|$ROM|$XML|$ROLE|$PERS\"\n";
        } else {
            script = "INST=0; LIBS=0; HELP=0; FEAT=0; ROM=0; XML=0; ROLE=0; PERS=0\n"
                    + "[ -f \"" + app.romApkPath + "\" ] && ROM=1\n"
                    + "[ -f \"" + HiddenAppCatalog.OPLUS_FEATURE_XML + "\" ] && XML=1\n"
                    + "P=$(pm path \"" + app.pkg + "\" 2>/dev/null | head -n 1 | cut -d: -f2)\n"
                    + "if [ -n \"$P\" ]; then INST=1; D=$(dirname \"$P\"); [ -d \"$D/lib/arm64\" ] && [ -n \"$(ls -A \"$D/lib/arm64\" 2>/dev/null)\" ] && LIBS=1; fi\n"
                    + "if [ -z \"" + app.helperPkg + "\" ] || [ -n \"$(pm path \"" + app.helperPkg + "\" 2>/dev/null)\" ]; then HELP=1; fi\n"
                    + "if [ \"$XML\" = \"1\" ] && [ -n \"" + app.oplusFeature + "\" ] && grep -q \"" + app.oplusFeature + "\" /proc/1/root" + HiddenAppCatalog.OPLUS_FEATURE_XML + " 2>/dev/null; then FEAT=1; fi\n"
                    + "echo \"$INST|$LIBS|$HELP|$FEAT|$ROM|$XML|$ROLE|$PERS\"\n";
        }
        RootRunner.ShellResult res = RootRunner.execShell(true, script, CHECK_TIMEOUT_SEC, line -> {
            if (sb.length() == 0 && line.contains("|")) sb.append(line.trim());
        });
        if (res.timedOut || res.exitCode != 0 || sb.length() == 0) {
            return EMPTY_STATE;
        }
        String[] parts = sb.toString().split("\\|");
        if (parts.length < 8) {
            return EMPTY_STATE;
        }
        return new HiddenAppState(
                "1".equals(parts[0]),
                "1".equals(parts[1]),
                "1".equals(parts[2]),
                "1".equals(parts[3]),
                "1".equals(parts[4]),
                "1".equals(parts[5]),
                "1".equals(parts[6]),
                "1".equals(parts[7])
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
                            + copyMetadataCmd(src, dst)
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
                if (cb != null) {
                    cb.onDone(false, res.timedOut ? "Gesture mount timed out (see Logs)" : "Gesture mount failed (see Logs)");
                }
            } else {
                if (cb != null) cb.onDone(true, enable ? "Soft rebooting with 3-finger gesture…" : "Soft rebooting to stock gesture…");
            }
        });
    }

    public static void activateAppV2Packages(final HiddenAppCatalog.HiddenApp app,
                                             final RootRunner.LogListener logger,
                                             final GlassRunner.Callback cb) {
        WORKER.execute(() -> {
            String script = "set -e\n"
                    + "MP=$(pm path \"" + app.pkg + "\" 2>/dev/null | head -n 1 | cut -d: -f2)\n"
                    + "HP=$(pm path \"" + app.helperPkg + "\" 2>/dev/null | head -n 1 | cut -d: -f2)\n"
                    + "if [ -z \"$MP\" ]; then echo \"[ERR] " + app.pkg + " not loaded (soft reboot needed)\"; exit 1; fi\n"
                    + "if [ -z \"$HP\" ]; then echo \"[ERR] " + app.helperPkg + " not loaded (soft reboot needed)\"; exit 1; fi\n"
                    + "case \"$MP\" in /data/app/*) ;; *) [ -f \"$MP\" ] || { echo \"[ERR] Missing $MP\"; exit 1; }; echo \"[PERSIST] Installing " + app.pkg + " to /data/app/...\"; pm install -r --user 0 \"$MP\" ;; esac\n"
                    + "case \"$HP\" in /data/app/*) ;; *) [ -f \"$HP\" ] || { echo \"[ERR] Missing $HP\"; exit 1; }; echo \"[PERSIST] Installing " + app.helperPkg + " to /data/app/...\"; pm install -r --user 0 \"$HP\" ;; esac\n"
                    + "cmd appops set \"" + app.helperPkg + "\" MANAGE_EXTERNAL_STORAGE allow\n"
                    + "echo \"[OK] MANAGE_EXTERNAL_STORAGE allowed for " + app.helperPkg + "\"\n"
                    + "cmd role add-role-holder \"" + app.roleToSet + "\" \"" + app.pkg + "\"\n"
                    + "echo \"[OK] Default dialer set to " + app.pkg + "\"\n";
            RootRunner.ShellResult res = RootRunner.execShell(true, script, ACTION_TIMEOUT_SEC, logger);
            boolean ok = !res.timedOut && res.exitCode == 0;
            if (cb != null) {
                String msg = ok ? app.title + " persisted & set as default"
                        : (res.timedOut ? "Activation timed out (see Logs)" : "Activation failed (see Logs)");
                cb.onDone(ok, msg);
            }
        });
    }

    public static void applyAppV2AndSoftReboot(final HiddenAppCatalog.HiddenApp app,
                                              final boolean enable,
                                              final RootRunner.LogListener logger,
                                              final GlassRunner.Callback cb) {
        WORKER.execute(() -> {
            String src = HiddenAppCatalog.APP_V2_XML;
            String dst = HiddenAppCatalog.APP_V2_TMP;
            String body;
            if (enable) {
                StringBuilder filter = new StringBuilder();
                StringBuilder verify = new StringBuilder();
                for (String pkg : app.appV2DisablePkgs.trim().split("\\s+")) {
                    if (!pkg.isEmpty()) {
                        filter.append(" | grep -Fv 'pkg=\"").append(pkg).append("\"'");
                        verify.append("if grep -Fq 'pkg=\"").append(pkg).append("\"' /proc/1/root").append(src)
                                .append("; then echo '[ERR] Failed to hide ").append(pkg).append("'; exit 1; fi\n");
                    }
                }
                body = "if [ ! -f '" + src + "' ]; then echo '[ERR] Missing " + src + "'; exit 1; fi\n"
                        + "TMP_ORIG='" + dst + ".orig'\n"
                        + "cp '" + src + "' \"$TMP_ORIG\"\n"
                        + "trap 'rm -f \"$TMP_ORIG\"' EXIT\n"
                        + "(cat \"$TMP_ORIG\"" + filter + " > '" + dst + "') || true\n"
                        + "rm -f \"$TMP_ORIG\"\n"
                        + "if [ ! -s '" + dst + "' ] || ! grep -Fq '</app>' '" + dst + "'; then echo '[ERR] Generated app_v2.xml is invalid'; rm -f '" + dst + "'; exit 1; fi\n"
                        + copyMetadataCmd(src, dst)
                        + FlagshipTierScript.mountBindNsCmd(dst, src)
                        + verify
                        + "echo '[MOUNT] app_v2.xml active for " + app.title + "'\n";
            } else {
                String restoreRole = "";
                if (app.roleToSet != null && !app.roleToSet.isEmpty()
                        && app.fallbackRolePkgs != null && !app.fallbackRolePkgs.isEmpty()) {
                    restoreRole = "for D in " + app.fallbackRolePkgs + "; do\n"
                            + "  if [ -n \"$(pm path \"$D\" 2>/dev/null)\" ]; then\n"
                            + "    cmd role add-role-holder \"" + app.roleToSet + "\" \"$D\" >/dev/null 2>&1 && echo \"[OK] Restored default dialer to $D\" || echo \"[WARN] Could not restore $D\"\n"
                            + "    break\n"
                            + "  fi\n"
                            + "done\n";
                }
                body = restoreRole
                        + "for P in \"" + app.helperPkg + "\" \"" + app.pkg + "\"; do\n"
                        + "  case \"$(pm path \"$P\" 2>/dev/null)\" in */data/app/*) pm uninstall \"$P\" 2>&1 || true ;; esac\n"
                        + "done\n"
                        + FlagshipTierScript.unmountNsCmd(src)
                        + "rm -f '" + dst + "' '" + dst + ".orig'\n"
                        + "echo '[UMOUNT] Restored stock app_v2.xml'\n";
            }
            String script = FlagshipTierScript.withSoftRebootLog(
                    app.title + (enable ? " (enable)" : " (disable)"),
                    "set -e\n" + body,
                    "setprop ctl.restart zygote");
            RootRunner.ShellResult res = RootRunner.execShell(true, script, MOUNT_TIMEOUT_SEC, logger);
            if (res.timedOut || res.exitCode != 0) {
                if (cb != null) {
                    cb.onDone(false, res.timedOut ? "app_v2.xml mount timed out (see Logs)" : "app_v2.xml mount failed (see Logs)");
                }
            } else {
                if (cb != null) {
                    cb.onDone(true, enable ? "Soft rebooting to load " + app.title + "…" : "Soft rebooting to disable " + app.title + "…");
                }
            }
        });
    }

    private static String copyMetadataCmd(String src, String dst) {
        return "OWNER=\"$(stat -c '%u:%g' '" + src + "')\"\n"
                + "MODE=\"$(stat -c '%a' '" + src + "')\"\n"
                + "CTX=\"$(ls -Zd '" + src + "' | awk 'NR==1{print $1}')\"\n"
                + "[ -n \"$OWNER\" ] && chown \"$OWNER\" '" + dst + "'\n"
                + "[ -n \"$MODE\" ] && chmod \"$MODE\" '" + dst + "'\n"
                + "[ -n \"$CTX\" ] && chcon \"$CTX\" '" + dst + "'\n";
    }
}
