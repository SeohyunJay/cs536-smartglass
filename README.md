# CS536 Smart Glass Project

Solo project using INMO AIR 2, OnePlus 12R, and a Windows laptop.

## Current scope: Part A

Build a custom glasses-camera streaming application with playback in a custom
Android phone application and a laptop display of the received content.
Part B is deferred until Part A works reliably.

Status: repository preparation only. No camera or streaming application has
been implemented or validated yet.

## Layout

- `android/`: future Android Studio project for glasses and phone applications.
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

Next, implement a minimal glasses camera preview and query supported capture
sizes/frame rates before choosing the streaming encoder or transport.

## Version control

Use a private GitHub repository named `cs536-smartglass`. Keep source, build
configuration, documentation, and analysis scripts in Git. Exclude credentials,
machine-specific SDK paths, build products, and raw camera recordings.
Do not create the `BONUS-PartA` tag until the complete pipeline passes the
acceptance checklist. No remote repository has been created by this scaffold.
