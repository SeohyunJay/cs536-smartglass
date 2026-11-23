# Paper Airplane Assistant - setup and operation

This implementation extends the Part A receiver. Open this repository's `android`
folder, not the old AndroidStudioProjects copy. Part A remains tagged BONUS-PartA.
Part B source and a debug APK are implemented and build-tested; real AI recognition
and hardware behavior are not yet validated. No BONUS-PartB tag has been created.

## Architecture and files

AIR 2 camera -> existing JPEG server :8080 -> existing phone ReceiverActivity ->
one recent FrameSnapshot -> AssistantPanel -> separate inference worker ->
USB localhost proxy -> OpenAI Responses API -> strict response validation ->
TaskStateManager -> phone UI + optional glasses text channel :8081.

- MainActivity/FrameServer preserve capture and the JPEG endpoint. MainActivity
  also starts HudServer, rendering returned text in an ordinary Android TextView.
- AssistantActivity subclasses ReceiverActivity. It uses the existing preview
  and JPEG byte array, never another camera or stream connection.
- assistant/ contains task data/state, frame snapshot, monitoring policy, mock and
  proxy inference clients, glasses feedback client, UI, and serial storage writer.
- assets/tasks/paper_airplane.json is shared with the backend. Five steps follow
  the Basic Dart method: https://www.foldnfly.com/1.html . The wording is adapted
  for visible-state checks. Reference images are optional and not bundled.
- backend/server.py is a Python standard-library proxy, with /analyze and /ask.
- scripts/ includes tests, proxy startup, sample-image checking, and log analysis.

Java 11 source, Android minSdk 26/compileSdk 37/targetSdk 37, Gradle 9.6.0 and AGP
9.4.1 remain as configured in Part A. No new Android or Python runtime dependency.
Cloud default is configurable `gpt-4.1-mini`, selected for image input and structured
output support, not on a claim of measured folding accuracy. Set OPENAI_MODEL to a
compatible accessible model before starting the proxy if needed.

Official API documentation checked:
- https://developers.openai.com/api/docs/guides/images-vision
- https://developers.openai.com/api/docs/guides/structured-outputs
- https://developers.openai.com/api/docs/models/gpt-4.1-mini

## Build and mock demo

1. Open `android` in Android Studio. Sync and Run on both AIR 2 and OnePlus.
2. Keep the OnePlus hotspot enabled; connect the glasses to it.
3. On glasses choose **Glasses: start camera sender**.
4. On phone choose **Paper Airplane Assistant (phone)** and connect to the glasses IP.
5. Press Start Task with **Mock (no AI / no upload)** selected.
6. Choose a mock outcome and press Check Step. Completed advances; incomplete,
   possible_error, and uncertain do not. Simulated network error allows Retry.
7. Exercise Previous, Pause/Resume, Manual Confirm, Reset, and final completion.
   Mock can run without devices or images; it never claims visual recognition.

Instructions, settings and controls are in a scrollable panel above live video.
Completed progress is restored PAUSED after activity recreation. Reconnect video,
Resume, and re-enter tokens/consent. Reset mock progress before a real trial.

To build/test from the Android Studio terminal in `android`:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

A separately built APK is supplied in the chat outputs. Prefer Run in Android
Studio for existing installs: if APK signatures differ, build locally rather than
uninstalling and losing saved progress.

## Real AI setup

Requires an API key with access/billing, laptop Internet, Python 3.10+, and phone
USB debugging. Do not enter the provider key in Android or commit it to Git.

From repository root in a PowerShell terminal:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-assistant-proxy.ps1
```

The script prompts for the API key with hidden input and prints an ephemeral
LOCAL PROXY token. Both are kept only in the process environment, not saved.
Use `-PythonExe C:\path\to\python.exe` if Python is not on PATH.

In a second terminal:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices -l
& $adb -s PHONE_SERIAL reverse tcp:8765 tcp:8765
```

Use the OnePlus serial. Repeat USB forwarding after reconnecting. The phone uses
http://127.0.0.1:8765 through this USB tunnel while the glasses Wi-Fi stream remains
unchanged. This laptop-dependent baseline is not a standalone untethered system.

On the phone select Real AI, enter the LOCAL PROXY token, and enable cloud consent.
Start/Resume the task, hold the current fold clearly in view and press Check Step.
One recent frame is rotated/resized if needed (maximum edge 960), then uploaded.
Results must contain completed/incomplete/possible_error/uncertain, observed_state,
feedback, suggested_action, step_completed, and all_criteria_visible. Contradictory
flags, malformed responses, refusals, errors and uncertainty never advance.
No numeric confidence is presented as a calibrated probability.

Tickets bind request ID, step and state revision; Pause, Reset, Previous and Manual
Confirm invalidate late results. Manual and mock completions have separate sources.
No cloud retries occur silently: use Retry after an error. Cancelling prevents
state changes but cannot guarantee cancellation of a request already at the provider.

## Optional automatic monitoring

After manual checks work, select a 10/20/30-second interval and enable Automatic
checks. It uses the same selected provider and consent. There is at most one AI/tutor
request in flight. Two consecutive completed observations are needed. An uncertain,
negative, failed or intervening manual result clears the positive streak.

Each automatic check needs a fresh received frame after the instruction was shown;
identical JPEG bytes cannot supply another observation. A five-second cooldown
follows step changes. This is not semantic motion detection: slightly changed JPEGs
can still depict the same scene. Repeated AI mistakes remain possible. It is not
the adaptive event-triggered Part D optimization.

Automatic checking stops on error, activity departure or task completion and is
suspended by Pause. Enable it explicitly after returning. Manual Check/Retry remain.

## Instructions on glasses

Update the APK on AIR 2 as well as the phone. A six-digit display code appears when
the sender starts. On phone enter it, enable Show instructions on glasses, and
press Refresh glasses if necessary. Step instructions and short feedback appear
in a bottom text overlay. This is a normal Android TextView, not spatial AR.

Leaving/reopening the sender generates a new code. Re-enter that code on the phone.
HTTP :8081 is separate from :8080, bounded and protected by the temporary pairing
code. It is intended only for the password-protected local hotspot; it is not
encrypted or Internet-facing. Delivery acknowledgement is logged, but does not
measure when photons appeared on the glasses display. Physical readability and
touch controls must be verified on AIR 2. The phone remains the control interface.

## Text questions and sample images

Ask tutor accepts short questions about the predefined task. Real mode sends text
with current instructions, prior step instructions, and at most three recent model
observations. It does not upload a new image or change progress. It must direct
visual correctness questions to Check Step. Mock tutor simply repeats task guidance.
Voice and arbitrary generated tasks are not implemented.

To test a chosen prerecorded JPEG with the real proxy, without glasses:

```powershell
$env:ASSISTANT_PROXY_TOKEN = 'LOCAL_PROXY_TOKEN_FROM_YOUR_RUNNING_PROXY'
python .\scripts\check-sample-image.py C:\path\to\fold.jpg --step 2
```

This explicitly uploads that selected image via the proxy. No sample photos are
bundled and none are saved automatically. Use mock mode for free control testing.

## Logging and evaluation

Export log uses Android's document picker to save the current session JSONL. The
picker pauses the task and stream; return, reconnect and Resume afterward. All
session files and progress are also in no_backup/assistant (Device Explorer or
`adb shell run-as com.seohyun.smartglassstream` for debuggable installs).

Logs include session/device/config, each frame's phone receive timestamp, JPEG
bytes, interarrival interval, request duration, receive failures, selected-frame
ID/time, AI start/response/validation times, request/response JSON bytes, model,
classification, accepted/stale result, advancement source, UI update time, and
glasses message acknowledgement. No images, API keys, local tokens or model prose
are stored in evaluation logs. Progress saves only confirmed step times and sources.

Use Last check: done / not done to label whether the LAST CHECKED IMAGE actually
showed that step completed. The label links to its request ID even after advancement.
This is human ground truth, not another AI output. Wrong labels invalidate accuracy.
For rigorous trials, record independent observer labels and deliberate incomplete,
wrong and occluded states; do not evaluate only successful folds.

```powershell
python .\scripts\analyze-assistant-log.py .\data\trial.jsonl
```

Accuracy, false advancement and missed recognition need labeled trials; without
labels the script reports null. Interarrival variability is not network-only jitter.
Request/decode time is not camera-to-display latency. Check-to-UI time includes
preprocessing, network/provider latency, validation and dispatch. No synchronized
capture timestamp exists, so true camera-to-glasses instruction latency is unknown.
Session task duration is logged only if Start occurred in that activity session.
For tasks spanning restarts, use persistent wall timestamps with appropriate caveats.

## Security, limitations and demo acceptance

Proxy binds only laptop loopback, uses a local bearer token, rejects browser-origin
requests, limits request/response size, and permits one active inference. OpenAI is
accessed by HTTPS with normal verification. `store:false` is requested but is not
a guarantee of zero provider retention. The app's broad cleartext setting was
inherited from Part A and is used only for this local prototype's HTTP transports.

A crease can be invisible, second folds may resemble first folds, and hidden wings
cannot be verified from one frame. Structured output is not proof of correct vision.
The task judges visible end states, never claims to have observed an unseen action.
No recognition accuracy, robustness, or real cloud latency has been established.

Classroom sequence: demonstrate Part A preview; show mock uncertain versus completed;
reset; start real mode; perform five folds using Check Step; show uncertainty by
occluding the paper; show Manual Confirm clearly labeled if needed; demonstrate
phone/laptop/glasses output; export a log. Use paper and no tools. Test network and
billing beforehand. A mock demo must be identified as simulation, not AI validation.

Run the hardware checklist in part-b-validation.md before creating BONUS-PartB.
