package com.amitxd.glasstoggle.data;

public final class Tweak {
    public static final String APP_FEATURE_URI =
            "content://com.oplus.customize.coreapp.configmanager.configprovider.AppFeatureProvider/app_feature";

    public final String prefKey;
    public final String title;
    public final String settingLabel;
    public final String description;
    public final String[] features;
    public final boolean defaultEnabled;
    public final String enableCmd;
    public final String disableCmd;
    public final boolean restartLauncher;
    public final boolean restartSystemUi;
    public final boolean requiresBaseBlur;

    private Tweak(String prefKey, String title, String settingLabel, String description,
                  String[] features, boolean defaultEnabled, String enableCmd, String disableCmd,
                  boolean restartLauncher, boolean restartSystemUi, boolean requiresBaseBlur) {
        this.prefKey = prefKey;
        this.title = title;
        this.settingLabel = settingLabel;
        this.description = description;
        this.features = features;
        this.defaultEnabled = defaultEnabled;
        this.enableCmd = enableCmd;
        this.disableCmd = disableCmd;
        this.restartLauncher = restartLauncher;
        this.restartSystemUi = restartSystemUi;
        this.requiresBaseBlur = requiresBaseBlur;
    }

    private static Tweak adb(String prefKey, String title, String label, String description,
                             boolean defaultEnabled, String enableCmd, String disableCmd) {
        return new Tweak(prefKey, title, label, description, new String[0],
                defaultEnabled, enableCmd, disableCmd, false, false, false);
    }

    private static Tweak launcherGroup(String prefKey, String title, String[] features,
                                       String description, boolean defaultEnabled,
                                       String extraEnable, String extraDisable,
                                       boolean requiresBaseBlur) {
        return appFeatures(prefKey, title, features, description, defaultEnabled,
                extraEnable, extraDisable, true, false, requiresBaseBlur);
    }

    private static Tweak systemUiGroup(String prefKey, String title, String[] features,
                                       String description, boolean defaultEnabled,
                                       boolean requiresBaseBlur) {
        return appFeatures(prefKey, title, features, description, defaultEnabled,
                null, null, false, true, requiresBaseBlur);
    }

    private static Tweak appFeatures(String prefKey, String title, String[] features,
                                     String description, boolean defaultEnabled,
                                     String extraEnable, String extraDisable,
                                     boolean restartLauncher, boolean restartSystemUi,
                                     boolean requiresBaseBlur) {
        StringBuilder ins = new StringBuilder();
        StringBuilder del = new StringBuilder();
        StringBuilder label = new StringBuilder();
        for (int i = 0; i < features.length; i++) {
            String f = features[i];
            if (i > 0) {
                ins.append('\n');
                del.append('\n');
                label.append('\n');
            }
            label.append(f);
            String shortName = f.substring(f.lastIndexOf('.') + 1);
            ins.append(TweakCommands.insertFeature(f, shortName));
            del.append(TweakCommands.deleteFeature(f, shortName));
        }
        String enableCmd = ins.toString() + (extraEnable == null ? "" : "\n" + extraEnable);
        String disableCmd = del.toString() + (extraDisable == null ? "" : "\n" + extraDisable);
        return new Tweak(prefKey, title, label.toString(), description, features,
                defaultEnabled, enableCmd, disableCmd, restartLauncher, restartSystemUi, requiresBaseBlur);
    }

    public static final Tweak[] ALL = {
            adb("opt_gauss",
                    "Gaussian blur",
                    "debug.systemui.gaussblur_level = 1",
                    "Frosted blur behind Control Center and notifications (default empty / -1, resets on reboot).",
                    true,
                    "setprop debug.systemui.gaussblur_level 1",
                    "setprop debug.systemui.gaussblur_level -1"),
            adb("opt_live_alerts",
                    "Live Alerts blur",
                    "debug.systemui.anim_level = 1",
                    "Wallpaper shows through music and timer alerts.",
                    true,
                    "setprop debug.systemui.anim_level 1",
                    "setprop debug.systemui.anim_level ''"),
            adb("opt_material",
                    "Material blur",
                    "system_material_blur_enable = 1",
                    "Translucent tile and notification card surfaces.",
                    true,
                    "settings put system system_material_blur_enable 1 && settings put system system_material_blur_changed_by_user 1",
                    "settings put system system_material_blur_enable 0"),
            adb("opt_window",
                    "Window blurs",
                    "disable_window_blurs = 0",
                    "Allows Android to render background window blur.",
                    true,
                    "settings put global disable_window_blurs 0",
                    "settings put global disable_window_blurs 1"),
            adb("opt_wallpaper",
                    "Wallpaper app-open blur",
                    "animationBlurrySwitch = 1",
                    "Blurs wallpaper while apps open and close.",
                    true,
                    "settings put system animationBlurrySwitch 1",
                    "settings put system animationBlurrySwitch 0"),
            adb("opt_reload_ui",
                    "SystemUI reload",
                    "am crash com.android.systemui",
                    "Restarts SystemUI so changes take effect immediately.",
                    true,
                    "am crash com.android.systemui",
                    "am crash com.android.systemui")
    };

    public static final Tweak[] ROOT_LAUNCHER = {
            launcherGroup("root_stacked_recents",
                    "Stacked Recents",
                    new String[]{"com.android.launcher.support_stack_recents"},
                    "Cascading recents layout even at anim_level 3.",
                    true,
                    TweakCommands.putSecure("key_recent_style", "stacked"),
                    TweakCommands.deleteSecure("key_recent_style"),
                    false),
            launcherGroup("root_launcher_blur",
                    "Launcher blur",
                    new String[]{
                            "com.oplus.blur.support_upgrade_anim_material_blur",
                            "com.android.launcher.support_dynamic_blur"
                    },
                    "Dynamic blur and upgraded material blur on launcher surfaces.",
                    false,
                    null,
                    null,
                    true),
            launcherGroup("root_anim_a_as_a_plus",
                    "Treat tier A as A+",
                    new String[]{"com.android.launcher.animation_level_a_as_a_plus"},
                    "Unlocks flagship A+ tier checks when anim_level is 2.",
                    false,
                    null,
                    null,
                    false),
            launcherGroup("root_spring_app_start",
                    "Spring app-open",
                    new String[]{"com.android.launcher.support_spring_animation_app_start"},
                    "Spring physics curve when launching apps.",
                    false,
                    null,
                    null,
                    false)
    };

    public static final Tweak[] ROOT_SYSTEMUI = {
            systemUiGroup("root_livealert_effects",
                    "Live Alerts effects",
                    new String[]{
                            "com.oplus.systemui.livealert_effect_light.enable",
                            "com.android.systemui.notification_capsule_meta_ball"
                    },
                    "Edge-light glow and fluid metaball transitions on Live Alerts.",
                    true,
                    true),
            systemUiGroup("root_sysui_blur",
                    "Volume & bouncer blur",
                    new String[]{
                            "com.android.systemui.volume_dynamic_blur.enable",
                            "com.android.systemui.enable_bouncer_wallpaper_blur"
                    },
                    "Dynamic blur on volume slider and PIN unlock screen.",
                    false,
                    true),
            appFeatures("root_notif_lightfeature",
                    "Capsule & notification rim",
                    new String[]{"com.oplus.systemui.enable_lightfeature_notificationshade"},
                    "Subtle white rim highlight, inner shadow, and translucent card tint on capsule & shade.",
                    true,
                    TweakCommands.putSystem("system_material_stroke_enable", "1"),
                    null,
                    false,
                    true,
                    true)
    };

    public static int rootTotalCount() {
        return ROOT_LAUNCHER.length + ROOT_SYSTEMUI.length;
    }

    public static Tweak[] allRootTweaks() {
        Tweak[] out = new Tweak[ROOT_LAUNCHER.length + ROOT_SYSTEMUI.length];
        System.arraycopy(ROOT_LAUNCHER, 0, out, 0, ROOT_LAUNCHER.length);
        System.arraycopy(ROOT_SYSTEMUI, 0, out, ROOT_LAUNCHER.length, ROOT_SYSTEMUI.length);
        return out;
    }
}
