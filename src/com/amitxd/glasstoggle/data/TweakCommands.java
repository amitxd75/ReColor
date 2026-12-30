package com.amitxd.glasstoggle.data;

import android.content.Context;
import java.util.Set;

public final class TweakCommands {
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

    static String insertFeature(String feature, String shortName) {
        return "content delete --uri '" + Tweak.APP_FEATURE_URI + "' --where \"featurename='"
                + feature + "'\" >/dev/null 2>&1 || true\n"
                + "out=$(content insert --uri '" + Tweak.APP_FEATURE_URI + "' --bind 'featurename:s:"
                + feature + "' --bind 'parameters:s:boolean\\:true' --bind 'lists:s:[]' 2>&1)\n"
                + "rc=$?\n"
                + checkOutput("OK", shortName);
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

    public static String buildAdbCommand(Context ctx, boolean enable) {
        StringBuilder sb = new StringBuilder();
        for (Tweak t : Tweak.ALL) {
            if (!Prefs.getOpt(ctx, t.prefKey, t.defaultEnabled)) continue;
            if (sb.length() > 0) sb.append(" && ");
            sb.append(enable ? t.enableCmd : t.disableCmd);
        }
        return sb.length() == 0 ? "true" : sb.toString();
    }

    public static String buildRootCommand(Context ctx, Set<String> onlyKeys,
                                          boolean includeAnimLevel, boolean enable) {
        StringBuilder sb = new StringBuilder();
        boolean launcher = false;
        boolean sysui = false;
        boolean needsBlur = false;
        boolean partial = onlyKeys != null;

        sb.append("echo \"[INFO] mode=")
                .append(enable ? (partial ? "apply-changed" : "apply-all") : "reset")
                .append("\"\n");

        if (!partial || includeAnimLevel || !enable) {
            int level = enable ? Prefs.getAnimLevel(ctx) : 3;
            sb.append("out=$(setprop persist.sys.oplus.anim_level ").append(level).append(" 2>&1); rc=$?\n");
            sb.append(checkOutput("PROP", "persist.sys.oplus.anim_level = " + level)).append('\n');
            if (enable) {
                boolean unlockAnim = Prefs.isNewUnlockAnimEnabled(ctx);
                sb.append("out=$(setprop persist.debug.new_unlock_anim ").append(unlockAnim).append(" 2>&1); rc=$?\n");
                sb.append(checkOutput("PROP", "persist.debug.new_unlock_anim = " + unlockAnim)).append('\n');
            } else {
                sb.append("out=$(setprop persist.debug.new_unlock_anim \"\" 2>&1); rc=$?\n");
                sb.append(checkOutput("DEL", "persist.debug.new_unlock_anim")).append('\n');
                sb.append("out=$(setprop persist.sys.oplus.classic_anim_level \"\" 2>&1); rc=$?\n");
                sb.append(checkOutput("DEL", "persist.sys.oplus.classic_anim_level")).append('\n');
            }
            launcher = true;
            sysui = true;
        }

        Tweak[][] groups = {Tweak.ROOT_LAUNCHER, Tweak.ROOT_SYSTEMUI};
        for (Tweak[] group : groups) {
            for (Tweak t : group) {
                if (partial && !onlyKeys.contains(t.prefKey)) continue;
                boolean on = enable && Prefs.getOpt(ctx, t.prefKey, t.defaultEnabled);
                sb.append(on ? t.enableCmd : t.disableCmd).append('\n');
                launcher |= t.restartLauncher;
                sysui |= t.restartSystemUi;
                needsBlur |= on && t.requiresBaseBlur;
            }
        }

        if (needsBlur) {
            appendBaseBlurIfNeeded(ctx, sb);
        }

        if (launcher) {
            sb.append("echo \"[RESTART] Restarting launcher\"\n");
            sb.append("am force-stop com.android.launcher </dev/null >/dev/null 2>&1 || echo \"[ERR] launcher restart failed\"\n");
        }
        if (sysui) {
            sb.append("echo \"[RESTART] Restarting SystemUI\"\n");
            sb.append("am crash com.android.systemui </dev/null >/dev/null 2>&1 || echo \"[ERR] SystemUI restart failed\"\n");
        }
        sb.append("echo \"[DONE] Finished\"\n");
        return sb.toString();
    }

    private static void appendBaseBlurIfNeeded(Context ctx, StringBuilder sb) {
        StringBuilder blurCmd = new StringBuilder();
        for (Tweak t : Tweak.ALL) {
            if ("opt_reload_ui".equals(t.prefKey)) continue;
            if (!Prefs.getOpt(ctx, t.prefKey, t.defaultEnabled)) continue;
            if (blurCmd.length() > 0) blurCmd.append(" && ");
            blurCmd.append(t.enableCmd);
        }
        if (blurCmd.length() == 0) return;
        sb.append("if [ \"$(getprop debug.systemui.gaussblur_level)\" != \"1\" ] ")
                .append("|| [ \"$(settings get system system_material_blur_enable)\" != \"1\" ]; then\n");
        sb.append("  if ").append(blurCmd).append("; then echo \"[ADB] Auto-enabled base blur tweaks\"; ")
                .append("else echo \"[ERR] Base blur tweaks failed\"; fi\n");
        sb.append("fi\n");
    }
}
