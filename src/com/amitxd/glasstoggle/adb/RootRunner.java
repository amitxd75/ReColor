package com.amitxd.glasstoggle.adb;

import android.content.Context;
import com.amitxd.glasstoggle.data.FeaturePinStore;
import com.amitxd.glasstoggle.data.Prefs;
import com.amitxd.glasstoggle.data.Tweak;
import com.amitxd.glasstoggle.data.TweakCatalog;
import com.amitxd.glasstoggle.data.TweakCommands;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RootRunner {
    private static final long ROOT_CHECK_TIMEOUT_SEC = 4;
    private static final long APPLY_TIMEOUT_SEC = 120;
    private static final long VERIFY_TIMEOUT_SEC = 8;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "recolor-root");
        t.setDaemon(true);
        return t;
    });

    public interface LogListener {
        void onLine(String line);
    }

    public static final class ShellResult {
        public final int exitCode;
        public final boolean timedOut;
        public final long elapsedMs;

        ShellResult(int exitCode, boolean timedOut, long elapsedMs) {
            this.exitCode = exitCode;
            this.timedOut = timedOut;
            this.elapsedMs = elapsedMs;
        }
    }

    private RootRunner() {}

    public static boolean isRootAvailable() {
        final StringBuilder sb = new StringBuilder();
        ShellResult res = execShell(true, "id\n", ROOT_CHECK_TIMEOUT_SEC, line -> sb.append(line).append('\n'));
        return !res.timedOut && res.exitCode == 0 && sb.toString().contains("uid=0");
    }

    public static final class DeviceSnapshot {
        public final int animLevel;
        public final boolean flagshipTier;

        DeviceSnapshot(int animLevel, boolean flagshipTier) {
            this.animLevel = animLevel;
            this.flagshipTier = flagshipTier;
        }
    }

    public static DeviceSnapshot readDeviceSnapshot() {
        final int[] anim = {-1};
        final boolean[] tier = {false};
        ShellResult res = execShell(false,
                "echo \"$(getprop persist.sys.oplus.anim_level)|$(getprop ro.oplus.lightos)|$(getprop ro.oplus.animationlevel)|$(getprop ro.oplus.gaussianlevel)\"",
                ROOT_CHECK_TIMEOUT_SEC,
                line -> {
                    String[] parts = line.trim().split("\\|", -1);
                    if (parts.length == 4) {
                        try {
                            int v = Integer.parseInt(parts[0]);
                            if (v >= 1 && v <= 3) anim[0] = v;
                        } catch (NumberFormatException ignored) {}
                        tier[0] = "false".equals(parts[1]) && "3".equals(parts[2]) && "3".equals(parts[3]);
                    }
                });
        if (res.timedOut || res.exitCode != 0) {
            return new DeviceSnapshot(-1, false);
        }
        return new DeviceSnapshot(anim[0], tier[0]);
    }

    public static String readSavedSoftRebootLog() {
        final StringBuilder sb = new StringBuilder();
        ShellResult res = execShell(true,
                "[ -s '" + FlagshipTierScript.SOFT_REBOOT_LOG + "' ] && cat '" + FlagshipTierScript.SOFT_REBOOT_LOG + "' || true",
                ROOT_CHECK_TIMEOUT_SEC,
                line -> {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(line);
                });
        return (!res.timedOut && res.exitCode == 0) ? sb.toString() : "";
    }

    public static void clearSavedSoftRebootLog() {
        WORKER.execute(() -> execShell(true,
                "rm -f '" + FlagshipTierScript.SOFT_REBOOT_LOG + "'",
                ROOT_CHECK_TIMEOUT_SEC, null));
    }

    public static void runShellAsync(final boolean useRoot, final String script,
                                     final long timeoutSec, final LogListener logger,
                                     final GlassRunner.Callback cb) {
        WORKER.execute(() -> {
            ShellResult res = execShell(useRoot, script, timeoutSec, logger);
            if (cb != null) cb.onDone(!res.timedOut && res.exitCode == 0, res.timedOut ? "Timed out" : "");
        });
    }

    public static void applyFlagshipTierAndSoftReboot(final boolean enable,
                                                      final FlagshipTierScript.Options opts,
                                                      final LogListener logger,
                                                      final GlassRunner.Callback cb) {
        WORKER.execute(() -> {
            final int[] errs = {0};
            ShellResult res = execShell(true, FlagshipTierScript.build(enable, opts), 60, line -> {
                if (line.startsWith("[ERR]")) errs[0]++;
                emit(logger, line);
            });
            if (res.timedOut) {
                if (cb != null) cb.onDone(false, "Soft reboot timed out");
            } else if (res.exitCode != 0) {
                if (cb != null) cb.onDone(false, "Soft reboot failed (resetprop missing or su denied)");
            } else if (errs[0] > 0) {
                if (cb != null) cb.onDone(false, "Flagship tier finished with " + errs[0] + " error(s)");
            } else {
                if (cb != null) cb.onDone(true, enable ? "Soft rebooting with flagship tier…" : "Soft rebooting to stock tier…");
            }
        });
    }

    public static ShellResult execShell(boolean useRoot, String script, long timeoutSec, LogListener logger) {
        long start = System.currentTimeMillis();
        Process p = null;
        Thread watchdog = null;
        final AtomicBoolean timedOut = new AtomicBoolean(false);
        int exitCode = -1;
        try {
            p = useRoot
                    ? new ProcessBuilder("su", "-c", "sh").redirectErrorStream(true).start()
                    : new ProcessBuilder("sh", "-c", script).redirectErrorStream(true).start();
            final Process proc = p;

            if (useRoot) {
                try (OutputStream out = proc.getOutputStream()) {
                    out.write(script.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                } catch (IOException e) {
                    emit(logger, "[ERR] stdin write failed: " + e.getMessage());
                }
            }

            watchdog = new Thread(() -> {
                try {
                    Thread.sleep(timeoutSec * 1000L);
                    if (proc.isAlive()) {
                        timedOut.set(true);
                        proc.destroyForcibly();
                    }
                } catch (InterruptedException ignored) {}
            }, "recolor-watchdog");
            watchdog.setDaemon(true);
            watchdog.start();

            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty()) emit(logger, trimmed);
                }
            } catch (IOException e) {
                if (!timedOut.get()) {
                    emit(logger, "[ERR] stream error: " + e.getMessage());
                }
            }

            boolean exited = proc.waitFor(3, TimeUnit.SECONDS);
            if (!exited) {
                timedOut.set(true);
                proc.destroyForcibly();
            } else {
                exitCode = proc.exitValue();
            }
        } catch (Throwable t) {
            emit(logger, "[ERR] " + t.getClass().getSimpleName() + ": " + t.getMessage());
        } finally {
            if (watchdog != null) watchdog.interrupt();
            if (p != null) p.destroy();
        }
        return new ShellResult(exitCode, timedOut.get(), System.currentTimeMillis() - start);
    }

    private static Map<String, String> queryExistingFeatures(boolean useRoot) {
        final Map<String, String> map = new HashMap<>();
        final boolean[] failed = {false};
        String cmd = "content query --uri '" + Tweak.APP_FEATURE_URI
                + "' --projection featurename:parameters 2>&1\n";
        ShellResult res = execShell(useRoot, cmd, VERIFY_TIMEOUT_SEC, line -> {
            if (line.startsWith("Row:")) {
                parseFeatureRow(line, map);
            } else if (line.contains("Error") || line.contains("Exception")
                    || line.contains("Permission Denial") || line.contains("not found")) {
                failed[0] = true;
            }
        });
        if (res.timedOut || res.exitCode != 0 || failed[0]) {
            return null;
        }
        return map;
    }

    private static void parseFeatureRow(String line, Map<String, String> out) {
        int fnIdx = line.indexOf("featurename=");
        if (fnIdx < 0) return;
        int fnStart = fnIdx + "featurename=".length();
        int fnEnd = line.indexOf(", ", fnStart);
        if (fnEnd < 0) {
            out.put(line.substring(fnStart).trim(), "");
            return;
        }
        String name = line.substring(fnStart, fnEnd).trim();
        int pIdx = line.indexOf("parameters=", fnEnd);
        String param = pIdx >= 0 ? line.substring(pIdx + "parameters=".length()).trim() : "";
        out.put(name, param);
    }

    public static void applyAsync(final Context ctx, final Set<String> onlyFeatures,
                                  final boolean includeAnimLevel, final boolean enable,
                                  final LogListener logger, final LogListener rawLogger,
                                  final GlassRunner.Callback cb) {
        final Context appCtx = ctx.getApplicationContext();
        WORKER.execute(() -> {
            final int[] errCount = {0};
            final int[] okCount = {0};
            final int[] skipCount = {0};
            emit(logger, enable ? "$ applying root tweaks..." : "$ resetting root tweaks...");
            emit(rawLogger, "=== MODE: " + (enable ? "apply" : "reset") + " ===");
            if (!enable) {
                FeaturePinStore.syncPinned(appCtx, null, null, true, line -> {
                    emit(logger, line);
                    emit(rawLogger, line);
                });
            } else if (Prefs.isPersistPinEnabled(appCtx)) {
                Map<String, String> pinFeatures = new LinkedHashMap<>();
                Set<String> unpinFeatures = new LinkedHashSet<>();
                boolean partial = onlyFeatures != null;
                for (Tweak t : TweakCatalog.allRootTweaks()) {
                    for (int i = 0; i < t.features.length; i++) {
                        String f = t.features[i];
                        if (partial && !onlyFeatures.contains(f)) continue;
                        if (Prefs.getFeatureOpt(appCtx, t, i)) {
                            String p = t.featureParams[i] == null ? "" : t.featureParams[i];
                            pinFeatures.put(f, p);
                        } else {
                            unpinFeatures.add(f);
                        }
                    }
                }
                List<String> pruned = FeaturePinStore.syncPinned(
                        appCtx, pinFeatures, unpinFeatures, false, line -> {
                            emit(logger, line);
                            emit(rawLogger, line);
                        });
                if (pruned == null) {
                    emit(logger, "[WARN] Boot persistence update failed; continuing live apply");
                } else if (!pruned.isEmpty()) {
                    StringBuilder delCmd = new StringBuilder();
                    boolean stopWallpapers = false;
                    for (String stale : pruned) {
                        delCmd.append("content delete --uri '").append(Tweak.APP_FEATURE_URI)
                                .append("' --where \"featurename='").append(stale)
                                .append("'\" >/dev/null 2>&1 || true\n");
                        if (stale.startsWith("com.oplus.wallpapers.")) stopWallpapers = true;
                    }
                    if (stopWallpapers) {
                        delCmd.append("am force-stop com.oplus.wallpapers >/dev/null 2>&1 || true\n");
                    }
                    execShell(true, delCmd.toString(), VERIFY_TIMEOUT_SEC, line -> {
                        emit(logger, line);
                        emit(rawLogger, line);
                    });
                }
            }
            Map<String, String> existing = queryExistingFeatures(true);
            emit(rawLogger, "=== EXISTING SNAPSHOT COUNT: " + (existing == null ? "null" : existing.size()) + " ===");
            String script = TweakCommands.buildRootCommand(
                    appCtx, onlyFeatures, includeAnimLevel, enable, existing);
            emit(rawLogger, "=== COMMAND SCRIPT ===\n" + script + "\n=== SCRIPT OUTPUT ===");
            ShellResult res = execShell(true, script, APPLY_TIMEOUT_SEC, line -> {
                emit(rawLogger, line);
                if (line.startsWith("[ERR]")) errCount[0]++;
                if (line.startsWith("[OK]") || line.startsWith("[DEL]")
                        || line.startsWith("[PROP]") || line.startsWith("[SET]")) {
                    okCount[0]++;
                }
                if (line.startsWith("[SKIP]")) skipCount[0]++;
                emit(logger, line);
            });
            emit(rawLogger, "=== RESULT: exit=" + res.exitCode + " timedOut=" + res.timedOut + " elapsedMs=" + res.elapsedMs + " ===");

            boolean ok = false;
            String msg;
            if (res.timedOut) {
                msg = "Timed out after " + APPLY_TIMEOUT_SEC + "s (check KernelSU allowlist)";
                emit(logger, "[ERR] " + msg);
            } else if (res.exitCode != 0) {
                msg = "su exited with code " + res.exitCode + " (" + res.elapsedMs + "ms)";
                emit(logger, "[ERR] " + msg);
            } else if (errCount[0] > 0) {
                msg = errCount[0] + " error(s), " + okCount[0] + " changed (" + res.elapsedMs + "ms)";
            } else {
                String skipNote = skipCount[0] > 0 ? ", " + skipCount[0] + " skipped" : "";
                ok = true;
                msg = (enable ? "Applied " : "Reset ") + okCount[0] + " item(s)" + skipNote + " in " + res.elapsedMs + "ms";
            }
            if (cb != null) cb.onDone(ok, msg);
        });
    }

    public static void verifyLiveAsync(final LogListener logger, final LogListener rawLogger,
                                       final GlassRunner.Callback cb) {
        WORKER.execute(() -> {
            boolean hasRoot = isRootAvailable();
            emit(logger, hasRoot
                    ? "$ checking live device values (su)..."
                    : "$ checking live device values (no root)...");
            String script = "echo \"PROP:anim_level=$(getprop persist.sys.oplus.anim_level)\"\n"
                    + "echo \"PROP:classic_anim_level=$(getprop persist.sys.oplus.classic_anim_level)\"\n"
                    + "echo \"PROP:ro.oplus.lightos=$(getprop ro.oplus.lightos)\"\n"
                    + "echo \"PROP:ro.oplus.animationlevel=$(getprop ro.oplus.animationlevel)\"\n"
                    + "echo \"PROP:ro.oplus.gaussianlevel=$(getprop ro.oplus.gaussianlevel)\"\n"
                    + "echo \"SET:key_recent_style=$(settings get secure key_recent_style 2>/dev/null)\"\n"
                    + "content query --uri '" + Tweak.APP_FEATURE_URI + "' --projection featurename:parameters 2>&1\n";
            emit(rawLogger, "=== VERIFY (root=" + hasRoot + ") ===\n" + script + "\n=== RAW OUTPUT ===");

            final Map<String, String> live = new HashMap<>();
            final Tweak[] tweaks = TweakCatalog.allRootTweaks();
            final boolean[] queryError = {false};
            final boolean[] denied = {false};

            ShellResult res = execShell(hasRoot, script, VERIFY_TIMEOUT_SEC, line -> {
                emit(rawLogger, line);
                if (line.startsWith("PROP:")) {
                    emit(logger, "[PROP] " + line.substring(5));
                } else if (line.startsWith("SET:")) {
                    emit(logger, "[SET] " + line.substring(4));
                } else if (line.startsWith("Row:")) {
                    parseFeatureRow(line, live);
                } else if (line.contains("Error") || line.contains("Exception")
                        || line.contains("Permission Denial") || line.contains("not found")) {
                    queryError[0] = true;
                    if (line.contains("Permission Denial") || line.contains("SecurityException")) {
                        denied[0] = true;
                    }
                    emit(logger, "[ERR] " + line);
                }
            });
            emit(rawLogger, "=== RESULT: exit=" + res.exitCode + " timedOut=" + res.timedOut + " elapsedMs=" + res.elapsedMs + " ===");

            int activeFlags = 0;
            int totalFlags = 0;
            if (!denied[0]) {
                for (Tweak t : tweaks) {
                    int hit = 0;
                    totalFlags += t.features.length;
                    for (int i = 0; i < t.features.length; i++) {
                        String f = t.features[i];
                        if (live.containsKey(f) && TweakCommands.paramsMatch(t.featureParams[i], live.get(f))) {
                            hit++;
                        }
                    }
                    activeFlags += hit;
                    if (hit == t.features.length) {
                        emit(logger, "[ON ] " + t.title + " (" + hit + "/" + t.features.length + ")");
                    } else if (hit > 0) {
                        emit(logger, "[PRT] " + t.title + " (" + hit + "/" + t.features.length + ")");
                    } else {
                        emit(logger, "[OFF] " + t.title);
                    }
                }
            }

            boolean ok = false;
            String msg;
            if (res.timedOut) {
                msg = "Status check timed out";
                emit(logger, "[ERR] " + msg);
            } else if (denied[0] && !hasRoot) {
                msg = "Grant root to read live AppFeatureProvider flags";
            } else if (queryError[0]) {
                msg = "Status check had errors (" + res.elapsedMs + "ms)";
            } else {
                ok = true;
                msg = activeFlags + "/" + totalFlags + " flags active (" + res.elapsedMs + "ms)";
            }
            if (cb != null) cb.onDone(ok, msg);
        });
    }

    private static void emit(LogListener logger, String line) {
        if (logger != null) logger.onLine(line);
    }
}
