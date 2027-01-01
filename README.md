# ReColor

ColorOS blur, animation, and `AppFeatureProvider` tweaks for Android 16–17 — works without root via Wireless ADB, with optional KernelSU / Magisk root controls.

Download from [Releases](https://github.com/amitxd75/ReColor/releases). Tested on **ColorOS 17 / Android 17** (`RMX5070`, arm64).

## What survives a reboot

| Tweak | Storage | Survives reboot? | Needs root? |
| --- | --- | --- | --- |
| `debug.systemui.gaussblur_level` / `debug.systemui.anim_level` | `debug.*` props | No *(auto-reapplied if enabled)* | No (ADB) |
| `system_material_blur_enable` / `stroke` | `settings system` | Yes | No (ADB) |
| `disable_window_blurs` | `settings global` | Yes | No (ADB) |
| `animationBlurrySwitch` | `settings system` | Yes | No (ADB) |
| `key_recent_style` | `settings secure` | Yes | Root group |
| `persist.sys.oplus.anim_level` | `persist.*` prop | Yes | Yes |
| `AppFeatureProvider` flags | `config_feature.db` | Optional *(via **Persist across reboots**)* | Yes (once) |
| `ro.oplus.*` tier overrides | RAM via `resetprop -n` | No *(soft reboot resets on full boot)* | Yes |

## Features
- **No-root ADB mode:** toggles Wireless debugging, applies selected blur tweaks locally, restarts SystemUI, and turns Wireless debugging back off.
- **Auto root bypass:** when root is granted, ADB pairing is skipped and tweaks run directly via `su`.
- **Animation level slider (`1 · Flagship`, `2 · Balanced`, `3 · Stock`):** restarts Launcher, SystemUI, and running Wallpapers, Settings, or ODialer processes so cached values stay in sync.
- **Flagship unlock tier *(optional, temp root)*:** overrides `ro.oplus.lightos=false`, `ro.oplus.animationlevel=3`, and `ro.oplus.gaussianlevel=3` via `resetprop -n` + soft reboot to restore Launcher's unlock animation at `anim_level = 1–2`.
- **6 expandable Root groups (26 flags):** toggle whole categories or pick individual flags, tap `(i)` for exact flag details and `anim_level` compatibility.
- **Fast parallel Apply:** queries live state once, skips unchanged flags, and runs updates in parallel batches of 6.
- **Scrollable Logs + Share `.txt`:** live colored console with auto-scroll, **Copy**, **Clear**, and a full raw diagnostic report exported as a `.txt` file.

## Good to know
- Lower `anim_level` (`1` or `2`) increases real-time GPU blur cost at 120 Hz, which can mean minor frame drops and slightly higher battery use on mid-range GPUs.
- On `anim_level = 1` or `2`, `debug.systemui.gaussblur_level` and `debug.systemui.anim_level` are auto-skipped so they don't stack unnecessarily.
- Some app elements (e.g., Settings top search bar blur) are gated by compiled layout XML and cannot be forced by flags or props.
- Does **not** modify `/system` or `/vendor` or install LSPosed.

## Usage
1. Install `ReColor-v*.apk` (uninstall first if switching signing keys).
2. **No-root:** pair once via Wireless debugging using the pairing notification, then tap **Apply blur**.
3. **Root:** allow ReColor in KernelSU / Magisk Manager, open **Root tweaks**, pick your options, and tap **Apply** or **Check**.

## Revert
- Tap **Reset** in **ADB tweaks** and **Root tweaks** (drops SQLite persistence triggers before deleting flags, restores `anim_level = 3` and stock `ro.oplus.*` tier props, and restarts Launcher + SystemUI).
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
