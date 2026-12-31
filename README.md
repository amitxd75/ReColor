# ReColor

Enable ColorOS frosted glass blur without root, plus optional grouped root flags for Stacked Recents, Live Alerts, Launcher motion, SystemUI blur, and Wallpapers on Android 16–17.

Download the latest APK from [Releases](https://github.com/amitxd75/ReColor/releases).

> **Caution — read before using**
> - Tested on **ColorOS 17 / Android 17** (`RMX5070`, arm64). Other devices or OEM skins may ignore flags or behave differently.
> - Applying/resetting restarts **SystemUI** (and **Launcher** for launcher/wallpaper tweaks), so your screen will flicker briefly.
> - By default, `AppFeatureProvider` flags reset on reboot (ColorOS rebuilds `/data/system/config_feature.db` on every boot).
> - **Optional — Enable persist pinned (root once):** OFF by default. When enabled, ReColor stages `config_feature.db`, backs it up once to `/data/system/config_feature.db.recolor_bak`, and installs SQLite triggers (`recolor_pinned`) after `PRAGMA integrity_check` so enabled `AppFeatureProvider` flags survive reboots **without root**. For persistent SystemUI blur without Wireless ADB, use `persist.sys.oplus.anim_level = 1` or `2`.
> - Lower `anim_level` (`1` or `2`) runs heavier real-time GPU blur every frame at 120 Hz. On mid-range GPUs (like Adreno 810), expect slightly higher GPU/battery usage during active UI switching and occasional frame drops compared to stock `3`.
> - This app does **not** install LSPosed or modify `/system` / `/vendor`. Everything it writes is reversible via **Reset** or restoring the backup.

## Is it permanent? (What survives a reboot)

| Change | Storage | Survives reboot? | Needs root? |
| --- | --- | --- | --- |
| `debug.systemui.gaussblur_level` | `debug.*` prop | **No** (auto-reapplied by ReColor if enabled) | No (ADB) |
| `system_material_blur_enable` | `settings system` | **Yes** | No (ADB) |
| `system_material_stroke_enable` | `settings system` | **Yes** | No (ADB) |
| `disable_window_blurs` | `settings global` | **Yes** | No (ADB) |
| `animationBlurrySwitch` | `settings system` | **Yes** | No (ADB) |
| `key_recent_style` | `settings secure` | **Yes** | No (ADB) |
| `persist.sys.oplus.anim_level` | `persist.*` prop | **Yes** (even after losing temp root) | **Yes** |
| `AppFeatureProvider` flags | `/data/system/config_feature.db` | **No** by default · **Yes** with **Enable persist pinned** | **Yes** (once if pinned) |

## What it does
- **No-root (ADB mode):** Briefly turns on Wireless debugging, applies your selected blur tweaks over local ADB, restarts SystemUI, turns Wireless debugging back off, and closes itself.
- **Root mode (KernelSU / Magisk):** If root is granted to ReColor, **ADB pairing is bypassed automatically** — even the ADB blur tweaks run directly via `su`. Tap **View root tweaks** to toggle curated `AppFeatureProvider` groups and `persist.sys.oplus.anim_level` with live command output and a **Check** button to inspect active device values.

<details>
<summary>ADB tweaks (No root — bypassed via <code>su</code> if rooted)</summary>

- Gaussian blur (`debug.systemui.gaussblur_level = 1`)
- Material blur (`system_material_blur_enable = 1`)
- Window blurs (`disable_window_blurs = 0`)
- Wallpaper app-open blur (`animationBlurrySwitch = 1`, default on)
- SystemUI reload (`am crash com.android.systemui`)

</details>

<details>
<summary>Root tweaks (11 grouped toggles · 26 active flags + optional persistence)</summary>

- **System properties (persists on reboot):**
  - Animation level (`persist.sys.oplus.anim_level` = `1` flagship / `2` balanced + lockscreen album-art blur / `3` stock)
  - Enable persist pinned *(optional, off by default)* — pins enabled `AppFeatureProvider` flags (including typed params like `int:2` and `String:FULL_WEIGHT`) via SQLite triggers in `config_feature.db` so they survive reboots without root
- **AppFeatureProvider · Launcher (6 toggles · 9 flags):**
  - Stacked Recents (`com.android.launcher.support_stack_recents` + `key_recent_style = stacked`, default on)
  - Launcher blur (`com.oplus.blur.support_upgrade_anim_material_blur` + `com.android.launcher.support_dynamic_blur`)
  - Treat tier A as A+ (`com.android.launcher.animation_level_a_as_a_plus`)
  - Spring app-open (`com.android.launcher.support_spring_animation_app_start`)
  - High-tier device flag (`com.android.launcher.DEVICE_LEVEL_HIGH`)
  - Flagship launcher motion (`APP_LAUNCH_S_ANIMATION`, `spring_animation_in_anim_thread`, `recent_ux_optimization`)
- **AppFeatureProvider · SystemUI (4 toggles · 6 flags):**
  - Live Alerts effects (`com.oplus.systemui.livealert_effect_light.enable` + `com.android.systemui.notification_capsule_meta_ball`, default on)
  - Texture & light effect (`com.oplus.appcompat.texture_effect.Enable`, default on)
  - Volume & bouncer blur (`com.android.systemui.volume_dynamic_blur.enable` + `com.android.systemui.enable_bouncer_wallpaper_blur`)
  - Capsule & notification rim (`com.oplus.systemui.enable_lightfeature_notificationshade` + `system_material_stroke_enable = 1`, default on)
- **AppFeatureProvider · Wallpapers (1 toggle · 11 flags, off by default):**
  - Wallpaper & theme extras (`weather_mountain_wallpaper`, `livephoto_wallpaper`, `video_wallpaper`, `intuition_wallpaper`, `clock_photoframe_theme`, `ai_smart_layout`, `ai_camera_movement`, `wallpaper_blur = int:2`, `os_version_type = String:FULL_WEIGHT`, `online_wallpaper`, `online_theme`)

</details>

## Features
- Separate **View ADB tweaks** and **View root tweaks** screens
- **Automatic root bypass** — hides ADB setup when root is granted
- **Apply-only-changed** tracking (`Apply (N)`) for fast, surgical updates
- Typed `AppFeatureProvider` parameter support (`boolean:true`, `int:2`, `String:FULL_WEIGHT`, and valueless flags)
- Auto-enables base ADB blur props when turning on blur/Live Alerts root toggles
- Collapsible monospace **Output** card with **Hide / Show**, **Copy**, and **Clear**
- Live **Check** button in Root tweaks showing `[ON ]`, `[PRT]`, or `[OFF]` per group with exact name+param matching
- **Glass UI** Quick Settings tile & optional **Auto-apply on reboot**

## How to use
1. Install `ReColor-v*.apk` on an arm64 ColorOS phone running Android 16–17.
   - If upgrading from an APK signed with a different key, uninstall the old version first.
2. **No-root:** open ReColor, tap **Open settings**, turn on **Wireless debugging**, tap **Pair device with pairing code**, then tap **Start pairing notification** in ReColor and enter the 6-digit code.
3. Tap **Apply blur** (or open **View ADB tweaks** to choose flags and view output).
4. **Root:** allow **ReColor** in KernelSU Manager (or Magisk). ReColor will automatically hide ADB setup and run tweaks directly via `su`. Open **View root tweaks**, pick what you want, and tap **Apply** (or **Check** to inspect live values).

## How to revert everything
- **In-app (recommended):** Tap **Reset** in **ADB tweaks** and **Reset** in **Root tweaks**. Root Reset drops SQLite persistence triggers *before* deleting flags, clears legacy props (`persist.debug.new_unlock_anim`, `persist.sys.oplus.classic_anim_level`), resets `persist.sys.oplus.anim_level` to stock `3`, and restarts Launcher + SystemUI.
- **Manual DB restore (if needed via root ADB):**
  ```sh
  su -c '
  cp -p /data/system/config_feature.db.recolor_bak /data/system/config_feature.db
  chown system:system /data/system/config_feature.db
  chmod 660 /data/system/config_feature.db
  restorecon /data/system/config_feature.db
  sync && reboot
  '
  ```
- Since `config_feature.db` lives on `/data`, a factory reset also restores stock defaults automatically.

## Build from source
Requires Android SDK `platforms;android-36`, `build-tools;36.0.0`, and JDK 11+.
```bash
chmod +x build.sh
./build.sh
```
Outputs `ReColor-v<versionName>.apk`.
