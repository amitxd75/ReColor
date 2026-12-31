package com.amitxd.glasstoggle.data;

public final class Tweak {
    public static final String APP_FEATURE_URI =
            "content://com.oplus.customize.coreapp.configmanager.configprovider.AppFeatureProvider/app_feature";

    public final String prefKey;
    public final String title;
    public final String settingLabel;
    public final String description;
    public final String[] features;
    public final String[] featureParams;
    public final boolean defaultEnabled;
    public final String enableCmd;
    public final String disableCmd;
    public final boolean restartLauncher;
    public final boolean restartSystemUi;
    public final boolean requiresBaseBlur;

    private Tweak(String prefKey, String title, String settingLabel, String description,
                  String[] features, String[] featureParams, boolean defaultEnabled,
                  String enableCmd, String disableCmd, boolean restartLauncher,
                  boolean restartSystemUi, boolean requiresBaseBlur) {
        this.prefKey = prefKey;
        this.title = title;
        this.settingLabel = settingLabel;
        this.description = description;
        this.features = features;
        this.featureParams = featureParams;
        this.defaultEnabled = defaultEnabled;
        this.enableCmd = enableCmd;
        this.disableCmd = disableCmd;
        this.restartLauncher = restartLauncher;
        this.restartSystemUi = restartSystemUi;
        this.requiresBaseBlur = requiresBaseBlur;
    }

    private Tweak withLabel(String label) {
        return new Tweak(prefKey, title, label, description, features, featureParams,
                defaultEnabled, enableCmd, disableCmd, restartLauncher, restartSystemUi, requiresBaseBlur);
    }

    private static Tweak adb(String prefKey, String title, String label, String description,
                             boolean defaultEnabled, String enableCmd, String disableCmd) {
        return new Tweak(prefKey, title, label, description, new String[0], new String[0],
                defaultEnabled, enableCmd, disableCmd, false, false, false);
    }

    private static String[] boolParams(int count) {
        String[] params = new String[count];
        for (int i = 0; i < count; i++) params[i] = "boolean:true";
        return params;
    }

    private static Tweak launcherGroup(String prefKey, String title, String[] features,
                                       String description, boolean defaultEnabled,
                                       String extraEnable, String extraDisable,
                                       boolean requiresBaseBlur) {
        return launcherGroupTyped(prefKey, title, features, boolParams(features.length),
                description, defaultEnabled, extraEnable, extraDisable, requiresBaseBlur);
    }

    private static Tweak launcherGroupTyped(String prefKey, String title, String[] features,
                                            String[] params, String description, boolean defaultEnabled,
                                            String extraEnable, String extraDisable,
                                            boolean requiresBaseBlur) {
        return appFeatures(prefKey, title, features, params, description, defaultEnabled,
                extraEnable, extraDisable, true, false, requiresBaseBlur);
    }

    private static Tweak systemUiGroup(String prefKey, String title, String[] features,
                                       String description, boolean defaultEnabled,
                                       boolean requiresBaseBlur) {
        return appFeatures(prefKey, title, features, boolParams(features.length), description, defaultEnabled,
                null, null, false, true, requiresBaseBlur);
    }

    private static Tweak wallpaperGroup(String prefKey, String title, String[] features,
                                        String[] params, String description) {
        return appFeatures(prefKey, title, features, params, description, false,
                null, null, true, true, false);
    }

    private static Tweak appFeatures(String prefKey, String title, String[] features,
                                     String[] params, String description, boolean defaultEnabled,
                                     String extraEnable, String extraDisable,
                                     boolean restartLauncher, boolean restartSystemUi,
                                     boolean requiresBaseBlur) {
        StringBuilder ins = new StringBuilder();
        StringBuilder del = new StringBuilder();
        StringBuilder label = new StringBuilder();
        for (int i = 0; i < features.length; i++) {
            String f = features[i];
            String p = params[i];
            if (i > 0) {
                ins.append('\n');
                del.append('\n');
                label.append('\n');
            }
            label.append(f);
            if (!p.isEmpty() && !"boolean:true".equals(p)) {
                label.append(" (").append(p).append(')');
            }
            String shortName = f.substring(f.lastIndexOf('.') + 1);
            ins.append(TweakCommands.insertFeature(f, p, shortName));
            del.append(TweakCommands.deleteFeature(f, shortName));
        }
        String enableCmd = ins.toString() + (extraEnable == null ? "" : "\n" + extraEnable);
        String disableCmd = del.toString() + (extraDisable == null ? "" : "\n" + extraDisable);
        return new Tweak(prefKey, title, label.toString(), description, features, params,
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
                    false),
            launcherGroupTyped("root_launcher_premium",
                    "High-tier device flag",
                    new String[]{"com.android.launcher.DEVICE_LEVEL_HIGH"},
                    new String[]{""},
                    "Marks launcher as high-tier device for flagship visual checks.",
                    false,
                    null,
                    null,
                    false),
            launcherGroupTyped("root_launcher_motion",
                    "Flagship launcher motion",
                    new String[]{
                            "com.android.launcher.APP_LAUNCH_S_ANIMATION",
                            "com.android.launcher.spring_animation_in_anim_thread",
                            "com.android.launcher.recent_ux_optimization"
                    },
                    new String[]{"", "", ""},
                    "S-tier app-open animation, dedicated spring thread, and recents UX optimizations.",
                    false,
                    null,
                    null,
                    false).withLabel("3 animation & recents flags")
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
            systemUiGroup("root_texture_effect",
                    "Texture & light effect",
                    new String[]{"com.oplus.appcompat.texture_effect.Enable"},
                    "Required for Live Alerts and media card light effects.",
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
                    boolParams(1),
                    "Subtle white rim highlight, inner shadow, and translucent card tint on capsule & shade.",
                    true,
                    TweakCommands.putSystem("system_material_stroke_enable", "1"),
                    null,
                    false,
                    true,
                    true)
    };

    public static final Tweak[] ROOT_WALLPAPERS = {
            wallpaperGroup("root_wp_all",
                    "Wallpaper & theme extras",
                    new String[]{
                            "com.oplus.wallpapers.weather_mountain_wallpaper",
                            "com.oplus.wallpapers.livephoto_wallpaper",
                            "com.oplus.wallpapers.video_wallpaper",
                            "com.android.wallpaper.livepicker.intuition_wallpaper",
                            "com.oplus.wallpapers.clock_photoframe_theme",
                            "com.oplus.wallpapers.ai_smart_layout",
                            "com.oplus.wallpapers.ai_camera_movement",
                            "com.oplus.wallpapers.wallpaper_blur",
                            "com.oplus.wallpapers.os_version_type",
                            "com.oplus.wallpapers.online_wallpaper",
                            "com.oplus.wallpapers.online_theme"
                    },
                    new String[]{
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "int:2",
                            "String:FULL_WEIGHT",
                            "boolean:true",
                            "boolean:true"
                    },
                    "Live wallpapers, photo frame clock, AI layout & camera depth, blur level 2, FULL_WEIGHT tier, and online themes.")
                    .withLabel("11 wallpaper & theme flags")
    };

    public static int rootTotalCount() {
        return ROOT_LAUNCHER.length + ROOT_SYSTEMUI.length + ROOT_WALLPAPERS.length;
    }

    public static Tweak[] allRootTweaks() {
        Tweak[] out = new Tweak[rootTotalCount()];
        int pos = 0;
        System.arraycopy(ROOT_LAUNCHER, 0, out, pos, ROOT_LAUNCHER.length);
        pos += ROOT_LAUNCHER.length;
        System.arraycopy(ROOT_SYSTEMUI, 0, out, pos, ROOT_SYSTEMUI.length);
        pos += ROOT_SYSTEMUI.length;
        System.arraycopy(ROOT_WALLPAPERS, 0, out, pos, ROOT_WALLPAPERS.length);
        return out;
    }
}
