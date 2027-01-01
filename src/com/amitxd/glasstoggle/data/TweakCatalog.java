package com.amitxd.glasstoggle.data;

public final class TweakCatalog {
    private TweakCatalog() {}

    public static final Tweak[] ALL = {
            Tweak.adb("opt_gauss",
                    "Gaussian blur",
                    "debug.systemui.gaussblur_level = 1",
                    "Frosted blur behind Control Center and notifications (auto-cleared on anim_level 1–2 or flagship tier; resets on reboot).",
                    true,
                    TweakCommands.setDebugPropIfStock("debug.systemui.gaussblur_level", "1", "''"),
                    TweakCommands.setProp("debug.systemui.gaussblur_level", "''")),
            Tweak.adb("opt_live_alerts",
                    "Live Alerts blur & glow",
                    "debug.systemui.anim_level = 1",
                    "Unlocks SystemUIPlugin Live Alert glow and fullscreen album art blur at anim_level 3 (auto-cleared on anim_level 1–2 or flagship tier; resets on reboot).",
                    true,
                    TweakCommands.setDebugPropIfStock("debug.systemui.anim_level", "1", "''"),
                    TweakCommands.setProp("debug.systemui.anim_level", "''")),
            Tweak.adb("opt_material",
                    "Material blur",
                    "system_material_blur_enable = 1",
                    "Translucent tile and notification card surfaces.",
                    true,
                    TweakCommands.adbPut("system", "system_material_blur_enable", "1")
                            + " && " + TweakCommands.adbPut("system", "system_material_blur_changed_by_user", "1"),
                    TweakCommands.adbPut("system", "system_material_blur_enable", "0")),
            Tweak.adb("opt_window",
                    "Window blurs",
                    "disable_window_blurs = 0",
                    "Allows Android to render background window blur.",
                    true,
                    TweakCommands.adbPut("global", "disable_window_blurs", "0"),
                    TweakCommands.adbPut("global", "disable_window_blurs", "1")),
            Tweak.adb("opt_wallpaper",
                    "Wallpaper app-open blur",
                    "animationBlurrySwitch = 1",
                    "Blurs wallpaper while apps open and close.",
                    true,
                    TweakCommands.adbPut("system", "animationBlurrySwitch", "1"),
                    TweakCommands.adbPut("system", "animationBlurrySwitch", "0")),
            Tweak.adb("opt_reload_ui",
                    "SystemUI reload",
                    "am crash com.android.systemui",
                    "Restarts SystemUI so changes take effect immediately.",
                    true,
                    TweakCommands.crashPkg("com.android.systemui"),
                    TweakCommands.crashPkg("com.android.systemui"))
    };

    public static final Tweak[] ROOT_LAUNCHER = {
            Tweak.category("root_launcher_tier_motion",
                    "Tier & motion",
                    "Tier A+, spring app-open & S-tier animations.",
                    new String[]{
                            "com.android.launcher.animation_level_a_as_a_plus",
                            "com.android.launcher.support_spring_animation_app_start",
                            "com.android.launcher.DEVICE_LEVEL_HIGH",
                            "com.android.launcher.APP_LAUNCH_S_ANIMATION",
                            "com.android.launcher.spring_animation_in_anim_thread",
                            "com.android.launcher.recent_ux_optimization"
                    },
                    new String[]{
                            "boolean:true",
                            "boolean:true",
                            "",
                            "",
                            "",
                            ""
                    },
                    new String[]{
                            "Treat tier A as A+",
                            "Spring app-open",
                            "High-tier device flag",
                            "S-tier app launch",
                            "Spring anim thread",
                            "Recents UX polish"
                    },
                    new String[]{
                            "anim_level 2 only",
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels"
                    },
                    new String[]{
                            "Makes Launcher treat anim_level 2 (tier A) as tier A+ (1). Verified in ty8.java: has no effect when anim_level is already 1 or 3.",
                            "Enables spring physics curve when opening apps. Verified in my.java:463: defaults to true whenever platform animation level is not 1.",
                            "Reports high-tier device flag inside Launcher for flagship visual checks.",
                            "Enables S-tier app-open and close transition animations in Launcher.",
                            "Runs spring animations on a dedicated animation thread to reduce stutter.",
                            "Enables newer Recents gesture and layout polish flags in Launcher (also auto-enabled on SDK 37+ when not light OS)."
                    },
                    new String[]{
                            "root_anim_a_as_a_plus",
                            "root_spring_app_start",
                            "root_launcher_premium",
                            "root_launcher_motion",
                            "root_launcher_motion",
                            "root_launcher_motion"
                    },
                    new boolean[]{false, false, false, false, false, false},
                    null, null, true, false, false),
            Tweak.category("root_launcher_blur",
                    "Launcher blur",
                    "Dynamic & upgraded material blur.",
                    new String[]{
                            "com.oplus.blur.support_upgrade_anim_material_blur",
                            "com.android.launcher.support_dynamic_blur"
                    },
                    new String[]{"boolean:true", "boolean:true"},
                    new String[]{
                            "Upgrade material blur",
                            "Dynamic launcher blur"
                    },
                    new String[]{
                            "anim_level 1–2",
                            "Needs base blur"
                    },
                    new String[]{
                            "Enables upgraded material blur transitions on Launcher animations. Works at anim_level 1 (or 2 with Treat tier A as A+).",
                            "Verified in ty8.gdk(): directly enables dynamic blur at all levels, though visible blur still requires base blur settings."
                    },
                    new String[]{"root_launcher_blur", "root_launcher_blur"},
                    new boolean[]{false, false},
                    null, null, true, false, true),
            Tweak.category("root_stacked_recents",
                    "Stacked Recents",
                    "Cascading recents cards on all levels.",
                    new String[]{"com.android.launcher.support_stack_recents"},
                    new String[]{"boolean:true"},
                    new String[]{"Stacked recents"},
                    new String[]{"All levels"},
                    new String[]{"Enables iOS-style cascading stacked Recents cards and writes key_recent_style = stacked."},
                    new String[]{"root_stacked_recents"},
                    new boolean[]{true},
                    TweakCommands.putSecure("key_recent_style", "stacked"),
                    TweakCommands.deleteSecure("key_recent_style"),
                    true, false, false),
            Tweak.category("root_launcher_flags",
                    "All-in-One launcher flags",
                    "Recents vibration, GC, layout & search.",
                    new String[]{
                            "com.android.launcher.NEW_RECENTS_VIBRATION",
                            "com.android.launcher.gc_when_user_present",
                            "com.android.launcher.DISABLE_USE_NEW_LAYOUT",
                            "com.android.launcher.widget.auto_add_search"
                    },
                    new String[]{"", "boolean:true", "", ""},
                    new String[]{
                            "New recents vibration",
                            "GC on unlock",
                            "Disable new layout",
                            "Auto-add search widget"
                    },
                    new String[]{
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels"
                    },
                    new String[]{
                            "Enables the newer Recents haptic vibration flag in Launcher.",
                            "Requests garbage collection when the user unlocks the device.",
                            "Disables the alternate new Launcher layout flag.",
                            "Enables auto-adding the search widget in Launcher."
                    },
                    new String[]{
                            "root_launcher_flags", "root_launcher_flags",
                            "root_launcher_flags", "root_launcher_flags"
                    },
                    new boolean[]{false, false, false, false},
                    null, null, true, false, false)
    };

    public static final Tweak[] ROOT_SYSTEMUI = {
            Tweak.category("root_sysui_effects",
                    "Live Alerts & rim",
                    "Edge glow, metaball, texture & shade rim.",
                    new String[]{
                            "com.oplus.systemui.livealert_effect_light.enable",
                            "com.android.systemui.notification_capsule_meta_ball",
                            "com.oplus.appcompat.texture_effect.Enable",
                            "com.oplus.systemui.enable_lightfeature_notificationshade",
                            "com.android.systemui.kg_light_os_level"
                    },
                    new String[]{"boolean:true", "boolean:true", "boolean:true", "boolean:true", "int:0"},
                    new String[]{
                            "Live Alerts edge glow",
                            "Capsule metaball",
                            "Texture & light effect",
                            "Shade & capsule rim",
                            "Disable Keyguard Light-OS"
                    },
                    new String[]{
                            "Needs base blur",
                            "All levels",
                            "anim_level 1–2",
                            "anim_level 1–2",
                            "All levels"
                    },
                    new String[]{
                            "Adds dynamic edge-light glow around Live Alerts / Dynamic Island capsules when blur/light effects are active.",
                            "Verified in NotificationFeatureOption.java:336: defaults to true on stock ColorOS whenever classic_anim_level != 2. Safe on all levels.",
                            "Verified in COUIMaterialStateManager.java:289: strictly disabled when anim_level is 3 or higher. Requires anim_level 1 or 2.",
                            "Adds rim highlight & translucent tint on shade/capsules and sets system_material_stroke_enable = 1 (gated by anim_level 1–2 in COUIMaterialStateManager).",
                            "Sets kg_light_os_level = int:0 (stock is int:1 on RMX5070). Verified in FeatureOption.java:389 and SmoothTransitionController: disables Keyguard Light-OS mode."
                    },
                    new String[]{
                            "root_livealert_effects",
                            "root_livealert_effects",
                            "root_texture_effect",
                            "root_notif_lightfeature",
                            "root_kg_light_os"
                    },
                    new boolean[]{true, true, true, true, false},
                    TweakCommands.putSystem("system_material_stroke_enable", "1"),
                    null,
                    false, true, true),
            Tweak.category("root_sysui_blur",
                    "Volume & bouncer blur",
                    "Slider & PIN screen background blur.",
                    new String[]{
                            "com.android.systemui.volume_dynamic_blur.enable",
                            "com.android.systemui.enable_bouncer_wallpaper_blur"
                    },
                    new String[]{"boolean:true", "boolean:true"},
                    new String[]{
                            "Volume slider blur",
                            "PIN bouncer blur"
                    },
                    new String[]{
                            "All levels",
                            "Needs base blur"
                    },
                    new String[]{
                            "Verified in VolumeMaterialCapability.java:85: overrides low Gaussian level (level 3) unless blocked by ro.oplus.display.disable.volume_blur=1 in the ROM.",
                            "Blurs wallpaper behind the PIN/pattern bouncer. Requires Gauss blur not disabled (level 1–2 or gaussblur_level=1); also blocked on 8-bit screens or non-local HBM optical FP."
                    },
                    new String[]{"root_sysui_blur", "root_sysui_blur"},
                    new boolean[]{false, false},
                    null, null, false, true, true),
            Tweak.category("root_settings_blur",
                    "Settings header blur",
                    "Flips high_light_func to false in Settings.",
                    new String[]{"com.android.settings.high_light_func"},
                    new String[]{"boolean:false"},
                    new String[]{"Settings header blur"},
                    new String[]{"All levels"},
                    new String[]{"Sets com.android.settings.high_light_func = boolean:false to enable translucent Settings header blur (supported by Persist across reboots)."},
                    new String[]{"root_settings_blur"},
                    new boolean[]{false},
                    "if pidof com.android.settings >/dev/null 2>&1; then am force-stop com.android.settings >/dev/null 2>&1 || true; fi",
                    TweakCommands.insertFeature("com.android.settings.high_light_func", "boolean:true", "high_light_func")
                            + "\nif pidof com.android.settings >/dev/null 2>&1; then am force-stop com.android.settings >/dev/null 2>&1 || true; fi",
                    false, false, false)
    };

    public static final Tweak[] ROOT_WALLPAPERS = {
            Tweak.category("root_wp_all",
                    "Wallpapers & themes",
                    "Live, video, AI layout, blur & online themes.",
                    new String[]{
                            "com.oplus.wallpapers.livephoto_wallpaper",
                            "com.oplus.wallpapers.video_wallpaper",
                            "com.android.wallpaper.livepicker.intuition_wallpaper",
                            "com.oplus.wallpapers.clock_photoframe_theme",
                            "com.oplus.wallpapers.ai_smart_layout",
                            "com.oplus.wallpapers.ai_camera_movement",
                            "com.oplus.wallpapers.wallpaper_blur",
                            "com.oplus.wallpapers.os_version_type",
                            "com.oplus.wallpapers.online_wallpaper",
                            "com.oplus.wallpapers.online_theme",
                            "com.oplus.wallpapers.weather_mountain_wallpaper",
                            "com.oplus.wallpapers.home_page_reflection_effect"
                    },
                    new String[]{
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "int:2",
                            "String:FULL_WEIGHT",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true",
                            "boolean:true"
                    },
                    new String[]{
                            "Live photo",
                            "Video wallpaper",
                            "Intuition wallpaper",
                            "Photo frame clock",
                            "AI smart layout",
                            "AI camera depth",
                            "Wallpaper blur (lvl 2)",
                            "FULL_WEIGHT tier",
                            "Online wallpapers",
                            "Online themes",
                            "Weather mountain",
                            "Home reflection effect"
                    },
                    new String[]{
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels",
                            "All levels",
                            "Needs assets",
                            "All levels"
                    },
                    new String[]{
                            "Unlocks live photo wallpaper support in the picker.",
                            "Unlocks video wallpaper support in the picker.",
                            "Unlocks intuition interactive wallpaper style.",
                            "Unlocks photo frame lockscreen clock theme option.",
                            "Unlocks AI smart layout option for lockscreen wallpapers.",
                            "Unlocks AI camera depth movement effect on supported wallpapers.",
                            "Raises wallpaper blur tier flag to int:2 (adds wallpaper blur slider options).",
                            "Sets wallpaper app OS tier flag to String:FULL_WEIGHT for flagship UI paths.",
                            "Enables online wallpaper catalog entry in the wallpaper app.",
                            "Enables online theme store entry in the wallpaper app.",
                            "Enables Weather live wallpaper entry (requires coe2_coz_weather assets mounted via Flagship mode).",
                            "Enables Flux home page reflection effect flag."
                    },
                    new String[]{
                            "root_wp_all", "root_wp_all", "root_wp_all",
                            "root_wp_all", "root_wp_all", "root_wp_all", "root_wp_all",
                            "root_wp_all", "root_wp_all", "root_wp_all",
                            "root_wp_all", "root_wp_all"
                    },
                    new boolean[]{
                            false, false, false, false, false,
                            false, false, false, false, false,
                            false, false
                    },
                    null, null, true, true, false)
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
