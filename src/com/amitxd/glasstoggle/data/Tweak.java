package com.amitxd.glasstoggle.data;

import android.content.Context;

public final class Tweak {
    private static final String APP_FEATURE_URI =
            "content://com.oplus.customize.coreapp.configmanager.configprovider.AppFeatureProvider/app_feature";

    public final String prefKey;
    public final String title;
    public final String settingLabel;
    public final String description;
    public final boolean defaultEnabled;
    public final String enableCmd;
    public final String disableCmd;
    public final boolean restartLauncher;
    public final boolean restartSystemUi;

    private Tweak(String prefKey, String title, String settingLabel, String description,
                  boolean defaultEnabled, String enableCmd, String disableCmd,
                  boolean restartLauncher, boolean restartSystemUi) {
        this.prefKey = prefKey;
        this.title = title;
        this.settingLabel = settingLabel;
        this.description = description;
        this.defaultEnabled = defaultEnabled;
        this.enableCmd = enableCmd;
        this.disableCmd = disableCmd;
        this.restartLauncher = restartLauncher;
        this.restartSystemUi = restartSystemUi;
    }

    private static Tweak appFeature(String prefKey, String title, String feature, String description,
                                    boolean defaultEnabled, String extraEnable,
                                    boolean restartLauncher, boolean restartSystemUi) {
        String del = "content delete --uri '" + APP_FEATURE_URI + "' --where \"featurename='" + feature + "'\" >/dev/null 2>&1 || true";
        String ins = "content insert --uri '" + APP_FEATURE_URI + "' --bind 'featurename:s:" + feature
                + "' --bind 'parameters:s:boolean\\:true' --bind 'lists:s:[]'";
        String enableCmd = del + "\n" + ins + (extraEnable == null ? "" : "\n" + extraEnable);
        return new Tweak(prefKey, title, feature, description, defaultEnabled,
                enableCmd, del, restartLauncher, restartSystemUi);
    }

    public static final Tweak[] ALL = {
            new Tweak("opt_gauss",
                    "Gaussian blur",
                    "debug.systemui.gaussblur_level = 1",
                    "Frosted blur behind Control Center and notifications.",
                    true,
                    "setprop debug.systemui.gaussblur_level 1",
                    "setprop debug.systemui.gaussblur_level -1",
                    false, false),
            new Tweak("opt_live_alerts",
                    "Live Alerts blur",
                    "debug.systemui.anim_level = 1",
                    "Wallpaper shows through music and timer alerts.",
                    true,
                    "setprop debug.systemui.anim_level 1",
                    "setprop debug.systemui.anim_level ''",
                    false, false),
            new Tweak("opt_material",
                    "Material blur",
                    "system_material_blur_enable = 1",
                    "Translucent tile and notification card surfaces.",
                    true,
                    "settings put system system_material_blur_enable 1 && settings put system system_material_blur_changed_by_user 1",
                    "settings put system system_material_blur_enable 0",
                    false, false),
            new Tweak("opt_window",
                    "Window blurs",
                    "disable_window_blurs = 0",
                    "Allows Android to render background window blur.",
                    true,
                    "settings put global disable_window_blurs 0",
                    "settings put global disable_window_blurs 1",
                    false, false),
            new Tweak("opt_wallpaper",
                    "Wallpaper app-open blur",
                    "animationBlurrySwitch = 1",
                    "Blurs wallpaper while apps open and close.",
                    false,
                    "settings put system animationBlurrySwitch 1",
                    "settings put system animationBlurrySwitch 0",
                    false, false),
            new Tweak("opt_reload_ui",
                    "SystemUI reload",
                    "am crash com.android.systemui",
                    "Restarts SystemUI so changes take effect immediately.",
                    true,
                    "am crash com.android.systemui",
                    "am crash com.android.systemui",
                    false, false)
    };

    public static final Tweak[] ROOT_LAUNCHER = {
            appFeature("root_stacked_recents",
                    "Stacked Recents",
                    "com.android.launcher.support_stack_recents",
                    "Cascading recents layout even on anim_level 3.",
                    true,
                    "settings put secure key_recent_style stacked",
                    true, false),
            appFeature("root_recent_ux_opt",
                    "Recent UX optimization",
                    "com.android.launcher.recent_ux_optimization",
                    "ColorOS recents layout and gesture optimizations.",
                    false,
                    null,
                    true, false),
            appFeature("root_anim_a_as_a_plus",
                    "Treat tier A as A+",
                    "com.android.launcher.animation_level_a_as_a_plus",
                    "Unlocks flagship tier checks when anim_level is 2.",
                    false,
                    null,
                    true, false),
            appFeature("root_operator_gaussian",
                    "Operator Gaussian blur",
                    "com.android.launcher.OPERATOR_SHOW_GAUSSIAN",
                    "Shows Gaussian blur where gated by region/carrier.",
                    false,
                    null,
                    true, false),
            appFeature("root_support_light_os",
                    "Support in lightweight OS",
                    "com.android.launcher.SUPPORT_IN_LIGHT_WEIGHT_OS",
                    "Enables launcher features gated behind LightOS.",
                    false,
                    null,
                    true, false),
            appFeature("root_upgrade_material_blur",
                    "Upgrade material blur",
                    "com.oplus.blur.support_upgrade_anim_material_blur",
                    "Upgraded material blur during launcher animations.",
                    false,
                    null,
                    true, false),
            appFeature("root_icon_blur",
                    "Icon blur",
                    "com.android.launcher.is_support_icon_blur",
                    "Blur effect on launcher app icons.",
                    false,
                    null,
                    true, false),
            appFeature("root_dynamic_blur",
                    "Dynamic launcher blur",
                    "com.android.launcher.support_dynamic_blur",
                    "Real-time dynamic blur across launcher surfaces.",
                    false,
                    null,
                    true, false),
            appFeature("root_spring_app_start",
                    "Spring app-open animation",
                    "com.android.launcher.support_spring_animation_app_start",
                    "Spring physics when launching apps.",
                    false,
                    null,
                    true, false),
            appFeature("root_spring_anim_thread",
                    "Dedicated spring thread",
                    "com.android.launcher.spring_animation_in_anim_thread",
                    "Runs spring animations off the main thread.",
                    false,
                    null,
                    true, false),
            appFeature("root_startup_speed_enhanced",
                    "Enhanced launch speed",
                    "com.android.launcher.startup_animation_speed_default_enhanced",
                    "Snappier default app launch animation speed.",
                    false,
                    null,
                    true, false),
            appFeature("root_app_launch_s_anim",
                    "S-tier app launch anim",
                    "com.android.launcher.APP_LAUNCH_S_ANIMATION",
                    "Flagship S-tier app launch animation curve.",
                    false,
                    null,
                    true, false),
            appFeature("root_inspiration_clock_attr",
                    "Inspiration clock extras",
                    "com.android.launcher.FEATURE_INSPIRATION_CLOCK_ATTR_ENABLE",
                    "Extra attributes for inspiration lock clocks.",
                    false,
                    null,
                    true, false),
            appFeature("root_taskbar_enable",
                    "Floating taskbar",
                    "com.android.launcher.TASKBAR_ENABLE",
                    "Enables launcher floating taskbar toggle.",
                    false,
                    null,
                    true, false)
    };

    public static final Tweak[] ROOT_SYSTEMUI = {
            appFeature("root_livealert_light",
                    "Live Alerts edge light",
                    "com.oplus.systemui.livealert_effect_light.enable",
                    "Edge-light glow effect on Live Alerts pills.",
                    true,
                    null,
                    false, true),
            appFeature("root_capsule_metaball",
                    "Live Alerts metaball",
                    "com.android.systemui.notification_capsule_meta_ball",
                    "Fluid metaball transition on capsule alerts.",
                    false,
                    null,
                    false, true),
            appFeature("root_volume_blur",
                    "Volume dynamic blur",
                    "com.android.systemui.volume_dynamic_blur.enable",
                    "Dynamic blur behind the volume slider.",
                    false,
                    null,
                    false, true),
            appFeature("root_bouncer_blur",
                    "Bouncer wallpaper blur",
                    "com.android.systemui.enable_bouncer_wallpaper_blur",
                    "Blurred wallpaper behind the PIN unlock screen.",
                    false,
                    null,
                    false, true),
            appFeature("root_lightos_vfx",
                    "LightOS VFX",
                    "com.android.systemui.enable_soa_vfx_in_light_os",
                    "Visual effects normally gated off in LightOS.",
                    false,
                    null,
                    false, true),
            appFeature("root_panoramic_aod",
                    "Panoramic AOD",
                    "com.oplus.systemui.panoramic_aod.enable",
                    "Full-screen panoramic Always-On Display.",
                    false,
                    null,
                    false, true),
            appFeature("root_kg_effect_light",
                    "Keyguard edge light",
                    "com.oplus.systemui.keyguard_effect_light_enable",
                    "Glowing edge-light effect on lockscreen.",
                    false,
                    null,
                    false, true),
            appFeature("root_water_ripple",
                    "Water ripple animation",
                    "com.android.systemui.support_upgrade_anim_waterripple",
                    "Water-ripple effect on charge and unlock.",
                    false,
                    null,
                    false, true),
            appFeature("root_adjustable_flashlight",
                    "Adjustable flashlight",
                    "com.oplus.systemui.enable_multimode_adjustable_flashlight",
                    "Multi-level flashlight brightness slider.",
                    false,
                    null,
                    false, true),
            appFeature("root_texture_effect",
                    "Texture glass effect",
                    "com.oplus.appcompat.texture_effect.Enable",
                    "AppCompat textured glass rendering.",
                    false,
                    null,
                    false, true),
            appFeature("root_more_swipeup",
                    "Extra swipe-up gestures",
                    "com.android.systemui.support_more_swipup_gestures",
                    "Enables additional swipe-up gesture actions.",
                    false,
                    null,
                    false, true),
            appFeature("root_kg_widget",
                    "Lockscreen widgets",
                    "com.android.systemui.support_keyguard_widget",
                    "Enables widget support on lockscreen.",
                    false,
                    null,
                    false, true),
            appFeature("root_sb_region_sampling",
                    "Adaptive status bar tint",
                    "com.android.systemui.status_bar_always_use_region_sampling",
                    "Always sample background for status bar color.",
                    false,
                    null,
                    false, true)
    };

    public static String buildCommand(Context ctx, boolean enable) {
        StringBuilder sb = new StringBuilder();
        for (Tweak t : ALL) {
            if (!Prefs.getOpt(ctx, t.prefKey, t.defaultEnabled)) continue;
            if (sb.length() > 0) sb.append(" && ");
            sb.append(enable ? t.enableCmd : t.disableCmd);
        }
        return sb.length() == 0 ? "true" : sb.toString();
    }

    public static String buildRootCommand(Context ctx, boolean enable) {
        StringBuilder sb = new StringBuilder();
        boolean launcher = false;
        boolean sysui = false;
        Tweak[][] groups = {ROOT_LAUNCHER, ROOT_SYSTEMUI};
        for (Tweak[] group : groups) {
            for (Tweak t : group) {
                boolean on = enable && Prefs.getOpt(ctx, t.prefKey, t.defaultEnabled);
                sb.append(on ? t.enableCmd : t.disableCmd).append('\n');
                launcher |= t.restartLauncher;
                sysui |= t.restartSystemUi;
            }
        }
        int level = enable ? Prefs.getAnimLevel(ctx) : 3;
        sb.append("setprop persist.sys.oplus.anim_level ").append(level).append('\n');
        if (launcher) sb.append("am force-stop com.android.launcher\n");
        if (sysui) sb.append("am crash com.android.systemui\n");
        return sb.toString();
    }
}
