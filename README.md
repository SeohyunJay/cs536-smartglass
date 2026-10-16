# CS536 Smart Glass Project

Solo project using INMO AIR 2, OnePlus 12R, and a Windows laptop.

## Current scope: Part A

Build a custom glasses-camera streaming application with playback in a custom
Android phone application and a laptop display of the received content.
Part B is deferred until Part A works reliably.

Status: the starter app runs on the phone and glasses (user verified).
Camera preview works on AIR 2 (user verified). A local JPEG sender and Android
receiver are implemented; Java compilation and localhost protocol tests pass.
Device-to-device streaming and the laptop display still require validation.

## Layout

- `android/`: Android Studio project snapshot with sender and receiver modes.
- `docs/part-a.md`: implementation gates and acceptance checklist.
- `scripts/check-devices.ps1`: read-only device/API/ABI inventory using ADB.
- `data/`: local measurements; raw recordings and device inventories stay out of Git.

## First checkpoint

Connect both devices with data-capable USB cables, unlock the phone, and accept
any USB-debugging authorization prompts on the devices. In PowerShell run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\check-devices.ps1
```

The script uses the default per-user Android SDK path. Override with `-AdbPath`
if Android Studio uses another SDK location. When multiple devices are attached,
all subsequent device-specific commands must use `adb -s SERIAL ...`.

Run the app on AIR 2 and allow camera permission. Verify a live preview and an
increasing frame count for 60 seconds. In Logcat filter by `SmartGlassCamera`
to inspect supported preview sizes, FPS ranges, and camera errors.
This is a capture check, not the end-to-end Part A streaming test.

## Version control

Use a private GitHub repository named `cs536-smartglass`. Keep source, build
configuration, documentation, and analysis scripts in Git. Exclude credentials,
machine-specific SDK paths, build products, and raw camera recordings.
Do not create the `BONUS-PartA` tag until the complete pipeline passes the
acceptance checklist. No remote repository has been created by this scaffold.
