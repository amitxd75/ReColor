package com.amitxd.glasstoggle.adb;

import android.content.Context;
import com.amitxd.glasstoggle.data.FeaturePinStore;
import com.amitxd.glasstoggle.data.Prefs;
import com.amitxd.glasstoggle.data.Tweak;
import com.amitxd.glasstoggle.data.TweakCommands;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RootRunner {
    private static final long ROOT_CHECK_TIMEOUT_SEC = 4;
    private static final long APPLY_TIMEOUT_SEC = 120;
    private static final long VERIFY_TIMEOUT_SEC = 8;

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

    public static int readAnimLevel() {
        final StringBuilder sb = new StringBuilder();
        ShellResult res = execShell(false, "getprop persist.sys.oplus.anim_level", ROOT_CHECK_TIMEOUT_SEC,
                line -> {
                    if (sb.length() == 0) sb.append(line.trim());
                });
        if (!res.timedOut && res.exitCode == 0) {
            try {
                int v = Integer.parseInt(sb.toString());
                if (v >= 1 && v <= 3) return v;
            } catch (NumberFormatException ignored) {}
        }
        return -1;
    }

    public static ShellResult execShell(boolean useRoot, String script, long timeoutSec, LogListener logger) {
        long start = System.currentTimeMillis();
        Process p = null;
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

            Thread watchdog = new Thread(() -> {
                try {
                    Thread.sleep(timeoutSec * 1000L);
                    if (proc.isAlive()) {
                        timedOut.set(true);
                        proc.destroyForcibly();
                    }
                } catch (InterruptedException ignored) {}
            });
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
            watchdog.interrupt();
        } catch (Throwable t) {
            emit(logger, "[ERR] " + t.getClass().getSimpleName() + ": " + t.getMessage());
        } finally {
            if (p != null) p.destroy();
        }
        return new ShellResult(exitCode, timedOut.get(), System.currentTimeMillis() - start);
    }

    public static void applyAsync(final Context ctx, final Set<String> onlyKeys,
                                  final boolean includeAnimLevel, final boolean enable,
                                  final LogListener logger,
                                  final GlassRunner.Callback cb) {
        final Context appCtx = ctx.getApplicationContext();
        new Thread(() -> {
            final int[] errCount = {0};
            final int[] okCount = {0};
            emit(logger, enable ? "$ applying root tweaks..." : "$ resetting root tweaks...");
            if (!enable) {
                FeaturePinStore.syncPinned(appCtx, null, null, true, logger);
            }
            String script = TweakCommands.buildRootCommand(appCtx, onlyKeys, includeAnimLevel, enable);
            ShellResult res = execShell(true, script, APPLY_TIMEOUT_SEC, line -> {
                if (line.startsWith("[ERR]")) errCount[0]++;
                if (line.startsWith("[OK]") || line.startsWith("[DEL]")
                        || line.startsWith("[PROP]") || line.startsWith("[SET]")) {
                    okCount[0]++;
                }
                emit(logger, line);
            });

            boolean ok = false;
            String msg;
            if (res.timedOut) {
                msg = "Timed out after " + APPLY_TIMEOUT_SEC + "s (check KernelSU allowlist)";
                emit(logger, "[ERR] " + msg);
            } else if (res.exitCode != 0) {
                msg = "su exited with code " + res.exitCode + " (" + res.elapsedMs + "ms)";
                emit(logger, "[ERR] " + msg);
            } else if (errCount[0] > 0) {
                msg = errCount[0] + " error(s), " + okCount[0] + " succeeded (" + res.elapsedMs + "ms)";
            } else {
                boolean persistPin = Prefs.isPersistPinEnabled(appCtx);
                if (enable && persistPin) {
                    Map<String, String> pinFeatures = new LinkedHashMap<>();
                    Set<String> unpinFeatures = new LinkedHashSet<>();
                    boolean partial = onlyKeys != null;
                    for (Tweak t : Tweak.allRootTweaks()) {
                        if (partial && !onlyKeys.contains(t.prefKey)) continue;
                        boolean on = Prefs.getOpt(appCtx, t.prefKey, t.defaultEnabled);
                        for (int i = 0; i < t.features.length; i++) {
                            String f = t.features[i];
                            if (on) {
                                String p = t.featureParams[i] == null ? "" : t.featureParams[i];
                                pinFeatures.put(f, p);
                            } else {
                                unpinFeatures.add(f);
                            }
                        }
                    }
                    boolean pinOk = FeaturePinStore.syncPinned(
                            appCtx, pinFeatures, unpinFeatures, false, logger);
                    if (!pinOk) {
                        msg = "Applied, but boot persistence update failed";
                    } else {
                        ok = true;
                        msg = "Applied & pinned " + okCount[0] + " item(s) in " + res.elapsedMs + "ms";
                    }
                } else {
                    ok = true;
                    msg = (enable ? "Applied " : "Reset ") + okCount[0] + " item(s) in " + res.elapsedMs + "ms";
                }
            }
            if (cb != null) cb.onDone(ok, msg);
        }).start();
    }

    public static void verifyLiveAsync(final LogListener logger, final GlassRunner.Callback cb) {
        new Thread(() -> {
            boolean hasRoot = isRootAvailable();
            emit(logger, hasRoot
                    ? "$ checking live device values (su)..."
                    : "$ checking live device values (no root)...");
            String script = "echo \"PROP:anim_level=$(getprop persist.sys.oplus.anim_level)\"\n"
                    + "echo \"PROP:classic_anim_level=$(getprop persist.sys.oplus.classic_anim_level)\"\n"
                    + "echo \"SET:key_recent_style=$(settings get secure key_recent_style 2>/dev/null)\"\n"
                    + "content query --uri '" + Tweak.APP_FEATURE_URI + "' --projection featurename:parameters 2>&1\n";

            final Set<String> enabledFeatures = new HashSet<>();
            final Tweak[] tweaks = Tweak.allRootTweaks();
            final boolean[] queryError = {false};
            final boolean[] denied = {false};

            ShellResult res = execShell(hasRoot, script, VERIFY_TIMEOUT_SEC, line -> {
                if (line.startsWith("PROP:")) {
                    emit(logger, "[PROP] " + line.substring(5));
                } else if (line.startsWith("SET:")) {
                    emit(logger, "[SET] " + line.substring(4));
                } else if (line.startsWith("Row:")) {
                    for (Tweak t : tweaks) {
                        for (int i = 0; i < t.features.length; i++) {
                            String f = t.features[i];
                            String p = t.featureParams[i] == null ? "" : t.featureParams[i];
                            boolean nameHit = line.contains("featurename=" + f + ",")
                                    || line.endsWith("featurename=" + f);
                            boolean paramHit = p.isEmpty()
                                    || line.contains("parameters=" + p + ",")
                                    || line.endsWith("parameters=" + p);
                            if (nameHit && paramHit) {
                                enabledFeatures.add(f);
                            }
                        }
                    }
                } else if (line.contains("Error") || line.contains("Exception")
                        || line.contains("Permission Denial") || line.contains("not found")) {
                    queryError[0] = true;
                    if (line.contains("Permission Denial") || line.contains("SecurityException")) {
                        denied[0] = true;
                    }
                    emit(logger, "[ERR] " + line);
                }
            });

            int activeGroups = 0;
            if (!denied[0]) {
                for (Tweak t : tweaks) {
                    int hit = 0;
                    for (String f : t.features) {
                        if (enabledFeatures.contains(f)) hit++;
                    }
                    if (hit == t.features.length) {
                        activeGroups++;
                        emit(logger, "[ON ] " + t.title);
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
                msg = activeGroups + "/" + tweaks.length + " groups active (" + res.elapsedMs + "ms)";
            }
            if (cb != null) cb.onDone(ok, msg);
        }).start();
    }

    private static void emit(LogListener logger, String line) {
        if (logger != null) logger.onLine(line);
    }
}
