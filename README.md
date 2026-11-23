# CS536 Smart Glass Project

Solo project using INMO AIR 2, OnePlus 12R, and a Windows laptop.

## Current scope: Part A + Part B assistant

Build a custom glasses-camera streaming application with playback in a custom
Android phone application and a laptop display of the received content.
Part A is preserved at BONUS-PartA. The new Part B paper-airplane assistant is
implemented for testing; see [Part B setup](docs/part-b.md) and its validation notes.

Status: the starter app runs on the phone and glasses (user verified).
Camera preview works on AIR 2 (user verified). A local JPEG sender and Android
receiver are implemented; Java compilation and localhost protocol tests pass.
Wireless streaming and the laptop display are user verified, including Stop/Connect
and reopening the glasses sender. See docs/validation-part-a.md for evidence and limits.

## Layout

- `android/`: active Android Studio project with sender, receiver and task assistant.
- `backend/`: loopback AI proxy; cloud key stays on the laptop.
- `docs/part-b.md`: assistant setup, automatic checks, glasses output and evaluation.
- `docs/part-b-validation.md`: executed tests and outstanding hardware checks.
- `docs/part-a.md`: implementation gates and acceptance checklist.
- `scripts/check-devices.ps1`: read-only device/API/ABI inventory using ADB.
- `data/`: local measurements; raw recordings and device inventories stay out of Git.

## Run the streaming demo

Open the `android` directory in Android Studio and let Gradle sync. Install the
same app on both devices. Connect AIR 2 to the OnePlus hotspot. On AIR 2 choose
**Glasses: start camera sender**. On OnePlus choose **Phone: receive video**, enter
the glasses' displayed IPv4 address, and tap Connect. Allow requested permissions.
Mirror OnePlus using Android Studio's Running Devices panel over USB.
See docs/streaming-test.md for detailed steps and limitations.

## Device diagnostics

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
Repository: https://github.com/SeohyunJay/cs536-smartglass
The `BONUS-PartA` tag identifies the user-tested streaming baseline.
