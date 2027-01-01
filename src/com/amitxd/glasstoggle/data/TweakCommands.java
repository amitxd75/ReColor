package com.amitxd.glasstoggle.data;

import android.content.Context;
import com.amitxd.glasstoggle.adb.FlagshipTierScript;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TweakCommands {
    public static final String RESETPROP_FIND =
            "RP=$(command -v resetprop || ls /data/adb/ksu/bin/resetprop /data/adb/ap/bin/resetprop /data/adb/magisk/resetprop 2>/dev/null | head -n 1)\n";
    private static final int PARALLEL_WORKERS = 6;
    private static final String[] ANIM_DEPENDENT_APPS = {
            "com.oplus.wallpapers",
            "com.android.settings",
            "com.oplus.dialer"
    };

    private TweakCommands() {}

    static String checkOutput(String tag, String label) {
        return "case \"$out\" in\n"
                + "  *Error*|*Exception*|*\"Permission Denial\"*|*\"not found\"*|*\"SecurityException\"*)\n"
                + "    echo \"[ERR] " + label + ": $out\" ;;\n"
                + "  *)\n"
                + "    if [ \"$rc\" -eq 0 ]; then echo \"[" + tag + "] " + label + "\"; "
                + "else echo \"[ERR] " + label + " (rc=$rc): $out\"; fi ;;\n"
                + "esac";
    }

    static String insertFeatureOnly(String feature, String param, String shortName) {
        String bindParam = (param == null || param.isEmpty())
                ? "parameters:s:"
                : "parameters:s:" + param.replace(":", "\\:");
        return "out=$(content insert --uri '" + Tweak.APP_FEATURE_URI + "' --bind 'featurename:s:"
                + feature + "' --bind '" + bindParam + "' --bind 'lists:s:[]' 2>&1)\n"
                + "rc=$?\n"
                + checkOutput("OK", shortName);
    }

    static String insertFeature(String feature, String param, String shortName) {
        return "content delete --uri '" + Tweak.APP_FEATURE_URI + "' --where \"featurename='"
                + feature + "'\" >/dev/null 2>&1 || true\n"
                + insertFeatureOnly(feature, param, shortName);
    }

    static String deleteFeature(String feature, String shortName) {
        return "out=$(content delete --uri '" + Tweak.APP_FEATURE_URI + "' --where \"featurename='"
                + feature + "'\" 2>&1)\n"
                + "rc=$?\n"
                + checkOutput("DEL", shortName);
    }

    static String putSecure(String key, String value) {
        return "out=$(settings put secure " + key + " " + value + " 2>&1); rc=$?\n"
                + checkOutput("SET", key + " = " + value);
    }

    static String deleteSecure(String key) {
        return "out=$(settings delete secure " + key + " 2>&1); rc=$?\n"
                + checkOutput("DEL", key);
    }

    static String putSystem(String key, String value) {
        return "out=$(settings put system " + key + " " + value + " 2>&1); rc=$?\n"
                + checkOutput("SET", key + " = " + value);
    }

    static String setDebugPropIfStock(String prop, String onValue, String offValue) {
        String name = prop.substring(prop.lastIndexOf('.') + 1);
        return "L=$(getprop persist.sys.oplus.anim_level); LO=$(getprop ro.oplus.lightos); "
                + "case \"$L:$LO\" in 1:*|2:*|*:false) setprop " + prop + " " + offValue
                + "; echo '[DEL] " + name + "';; *) setprop " + prop + " " + onValue + ";; esac";
    }

    static String setProp(String prop, String value) {
        return "setprop " + prop + " " + value;
    }

    static String adbPut(String namespace, String key, String value) {
        return "settings put " + namespace + " " + key + " " + value;
    }

    static String crashPkg(String pkg) {
        return "am crash " + pkg;
    }

    public static String buildAdbCommand(Context ctx, boolean enable) {
        StringBuilder sb = new StringBuilder();
        boolean needsSysUiReload = false;
        boolean hasSysUiReload = false;
        for (Tweak t : TweakCatalog.ALL) {
            if (!Prefs.getOpt(ctx, t.prefKey, t.defaultEnabled)) continue;
            if ("opt_gauss".equals(t.prefKey) || "opt_live_alerts".equals(t.prefKey)) needsSysUiReload = true;
            if ("opt_reload_ui".equals(t.prefKey)) hasSysUiReload = true;
            if (sb.length() > 0) sb.append(" && ");
            sb.append(enable ? t.enableCmd : t.disableCmd);
        }
        if (needsSysUiReload && !hasSysUiReload) {
            sb.append(" && am crash com.android.systemui");
        }
        return sb.length() == 0 ? "true" : sb.toString();
    }

    public static String buildRootCommand(Context ctx, Set<String> onlyFeatures,
                                          boolean includeAnimLevel, boolean enable,
                                          Map<String, String> existingFeatures) {
        StringBuilder sb = new StringBuilder();
        boolean launcher = false;
        boolean sysui = false;
        boolean restartAnimApps = false;
        boolean restartWallpapers = false;
        boolean needsBlur = false;
        boolean partial = onlyFeatures != null;
        boolean hasSnapshot = existingFeatures != null;

        sb.append("echo \"[INFO] mode=")
                .append(enable ? (partial ? "apply-changed" : "apply-all") : "reset")
                .append("\"\n");

        if (!partial || includeAnimLevel || !enable) {
            int level = enable ? Prefs.getAnimLevel(ctx) : 3;
            sb.append("out=$(setprop persist.sys.oplus.anim_level ").append(level).append(" 2>&1); rc=$?\n");
            sb.append(checkOutput("PROP", "persist.sys.oplus.anim_level = " + level)).append('\n');
            if (!enable) {
                sb.append("out=$(setprop persist.debug.new_unlock_anim \"\" 2>&1); rc=$?\n");
                sb.append(checkOutput("DEL", "persist.debug.new_unlock_anim")).append('\n');
                sb.append("out=$(setprop persist.sys.oplus.classic_anim_level \"\" 2>&1); rc=$?\n");
                sb.append(checkOutput("DEL", "persist.sys.oplus.classic_anim_level")).append('\n');
            }
            launcher = true;
            sysui = true;
            restartAnimApps = true;
        }

        List<String> jobs = new ArrayList<>();
        List<String> extraCmds = new ArrayList<>();

        for (Tweak t : TweakCatalog.allRootTweaks()) {
            boolean anyTouched = false;
            boolean anyEnabled = false;
            for (int i = 0; i < t.features.length; i++) {
                String f = t.features[i];
                if (partial && !onlyFeatures.contains(f)) continue;
                anyTouched = true;
                String shortName = Tweak.shortLabel(f);
                boolean targetOn = enable && Prefs.getFeatureOpt(ctx, t, i);
                if (targetOn) {
                    anyEnabled = true;
                    String desired = t.featureParams[i] == null ? "" : t.featureParams[i];
                    if (hasSnapshot && existingFeatures.containsKey(f)) {
                        String cur = existingFeatures.get(f);
                        if (paramsMatch(desired, cur)) {
                            sb.append("echo \"[SKIP] ").append(shortName).append("\"\n");
                        } else {
                            jobs.add(insertFeature(f, desired, shortName));
                        }
                    } else if (hasSnapshot) {
                        jobs.add(insertFeatureOnly(f, desired, shortName));
                    } else {
                        jobs.add(insertFeature(f, desired, shortName));
                    }
                } else {
                    if (hasSnapshot && !existingFeatures.containsKey(f)) {
                        sb.append("echo \"[SKIP] ").append(shortName).append(" (already off)\"\n");
                    } else {
                        jobs.add(deleteFeature(f, shortName));
                    }
                }
            }
            if (anyTouched) {
                launcher |= t.restartLauncher;
                sysui |= t.restartSystemUi;
                restartWallpapers |= "root_wp_all".equals(t.prefKey);
                needsBlur |= anyEnabled && t.requiresBaseBlur;
                if (enable && anyEnabled && t.extraEnableCmd != null) {
                    extraCmds.add(t.extraEnableCmd);
                } else if (!enable && t.extraDisableCmd != null) {
                    extraCmds.add(t.extraDisableCmd);
                } else if (enable && !anyEnabled && Prefs.countEnabledFeatures(ctx, t) == 0
                        && t.extraDisableCmd != null) {
                    extraCmds.add(t.extraDisableCmd);
                }
            }
        }

        if (!jobs.isEmpty()) {
            sb.append("echo \"[INFO] running ").append(jobs.size())
                    .append(" flag op(s) across ").append(Math.min(PARALLEL_WORKERS, jobs.size()))
                    .append(" workers\"\n");
            for (int i = 0; i < jobs.size(); i++) {
                sb.append("(\n").append(jobs.get(i)).append("\n) &\n");
                if ((i + 1) % PARALLEL_WORKERS == 0 || i == jobs.size() - 1) {
                    sb.append("wait\n");
                }
            }
        }

        for (String extra : extraCmds) {
            sb.append(extra).append('\n');
        }

        if (enable) {
            sb.append("L=$(getprop persist.sys.oplus.anim_level); LO=$(getprop ro.oplus.lightos)\n");
            sb.append("if [ \"$L\" = \"1\" ] || [ \"$L\" = \"2\" ] || [ \"$LO\" = \"false\" ]; then\n");
            sb.append("  setprop debug.systemui.gaussblur_level '' 2>/dev/null || true\n");
            sb.append("  setprop debug.systemui.anim_level '' 2>/dev/null || true\n");
            sb.append("  echo \"[DEL] debug.systemui.gaussblur_level / anim_level (anim_level=$L, lightos=$LO)\"\n");
            sb.append("fi\n");
        }
        if (needsBlur) {
            appendBaseBlurIfNeeded(ctx, sb);
        }

        if (launcher) {
            sb.append("echo \"[RESTART] Restarting launcher\"\n");
            sb.append("am force-stop com.android.launcher </dev/null >/dev/null 2>&1 || echo \"[ERR] launcher restart failed\"\n");
        }
        if (restartAnimApps) {
            for (String pkg : ANIM_DEPENDENT_APPS) {
                sb.append("if pidof ").append(pkg).append(" >/dev/null 2>&1; then ")
                        .append("am force-stop ").append(pkg)
                        .append(" </dev/null >/dev/null 2>&1 && echo \"[RESTART] Stopped ").append(pkg).append("\" || true; fi\n");
            }
        } else if (restartWallpapers) {
            sb.append("if pidof com.oplus.wallpapers >/dev/null 2>&1; then ")
                    .append("am force-stop com.oplus.wallpapers")
                    .append(" </dev/null >/dev/null 2>&1 && echo \"[RESTART] Stopped com.oplus.wallpapers\" || true; fi\n");
        }
        if (sysui) {
            sb.append("echo \"[RESTART] Restarting SystemUI\"\n");
            sb.append("am crash com.android.systemui </dev/null >/dev/null 2>&1 || echo \"[ERR] SystemUI restart failed\"\n");
        }
        if (!enable) {
            sb.append(FlagshipTierScript.buildResetCleanup());
        }
        sb.append("echo \"[DONE] Finished\"\n");
        return sb.toString();
    }

    public static boolean paramsMatch(String desired, String actual) {
        String d = desired == null ? "" : desired.trim();
        String a = actual == null ? "" : actual.trim();
        if (d.isEmpty()) return a.isEmpty() || "NULL".equalsIgnoreCase(a);
        return d.equals(a);
    }

    private static void appendBaseBlurIfNeeded(Context ctx, StringBuilder sb) {
        StringBuilder blurCmd = new StringBuilder();
        for (Tweak t : TweakCatalog.ALL) {
            if ("opt_reload_ui".equals(t.prefKey)) continue;
            if (!Prefs.getOpt(ctx, t.prefKey, t.defaultEnabled)) continue;
            if (blurCmd.length() > 0) blurCmd.append(" && ");
            blurCmd.append(t.enableCmd);
        }
        if (blurCmd.length() == 0) return;
        sb.append("L=$(getprop persist.sys.oplus.anim_level)\n");
        sb.append("if { [ \"$L\" != \"1\" ] && [ \"$L\" != \"2\" ] && { [ \"$(getprop debug.systemui.gaussblur_level)\" != \"1\" ] || [ \"$(getprop debug.systemui.anim_level)\" != \"1\" ]; }; } ")
                .append("|| [ \"$(settings get system system_material_blur_enable)\" != \"1\" ]; then\n");
        sb.append("  if ").append(blurCmd).append("; then echo \"[ADB] Auto-enabled base blur tweaks\"; ")
                .append("else echo \"[ERR] Base blur tweaks failed\"; fi\n");
        sb.append("fi\n");
    }
}
