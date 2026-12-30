# ReColor

Enable ColorOS frosted glass blur without root, plus optional root flags for Stacked Recents, Live Alerts, and SystemUI effects (Android 16-17).

Download the latest APK from [Releases](https://github.com/amitxd75/glass-toggle/releases).

## What it does
ColorOS resets `debug.*` blur properties every time you reboot. On the **no-root** side, ReColor briefly turns on Wireless debugging, applies blur tweaks over local ADB, restarts SystemUI, turns Wireless debugging back off, and closes itself.

If your phone is rooted (KernelSU / Magisk), tap **View root tweaks** to toggle hidden `AppFeatureProvider` flags stored in `/data/system/config_feature.db` and `persist.sys.oplus.anim_level` directly via `su` — no LSPosed required.

<details>
<summary>No-root tweaks (ADB)</summary>

- Gaussian blur (`debug.systemui.gaussblur_level = 1`)
- Live Alerts blur (`debug.systemui.anim_level = 1`)
- Material blur (`system_material_blur_enable = 1`)
- Window blurs (`disable_window_blurs = 0`)
- Wallpaper app-open blur (`animationBlurrySwitch = 1`, off by default)
- SystemUI reload (`am crash com.android.systemui`)

</details>

<details>
<summary>Root tweaks (AppFeatureProvider & persist)</summary>

- **Launcher & animations:**
  - Animation level (`persist.sys.oplus.anim_level` = `1` / `2` / `3`, default `3`)
  - Stacked Recents (`com.android.launcher.support_stack_recents`, default on)
  - Recent UX optimization (`com.android.launcher.recent_ux_optimization`)
  - Treat tier A as A+ (`com.android.launcher.animation_level_a_as_a_plus`)
  - Operator Gaussian blur (`com.android.launcher.OPERATOR_SHOW_GAUSSIAN`)
  - Support in lightweight OS (`com.android.launcher.SUPPORT_IN_LIGHT_WEIGHT_OS`)
  - Upgrade material blur (`com.oplus.blur.support_upgrade_anim_material_blur`)
  - Icon blur (`com.android.launcher.is_support_icon_blur`)
  - Dynamic launcher blur (`com.android.launcher.support_dynamic_blur`)
  - Spring app-open animation (`com.android.launcher.support_spring_animation_app_start`)
  - Dedicated spring thread (`com.android.launcher.spring_animation_in_anim_thread`)
  - Enhanced launch speed (`com.android.launcher.startup_animation_speed_default_enhanced`)
  - S-tier app launch anim (`com.android.launcher.APP_LAUNCH_S_ANIMATION`)
  - Inspiration clock extras (`com.android.launcher.FEATURE_INSPIRATION_CLOCK_ATTR_ENABLE`)
  - Floating taskbar (`com.android.launcher.TASKBAR_ENABLE`)
- **SystemUI effects:**
  - Live Alerts edge light (`com.oplus.systemui.livealert_effect_light.enable`, default on)
  - Live Alerts metaball (`com.android.systemui.notification_capsule_meta_ball`)
  - Volume dynamic blur (`com.android.systemui.volume_dynamic_blur.enable`)
  - Bouncer wallpaper blur (`com.android.systemui.enable_bouncer_wallpaper_blur`)
  - LightOS VFX (`com.android.systemui.enable_soa_vfx_in_light_os`)
  - Panoramic AOD (`com.oplus.systemui.panoramic_aod.enable`)
  - Keyguard edge light (`com.oplus.systemui.keyguard_effect_light_enable`)
  - Water ripple animation (`com.android.systemui.support_upgrade_anim_waterripple`)
  - Adjustable flashlight (`com.oplus.systemui.enable_multimode_adjustable_flashlight`)
  - Texture glass effect (`com.oplus.appcompat.texture_effect.Enable`)
  - Extra swipe-up gestures (`com.android.systemui.support_more_swipup_gestures`)
  - Lockscreen widgets (`com.android.systemui.support_keyguard_widget`)
  - Adaptive status bar tint (`com.android.systemui.status_bar_always_use_region_sampling`)

</details>

It also has:
- A **Glass UI** Quick Settings tile for one-tap toggle
- **Auto-apply on reboot** (on by default, optional)
- **Auto-hide Developer options** (off by default, optional)

## How to use
1. Install `ReColor-v*.apk` on an arm64 ColorOS phone running Android 16-17.
2. **No-root:** open the app, tap **Open settings**, turn on **Wireless debugging**, tap **Pair device with pairing code**, then tap **Start pairing notification** in ReColor and enter the 6-digit code.
3. Tap **Apply blur** (or add the **Glass UI** tile to Control Center).
4. **Root:** allow **ReColor** in KernelSU Manager (or Magisk), tap **View root tweaks**, pick what you want, and hit **Apply**. Turning a toggle off and hitting **Apply** removes its row cleanly.
