# CS536 Smart Glass Project

Solo project using INMO AIR 2, OnePlus 12R, and a Windows laptop.

## Current scope: Parts A/B with preliminary C/D evaluation

Build a custom glasses-camera streaming application with playback in a custom
Android phone application and a laptop display of the received content.
Part A is preserved at BONUS-PartA. The new Part B paper-airplane assistant is
hardware-tested with manual and automatic checks and instruction updates on the glasses.
See [Gemini setup](docs/gemini-setup.md), [Part B setup](docs/part-b.md), and
[validation notes](docs/part-b-validation.md). Part C is a limited home-network
evaluation, not the full multi-network trial campaign. Part D adds conditional
JPEG transfers; its field test evaluated streaming, not AI task completion.

## Run the AI assistant (Windows)

1. Clone this repository and open `android/` in Android Studio. Install Android
   SDK Platform 37 when requested and use Android Studio's bundled JDK. Let Gradle
   sync, then run the app on both the AIR 2 and the Android phone. Python 3.10+
   is required on the laptop; the proxy needs no third-party Python packages.
2. Put the glasses on the phone hotspot. Start the glasses sender and note its
   IPv4 address and six-digit display pairing code. Keep the laptop online.
3. From the repository root, start the proxy:

   ```powershell
   $env:GEMINI_MODEL = "gemini-3.5-flash-lite"
   powershell -ExecutionPolicy Bypass -File .\scripts\start-assistant-proxy.ps1 -Provider gemini
   ```

   Enter your own Gemini API key at the hidden prompt. Leave this terminal open.
   Model access and quotas depend on the Google project; credentials are not bundled.
4. In another PowerShell window, find the phone serial and configure USB forwarding:

   ```powershell
   $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   & $adb devices -l
   & $adb -s PHONE_SERIAL reverse tcp:8765 tcp:8765
   ```

   Replace `PHONE_SERIAL` with the phone's serial, not the glasses' serial.
5. On the phone open Paper Airplane Assistant, enter the glasses IP, and Connect.
   Select Real AI via laptop proxy and enter the LOCAL PROXY token printed in
   step 3, not your API key. Enable cloud consent. Google may use Gemini free-tier
   content to improve products; use non-sensitive paper-only scenes.
6. Enable Show on glasses, enter the glasses display code, and Refresh glasses.
   Reset if necessary, enable automatic monitoring at 10 seconds, and Start Task.
   Follow each fold instruction with the paper clearly visible. Two consecutive
   positive checks are needed for automatic advancement. Pause stops monitoring.
7. Mirror the phone using Android Studio Running Devices. Export log saves a JSONL
   file through the phone document picker and pauses the stream. Reconnect afterward.

The Avoid repeat frame transfers checkbox controls Part D; reconnect after changing
it. See [Part D comparison instructions](Bonus-PartD/README.txt).
For Part C analysis, install matplotlib (`python -m pip install matplotlib`) and
follow [analysis instructions](Bonus-PartC/README.txt). Raw logs are preserved
separately and must be supplied to reproduce the measured figures.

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

The final November 20 announcement requires a PUBLIC repository for submission.
Keep source, build
configuration, documentation, and analysis scripts in Git. Exclude credentials,
machine-specific SDK paths, build products, and raw camera recordings.
Repository: https://github.com/SeohyunJay/cs536-smartglass
The `BONUS-PartA` tag identifies the user-tested streaming baseline.
