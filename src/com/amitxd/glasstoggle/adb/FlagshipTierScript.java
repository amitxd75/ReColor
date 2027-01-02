package com.amitxd.glasstoggle.adb;

import com.amitxd.glasstoggle.data.Tweak;
import com.amitxd.glasstoggle.data.TweakCommands;

public final class FlagshipTierScript {
    private static final String PRODUCT_XML = "/my_product/etc/extension/com.oplus.app-features.xml";
    private static final String STOCK_XML = "/my_stock/etc/extension/com.oplus.app-features.xml";
    private static final String MULTIMEDIA_XML = "/my_product/etc/permissions/oplus.product.feature_multimedia_unique.xml";
    private static final String PRODUCT_COPY = "/data/adb/recolor_flagship_product.xml";
    private static final String STOCK_COPY = "/data/adb/recolor_flagship_stock.xml";
    private static final String MULTIMEDIA_COPY = "/data/adb/recolor_flagship_multimedia.xml";
    private static final String BRAND_BACKUP = "/data/adb/recolor_orig_brand";
    private static final String WP_TARGET = "/my_product/decouping_wallpaper/common/wallpaper_group";
    private static final String WP_MERGED = "/data/adb/recolor_flagship_wallpaper_group";
    private static final String MOUNTINFO = "/proc/1/mountinfo";
    public static final String SOFT_REBOOT_LOG = "/data/adb/recolor_soft_reboot.log";

    private static final String[][] ENABLE_PROPS = {
            {"ro.oplus.animationlevel", "3"},
            {"ro.oplus.gaussianlevel", "3"},
            {"ro.oplus.lightos", "false"},
            {"ro.surface_flinger.supports_background_blur", "1"},
            {"ro.surface_flinger.media_panel_bg_blur", "1"},
            {"vendor.display.enable_rounded_corner", "1"},
            {"ro.oplus.display.disable.volume_blur", "0"}
    };

    private static final String[] DELETE_PROPS_ON_RESET = {
            "ro.oplus.animationlevel",
            "ro.oplus.gaussianlevel",
            "ro.surface_flinger.supports_background_blur",
            "ro.surface_flinger.media_panel_bg_blur"
    };

    private static final String[][] RESTORE_PROPS_ON_RESET = {
            {"ro.oplus.lightos", "true"},
            {"ro.oplus.display.disable.volume_blur", "1"}
    };

    private static final String[][] PRODUCT_REMOVE = {
            {"os.personalization.theme.inspiration_aod.disable", "boolean:true"},
            {"com.oplus.screenrecorder.dynamic_frame_rate_limit", "int:30"},
            {"com.oplus.wallpapers.wallpaper_blur", "int:1"},
            {"com.oplus.wallpapers.wallpaper_matting", "int:1"},
            {"com.oplus.sys_opt.light_os_level", "int:1"},
            {"com.android.systemui.kg_light_os_level", "int:1"},
            {"com.android.systemui.disable_bouncer_blur_scrim", "boolean:true"}
    };

    private static final String[][] PRODUCT_ADD = {};

    private static final String[][] STOCK_REMOVE = {
            {"com.oplus.wallpapers.wallpaper_blur", "int:1"},
            {"com.oplus.wallpapers.os_version_type", ""},
            {"com.oplus.screenrecorder.dynamic_frame_rate_limit", ""},
            {"com.oplus.screenrecorder.frame_rate_limit", ""}
    };

    private static final String[][] STOCK_ADD = {
            {"com.oplus.systemui.livealert_effect_light.enable", "boolean:true"},
            {"com.oplus.appcompat.texture_effect.Enable", "boolean:true"},
            {"com.oplus.systemui.enable_lightfeature_notificationshade", "boolean:true"},
            {"com.oplus.wallpapers.weather_mountain_wallpaper", "boolean:true"}
    };

    private static final String[][] MULTIMEDIA_REMOVE = {
            {"oplus.software.disable_aod_all_day_mode", ""},
            {"oplus.software.display.video_mode_aod_support", ""}
    };

    public static final class Options {
        public final boolean props;
        public final boolean xmlFeatures;
        public final boolean weatherAssets;
        public final boolean redOneClock;
        public final boolean panoramicAod;

        public Options(boolean props, boolean xmlFeatures, boolean weatherAssets,
                       boolean redOneClock, boolean panoramicAod) {
            this.props = props;
            this.xmlFeatures = xmlFeatures;
            this.weatherAssets = weatherAssets;
            this.redOneClock = redOneClock;
            this.panoramicAod = panoramicAod;
        }

        public static Options all() {
            return new Options(true, true, true, true, true);
        }

        public int enabledCount() {
            return (props ? 1 : 0) + (xmlFeatures ? 1 : 0) + (weatherAssets ? 1 : 0)
                    + (redOneClock ? 1 : 0) + (panoramicAod ? 1 : 0);
        }
    }

    private static final String[] WEATHER_SEARCH_DIRS = {
            "/data/adb/recolor_weather_assets",
            "/data/adb/modules/coloros_all_in_one/weather/assets",
            "/data/adb/modules/k13_all_in_one/weather/assets"
    };

    private FlagshipTierScript() {}

    static String build(boolean enable) {
        return build(enable, Options.all());
    }

    static String build(boolean enable, Options opts) {
        Options selected = opts != null ? opts : Options.all();
        return withSoftRebootLog(
                enable ? "Flagship unlock tier (enable)" : "Flagship unlock tier (revert)",
                enable ? buildEnable(selected) : buildDisable(),
                "setprop ctl.restart zygote");
    }

    static String withSoftRebootLog(String title, String body, String restartCmd) {
        return "LOG='" + SOFT_REBOOT_LOG + "'\n"
                + "{\n"
                + "  echo '=== " + title + " ('\"$(date '+%Y-%m-%d %H:%M:%S')\"') ==='\n"
                + body
                + "} > \"$LOG\" 2>&1\n"
                + "RC=$?\n"
                + "cat \"$LOG\"\n"
                + "if [ \"$RC\" -eq 0 ]; then\n"
                + "  echo '[RESTART] Restarting zygote (soft reboot)...' | tee -a \"$LOG\"\n"
                + "  sync\n"
                + "  " + restartCmd + "\n"
                + "fi\n"
                + "exit $RC\n";
    }

    private static final String DELETE_WEATHER_FLAG =
            "content delete --uri '" + Tweak.APP_FEATURE_URI + "' "
                    + "--where \"featurename='com.oplus.wallpapers.weather_mountain_wallpaper'\" >/dev/null 2>&1 || true\n";

    private static String cleanupXml(String copy, String target, String label) {
        return unmountIfBound(copy, target, label)
                + "rm -f '" + copy + "' '" + copy + ".tmp'\n";
    }

    private static String buildEnable(Options opts) {
        StringBuilder sb = new StringBuilder();
        sb.append(TweakCommands.RESETPROP_FIND);
        sb.append("if [ -z \"$RP\" ]; then echo \"[ERR] resetprop not found\"; exit 1; fi\n");
        sb.append("ctx_of() { ls -Zd \"$1\" 2>/dev/null | awk 'NR==1{print $1}'; }\n");

        if (opts.props) {
            for (String[] kv : ENABLE_PROPS) {
                sb.append(setProp(kv[0], kv[1]));
            }
            sb.append("setprop debug.systemui.gaussblur_level '' 2>/dev/null || true\n");
            sb.append("setprop debug.systemui.anim_level '' 2>/dev/null || true\n");
            sb.append("echo \"[DEL] debug.systemui.gaussblur_level\"\n");
            sb.append("echo \"[DEL] debug.systemui.anim_level\"\n");
        } else {
            for (String prop : DELETE_PROPS_ON_RESET) {
                sb.append("\"$RP\" --delete ").append(prop).append(" >/dev/null 2>&1 || true\n");
            }
            for (String[] kv : RESTORE_PROPS_ON_RESET) {
                sb.append("\"$RP\" -n ").append(kv[0]).append(" ").append(kv[1]).append(" >/dev/null 2>&1 || true\n");
            }
            sb.append("echo \"[SKIP] Tier & blur props off\"\n");
        }

        if (opts.redOneClock) {
            sb.append("if [ ! -f '").append(BRAND_BACKUP).append("' ]; then ")
                    .append("CUR_B=$(getprop ro.oplus.image.system_ext.brand); ")
                    .append("if [ -n \"$CUR_B\" ] && [ \"$CUR_B\" != \"oneplus\" ]; then ")
                    .append("echo \"$CUR_B\" > '").append(BRAND_BACKUP).append("'; fi; fi\n");
            sb.append(setProp("ro.oplus.image.system_ext.brand", "oneplus"));
            sb.append("settings put system oneplus_red_one_enable 1 >/dev/null 2>&1 && echo \"[SET] oneplus_red_one_enable = 1\" || echo \"[ERR] oneplus_red_one_enable = 1\"\n");
        } else {
            sb.append(restoreBrandCmd());
            sb.append("settings put system oneplus_red_one_enable 0 >/dev/null 2>&1 || true\n");
            sb.append("echo \"[SKIP] OnePlus red 1 off\"\n");
        }

        if (opts.panoramicAod) {
            sb.append("settings put secure oplus_keyguard_panoramic_aod_all_day_support 1 >/dev/null 2>&1 || true\n");
            sb.append(patchAndBindXml(MULTIMEDIA_XML, MULTIMEDIA_COPY, "multimedia permissions XML",
                    "</oplus-config>", "oplus-feature", MULTIMEDIA_REMOVE, new String[0][]));
        } else {
            sb.append("settings put secure oplus_keyguard_panoramic_aod_all_day_support 0 >/dev/null 2>&1 || true\n");
            sb.append(cleanupXml(MULTIMEDIA_COPY, MULTIMEDIA_XML, "multimedia XML"));
            sb.append("echo \"[SKIP] All-day AOD XML off\"\n");
        }

        if (opts.xmlFeatures) {
            sb.append(patchAndBindXml(PRODUCT_XML, PRODUCT_COPY, "product app-features.xml",
                    "</extend_features>", "app_feature", PRODUCT_REMOVE, PRODUCT_ADD));
            sb.append(patchAndBindXml(STOCK_XML, STOCK_COPY, "stock app-features.xml",
                    "</extend_features>", "app_feature", STOCK_REMOVE, STOCK_ADD));
        } else {
            sb.append(cleanupXml(PRODUCT_COPY, PRODUCT_XML, "product XML"));
            sb.append(cleanupXml(STOCK_COPY, STOCK_XML, "stock XML"));
            sb.append(DELETE_WEATHER_FLAG);
            sb.append("echo \"[SKIP] App features XML off\"\n");
        }

        if (opts.weatherAssets) {
            sb.append(mountWeatherAssets());
        } else {
            sb.append(unmountIfBound(WP_MERGED, WP_TARGET, "weather assets"));
            sb.append("rm -rf '").append(WP_MERGED).append("'\n");
            sb.append("echo \"[SKIP] Weather assets off\"\n");
        }
        return sb.toString();
    }

    private static String restoreBrandCmd() {
        return "if [ -s '" + BRAND_BACKUP + "' ]; then "
                + "ORIG_B=$(cat '" + BRAND_BACKUP + "'); "
                + "\"$RP\" -n ro.oplus.image.system_ext.brand \"$ORIG_B\" >/dev/null 2>&1 || true; "
                + "rm -f '" + BRAND_BACKUP + "'; fi\n";
    }

    public static String buildResetCleanup() {
        StringBuilder sb = new StringBuilder();
        sb.append(TweakCommands.RESETPROP_FIND);
        sb.append("if [ -n \"$RP\" ]; then\n");
        for (String prop : DELETE_PROPS_ON_RESET) {
            sb.append("  \"$RP\" --delete ").append(prop).append(" >/dev/null 2>&1 || true\n");
        }
        for (String[] kv : RESTORE_PROPS_ON_RESET) {
            sb.append("  \"$RP\" -n ").append(kv[0]).append(" ").append(kv[1]).append(" >/dev/null 2>&1 || true\n");
        }
        sb.append("  ").append(restoreBrandCmd());
        sb.append("  echo \"[DEL] restored stock ro.oplus.* & blur props\"\n");
        sb.append("fi\n");
        sb.append("settings put secure oplus_keyguard_panoramic_aod_all_day_support 0 >/dev/null 2>&1 || true\n");
        sb.append("settings put system oneplus_red_one_enable 0 >/dev/null 2>&1 || true\n");
        sb.append(DELETE_WEATHER_FLAG);
        sb.append(cleanupXml(PRODUCT_COPY, PRODUCT_XML, "product XML"));
        sb.append(cleanupXml(STOCK_COPY, STOCK_XML, "stock XML"));
        sb.append(cleanupXml(MULTIMEDIA_COPY, MULTIMEDIA_XML, "multimedia XML"));
        sb.append(unmountIfBound(WP_MERGED, WP_TARGET, "weather assets"));
        sb.append("rm -rf '").append(WP_MERGED).append("'\n");
        return sb.toString();
    }

    private static String buildDisable() {
        return TweakCommands.RESETPROP_FIND
                + "if [ -z \"$RP\" ]; then echo \"[ERR] resetprop not found\"; exit 1; fi\n"
                + buildResetCleanup();
    }

    private static String setProp(String key, String value) {
        return "\"$RP\" -n " + key + " " + value
                + " && echo \"[PROP] " + key + " = " + value + "\""
                + " || echo \"[ERR] " + key + " = " + value + "\"\n";
    }

    static String mountBindNsCmd(String src, String target) {
        return "if [ \"$(readlink /proc/self/ns/mnt)\" = \"$(readlink /proc/1/ns/mnt)\" ]; then\n"
                + "  mount --bind '" + src + "' '" + target + "'\n"
                + "else\n"
                + "  /data/adb/ksu/bin/busybox nsenter -t 1 -m -- mount --bind '" + src + "' '" + target + "'\n"
                + "fi\n";
    }

    static String unmountNsCmd(String target) {
        return "if [ \"$(readlink /proc/self/ns/mnt)\" = \"$(readlink /proc/1/ns/mnt)\" ]; then\n"
                + "  umount '" + target + "' 2>/dev/null || umount -l '" + target + "' 2>/dev/null || true\n"
                + "else\n"
                + "  /data/adb/ksu/bin/busybox nsenter -t 1 -m -- umount '" + target + "' 2>/dev/null || /data/adb/ksu/bin/busybox nsenter -t 1 -m -- umount -l '" + target + "' 2>/dev/null || true\n"
                + "fi\n";
    }

    private static String mountKey(String path) {
        return path.startsWith("/data/") ? path.substring(5) : path;
    }

    private static String isBoundCheck(String source) {
        return "grep -Fq '" + mountKey(source) + "' " + MOUNTINFO + " 2>/dev/null";
    }

    private static String isLiveBoundCheck(String source) {
        return "grep -F '" + mountKey(source) + "' " + MOUNTINFO + " 2>/dev/null | grep -vq '//deleted'";
    }

    private static String unmountIfBound(String source, String target, String label) {
        return "if " + isBoundCheck(source) + "; then\n"
                + unmountNsCmd(target)
                + "  if " + isBoundCheck(source) + "; then\n"
                + "    echo \"[ERR] Unmount " + label + " failed\"\n"
                + "  else\n"
                + "    echo \"[DEL] Unmounted " + label + "\"\n"
                + "  fi\n"
                + "fi\n";
    }

    private static String patchAndBindXml(String src, String copy, String label,
                                          String closingTag, String entryTag,
                                          String[][] remove, String[][] add) {
        String tmp = copy + ".tmp";
        return unmountIfBound(copy, src, label)
                + "if [ -f '" + src + "' ] && [ ! -L '" + src + "' ]; then\n"
                + "  if ! " + isBoundCheck(copy) + "; then\n"
                + "    if awk -f - '" + src + "' > '" + tmp + "' <<'EOF' && [ -s '" + tmp + "' ]\n"
                + buildAwkProgram(closingTag, entryTag, remove, add)
                + "EOF\n"
                + "    then\n"
                + "      chown \"$(stat -c '%u:%g' '" + src + "')\" '" + tmp + "' 2>/dev/null || true\n"
                + "      chmod \"$(stat -c '%a' '" + src + "')\" '" + tmp + "' 2>/dev/null || true\n"
                + "      LBL=$(ctx_of '" + src + "'); case \"$LBL\" in u:object_r:*:s0) chcon \"$LBL\" '" + tmp + "' 2>/dev/null || true;; esac\n"
                + "      if mv -f '" + tmp + "' '" + copy + "'; then\n"
                + mountBindNsCmd(copy, src)
                + "        if " + isLiveBoundCheck(copy) + "; then\n"
                + "          echo \"[OK] Bound " + label + "\"\n"
                + "        else\n"
                + "          echo \"[ERR] Bind " + label + " not visible in init\"\n"
                + "        fi\n"
                + "      else\n"
                + "        rm -f '" + tmp + "'\n"
                + "        echo \"[ERR] Move " + label + " failed\"\n"
                + "      fi\n"
                + "    else\n"
                + "      rm -f '" + tmp + "'\n"
                + "      echo \"[ERR] Prepare " + label + " failed\"\n"
                + "    fi\n"
                + "  fi\n"
                + "else\n"
                + "  echo \"[SKIP] " + label + " missing\"\n"
                + "fi\n";
    }

    private static String buildAwkProgram(String closingTag, String entryTag,
                                          String[][] remove, String[][] add) {
        StringBuilder sb = new StringBuilder();
        for (String[] entry : remove) {
            sb.append("index($0, \"name=\\\"").append(entry[0]).append("\\\"\")");
            if (!entry[1].isEmpty()) {
                sb.append(" && index($0, \"").append(entry[1]).append("\")");
            }
            sb.append(" { next }\n");
        }
        for (int i = 0; i < add.length; i++) {
            sb.append("index($0, \"name=\\\"").append(add[i][0]).append("\\\"\") { seen").append(i).append("=1 }\n");
        }
        String escapedClose = closingTag.replace("/", "\\/");
        sb.append("/").append(escapedClose).append("/ {\n");
        for (int i = 0; i < add.length; i++) {
            String tag = add[i][1].isEmpty()
                    ? "<" + entryTag + " name=\\\"" + add[i][0] + "\\\"/>"
                    : "<" + entryTag + " name=\\\"" + add[i][0] + "\\\" args=\\\"" + add[i][1] + "\\\"/>";
            sb.append("  if (!seen").append(i).append(") print \"\\t").append(tag).append("\"\n");
        }
        sb.append("}\n{ print }\n");
        return sb.toString();
    }

    private static String mountWeatherAssets() {
        String dirs = String.join(" ", WEATHER_SEARCH_DIRS);
        return "W_ASSETS=''\n"
                + "for d in " + dirs + "; do\n"
                + "  if [ -d \"$d/coe2_coz_weather\" ] && [ -d \"$d/coe2_coz_orbuculum\" ]; then W_ASSETS=\"$d\"; break; fi\n"
                + "done\n"
                + "if [ -n \"$W_ASSETS\" ]; then\n"
                + unmountIfBound(WP_MERGED, WP_TARGET, "weather assets")
                + "  if [ -d '" + WP_TARGET + "' ] && ! " + isBoundCheck(WP_MERGED) + "; then\n"
                + "    if rm -rf '" + WP_MERGED + "' && mkdir -p '" + WP_MERGED + "' "
                + "&& cp -a '" + WP_TARGET + "'/. '" + WP_MERGED + "'/ "
                + "&& cp -R \"$W_ASSETS/coe2_coz_weather\" \"$W_ASSETS/coe2_coz_orbuculum\" '" + WP_MERGED + "'/; then\n"
                + "      chmod 755 '" + WP_MERGED + "' '" + WP_MERGED + "/coe2_coz_weather' '" + WP_MERGED + "/coe2_coz_orbuculum' 2>/dev/null || true\n"
                + "      chmod 644 '" + WP_MERGED + "/coe2_coz_weather'/* '" + WP_MERGED + "/coe2_coz_orbuculum'/* 2>/dev/null || true\n"
                + "      WLBL=$(ctx_of '" + WP_TARGET + "'); case \"$WLBL\" in u:object_r:*:s0) chcon -R \"$WLBL\" '" + WP_MERGED + "' 2>/dev/null || true;; esac\n"
                + mountBindNsCmd(WP_MERGED, WP_TARGET)
                + "      if " + isLiveBoundCheck(WP_MERGED) + "; then\n"
                + "        echo \"[OK] Bound Weather & Orbuculum assets\"\n"
                + "      else\n"
                + "        echo \"[ERR] Bind weather assets not visible in init\"\n"
                + "      fi\n"
                + "    else\n"
                + "      echo \"[ERR] Stage weather assets failed\"\n"
                + "    fi\n"
                + "  fi\n"
                + "else\n"
                + "  echo \"[SKIP] Weather assets not staged\"\n"
                + "fi\n";
    }
}
