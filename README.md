# ReColor

ColorOS blur, animation, `AppFeatureProvider`, and hidden-app tweaks for Android 16–17 — works without root via Wireless ADB, with optional KernelSU / Magisk root controls.

Download from [Releases](https://github.com/amitxd75/ReColor/releases). Tested on **ColorOS 17 / Android 17** (`RMX5070`, arm64).

## What survives a reboot

| Tweak | Storage | Survives reboot? | Needs root? |
| --- | --- | --- | --- |
| `debug.systemui.gaussblur_level` / `debug.systemui.anim_level` | `debug.*` props | No *(auto-reapplied on lvl 3; auto-cleared on lvl 1–2 / flagship tier)* | No (ADB) |
| `system_material_blur_enable` / `stroke` | `settings system` | Yes | No (ADB) |
| `disable_window_blurs` | `settings global` | Yes | No (ADB) |
| `animationBlurrySwitch` | `settings system` | Yes | No (ADB) |
| `key_recent_style` | `settings secure` | Yes | Root group |
| `persist.sys.oplus.anim_level` | `persist.*` prop | Yes | Yes |
| `AppFeatureProvider` flags *(incl. Settings header blur, launcher flags, weather & reflection)* | `config_feature.db` | Optional *(via **Persist across reboots**)* | Yes (once) |
| **Flagship unlock tier** *(`ro.oplus.*`, `ro.surface_flinger.*`, `disable.volume_blur=0`, XML & weather asset bind-mounts)* | RAM (`resetprop -n`) + init bind-mounts | No *(soft reboot keeps; full reboot resets)* | Yes |
| **Hidden apps** *(e.g., AI Mind Space + GleanerService)* | Installed user APKs | Yes *(3-finger gesture XML mount is session-only)* | Yes |

## Features
- **No-root ADB mode:** toggles Wireless debugging, applies selected blur tweaks locally, restarts SystemUI, and turns Wireless debugging back off.
- **Auto root bypass:** when root is granted, ADB pairing is skipped and tweaks run directly via `su`.
- **Animation level slider (`1 · Flagship`, `2 · Balanced`, `3 · Stock`):** restarts Launcher, SystemUI, and running Wallpapers, Settings, or ODialer processes so cached values stay in sync.
- **Flagship unlock tier *(optional, temp root)*:** applies non-persistent `ro.oplus.*` (`lightos=false`, `animationlevel=3`, `gaussianlevel=3`), `ro.surface_flinger.*`, and `ro.oplus.display.disable.volume_blur=0` props via `resetprop -n`, bind-mounts patched `product` & `stock` `com.oplus.app-features.xml` plus optional Weather/Orbuculum assets into the `init` mount namespace, clears redundant `debug.systemui.*` blur props, and soft-reboots zygote.
- **8 expandable Root groups (33 flags):** Launcher (tier/motion, blur, stacked Recents, All-in-One flags), SystemUI (Live Alerts & rim, volume & bouncer blur, Settings header blur), and Wallpapers (12 flags incl. `weather_mountain_wallpaper` and `home_page_reflection_effect`). Tap `(i)` for exact flag details and `anim_level` compatibility.
- **Hidden apps *(optional, root)*:** installs ROM-bundled hidden apps (e.g., AI Mind Space) and fetches verified helper APKs on demand (SHA-256 checked) to keep `ReColor` lean (~3.1 MB).
- **Fast parallel Apply:** queries live state once, skips unchanged flags, and runs updates in parallel batches of 6.
- **Scrollable Logs + Share `.txt`:** live colored console with auto-scroll, **Copy**, **Clear**, and a full raw diagnostic report exported as a `.txt` file.

## Good to know
- Lower `anim_level` (`1` or `2`) increases real-time GPU blur cost at 120 Hz, which can mean minor frame drops and slightly higher battery use on mid-range GPUs.
- On `anim_level = 1–2` or **Flagship unlock tier**, `debug.systemui.gaussblur_level` and `debug.systemui.anim_level` are auto-cleared so they don't stack.
- Weather & Orbuculum `.coz2` assets are mounted if staged in `/data/adb/recolor_weather_assets/` (not bundled inside the APK).
- Does **not** modify `/system` or `/vendor` or install LSPosed.

## Usage
1. Install `ReColor-v*.apk` (uninstall first if switching signing keys).
2. **No-root:** pair once via Wireless debugging using the pairing notification, then tap **Apply blur**.
3. **Root:** allow ReColor in KernelSU / Magisk Manager, open **Root tweaks**, pick your options, and tap **Apply** or **Check**.

## Revert
- Tap **Reset** in **ADB tweaks** and **Root tweaks** (drops SQLite persistence triggers before deleting flags, restores `anim_level = 3`, restores stock `ro.oplus.*` and blur props, unmounts flagship XML/wallpaper overlays, and restarts Launcher + SystemUI).
- Manual DB restore (root ADB):
  ```sh
  su -c '
  cp -p /data/system/config_feature.db.recolor_bak /data/system/config_feature.db
  chown system:system /data/system/config_feature.db
  chmod 660 /data/system/config_feature.db
  restorecon /data/system/config_feature.db
  sync && reboot
  '
  ```

## Build from source
Requires Android SDK `platforms;android-36`, `build-tools;36.0.0`, and JDK 11+.
```bash
chmod +x build.sh
./build.sh
```
Outputs `ReColor-v<versionName>.apk`.
