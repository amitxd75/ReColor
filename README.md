# ReColor

ColorOS blur, animation, `AppFeatureProvider`, and hidden-app tweaks for Android 16–17. Works without root via Wireless ADB, with optional KernelSU / Magisk root controls.

Tested on **ColorOS 17 / Android 17** (`RMX5070`, arm64). Download from [Releases](https://github.com/amitxd75/ReColor/releases).

## Features
- **No-root ADB mode:** toggles Wireless debugging, applies blur tweaks, restarts SystemUI, and turns Wireless debugging off.
- **Root tweaks (8 groups, 33 flags):** Launcher, SystemUI (incl. Settings header blur), and Wallpapers — parallel apply, live `Check`, and optional boot persistence via `config_feature.db`.
- **Animation level (`1–3`):** sets `persist.sys.oplus.anim_level` and restarts dependent apps.
- **Flagship unlock tier *(session, temp root)*:** applies `ro.oplus.*`, `ro.surface_flinger.*`, and `disable.volume_blur=0` via `resetprop -n`, bind-mounts patched `product`/`stock` XML and optional Weather/Orbuculum assets into `init`, and soft-reboots zygote. Saves the full log to `/data/adb/recolor_soft_reboot.log`.
- **Hidden apps *(root)*:** installs ROM-bundled apps (e.g., AI Mind Space) and fetches verified helper APKs on demand (SHA-256 checked).

## Reboot persistence
| Tweak | Survives reboot? | Root? |
| --- | --- | --- |
| `debug.systemui.*` blur props | No *(auto-cleared on lvl 1–2 / flagship tier)* | No |
| `system_material_blur_enable`, `disable_window_blurs`, `animationBlurrySwitch`, `key_recent_style` | Yes | No *(except recents)* |
| `persist.sys.oplus.anim_level` | Yes | Yes |
| `AppFeatureProvider` flags | Optional *(**Persist across reboots**)* | Yes |
| **Flagship unlock tier** *(props + XML/weather bind-mounts)* | No *(soft reboot keeps)* | Yes |
| **Hidden apps** | Yes *(gesture XML mount is session-only)* | Yes |

## Usage
1. Install `ReColor-v*.apk`.
2. **No-root:** pair once via Wireless debugging, then tap **Apply blur**.
3. **Root:** allow ReColor in KernelSU / Magisk Manager, open **Root tweaks**, pick options, and tap **Apply**.

## Revert
Tap **Reset** in **ADB tweaks** and **Root tweaks** (drops DB triggers, restores `anim_level = 3`, resets blur/`ro.oplus.*` props, and unmounts overlays).

Manual DB restore:
```sh
su -c '
cp -p /data/system/config_feature.db.recolor_bak /data/system/config_feature.db
chown system:system /data/system/config_feature.db
chmod 660 /data/system/config_feature.db
restorecon /data/system/config_feature.db
sync && reboot
'
```

## Build
Requires Android SDK `platforms;android-36`, `build-tools;36.0.0`, and JDK 11+.
```bash
./build.sh
```
