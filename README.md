# ReColor

ColorOS blur, animation, `AppFeatureProvider`, maintenance, and hidden-app tweaks for Android 16–17. Works without root via Wireless ADB, with optional KernelSU / Magisk root controls.

Tested on **ColorOS 17 / Android 17** (`RMX5070`, arm64). Download from [Releases](https://github.com/amitxd75/ReColor/releases).

## Features
- **No-root ADB mode:** toggles Wireless debugging, applies blur tweaks, restarts SystemUI, and turns Wireless debugging off.
- **Optimize *(no-root or root, foreground service)*:** prop conflict cleanup, ART artifact cleanup, `sm fstrim`, optional SystemUI/Launcher `speed-profile`, full `bg-dexopt-job`, and cache trim with live step progress and completion notification.
- **Root tweaks (24 flags):** Launcher, SystemUI, and Wallpapers — parallel apply, live `Check`, optional boot persistence via `config_feature.db`, plus standalone **Panoramic / Full-screen AOD**.
- **Animation level (`1–3`):** sets `persist.sys.oplus.anim_level` and restarts dependent apps.
- **Flagship unlock tier *(5 toggles, session-only)*:** tier/blur props, app-features XML, weather assets, OnePlus red `1` clock, and all-day AOD XML override via soft reboot.
- **Hidden apps *(root setup)*:** **AI Mind Space** (ROM APK + verified helper download) and **ColorOS Stock Dialer** (`Contacts` + `InCallUI` from ROM, persisted to `/data/app/` with no Core Patch needed).
- **In-app updater:** checks GitHub Releases, downloads the latest APK with progress, and installs via root or Wireless ADB.

## Reboot persistence
| Tweak | Survives reboot? | Root? |
| --- | --- | --- |
| `debug.systemui.*` blur props | No *(auto-cleared on lvl 1–2 / flagship)* | No |
| Material/window/wallpaper blur, Panoramic AOD | Yes | No *(AOD: root)* |
| `persist.sys.oplus.anim_level` | Yes | Yes |
| `AppFeatureProvider` flags | Optional *(**Persist across reboots**)* | Yes |
| **Flagship unlock tier** *(5 toggles)* | No *(soft reboot keeps)* | Yes |
| **ColorOS Stock Dialer** | Yes *(after Persist & default)* | Root setup only |
| **Optimize** *(ART, TRIM, dexopt)* | Yes | No |

## Usage
1. Install `ReColor-v*.apk`.
2. **No-root:** pair once via Wireless debugging, then use **Apply blur** or **Optimize**.
3. **Root:** grant root in KernelSU / Magisk Manager, open **Root tweaks**, pick options, and tap **Apply**.

## Revert
Tap **Reset** in **ADB tweaks** and **Root tweaks**. Manual DB restore:
```sh
su -c 'cp -p /data/system/config_feature.db.recolor_bak /data/system/config_feature.db && chown system:system /data/system/config_feature.db && chmod 660 /data/system/config_feature.db && restorecon /data/system/config_feature.db && sync && reboot'
```

## Build
Requires Android SDK `platforms;android-36`, `build-tools;36.0.0`, and JDK 11+.
```bash
./build.sh
```
