# Part B validation

## User-reported hardware results - November 23, 2026

On INMO AIR 2 glasses and OnePlus 12R, using the laptop Gemini proxy:

- A previous manual real-AI run completed all five paper-airplane steps.
- Automatic monitoring completed all five steps without manual step checks.
- The current instruction was visible on the glasses and updated automatically
  when the task advanced from step 1 to step 2.
- The user reported that the unfinished-step and covered-camera checks worked
  after being instructed to verify that neither caused advancement.

These are user-reported functional checks, not a measured accuracy study.
Recordings and exported logs still need to be collected. No success rate,
latency distribution, or exhaustive completion of the checklist below is claimed.
Voice selection, additional tasks, and Parts C/D are not completed by these checks.
The working Gemini model is gemini-3.5-flash-lite. The earlier 2.5 Flash-Lite
endpoint rejected this new account; OpenAI testing was blocked by zero credits.

## Historical implementation checks - November 3, 2026

## Executed checks

- Android assembleDebug and testDebugUnitTest: PASS in a temporary build copy.
- Gradle JUnit: 19 tests, zero failures/errors (18 assistant tests + template test).
- Standalone assistant JVM suite: 18 tests PASS.
- Python proxy/metrics suite: 14 tests PASS, including localhost HTTP with a fake
  provider, schema contradictions/refusals, request validation, tutor context,
  authentication, concurrency rejection, failures, and label-aware metrics.
- Existing FrameServerCheck: PASS (binary data, metadata, stale frames, reconnect,
  server restart). The JPEG server source is unchanged from BONUS-PartA.
- HudServerCheck: PASS (wrong pairing code, text delivery, oversized message,
  subsequent updates). This tests transport, not physical display.

The normal workspace Gradle invocation fails directory-writability validation.
Java canWrite reports false for workspace folders even though writes succeed.
An unchanged source copy in the session temporary directory passed this check.
ANDROID_USER_HOME was pointed at a temporary directory to permit debug signing.
The resulting debug APK and Gradle XML reports are supplied in outputs/part-b-build.
These environment workarounds do not alter application source or build dependencies.

No devices were attached (`adb devices -l` empty) and OPENAI_API_KEY was not set.
No real provider call or hardware Part B test was run. The previous user-tested
Part A demo does not prove the new assistant works on hardware. No Part B tag,
commit, or push was performed in this implementation turn. Pre-existing uncommitted
Part B work was extended and preserved.

## Device and real-AI acceptance checklist

1. Run the updated app on both devices. Verify original Phone receiver and Glasses
   sender still stream to the mirrored laptop for at least 90 seconds.
2. On phone open Paper Airplane Assistant; connect video. In mock mode exercise
   start/reset, every outcome, Retry, pause/resume, previous, manual confirmation,
   and final completion. Confirm streaming remains responsive during inference.
3. Rapidly press Check. During a running check Pause/Reset/Previous/Manual Confirm;
   verify late results cannot affect the new task state.
4. Rotate/leave/reopen the phone activity: restore confirmed progress paused;
   reconnect video, Resume, re-enter proxy token/consent. No unattended auto restart.
5. Start proxy with your API key, configure PHONE adb reverse, select real mode,
   enable consent, reset mock progress. Check an actual fold. Verify provider
   output and advancement are based on that selected image.
6. Test blank paper, invisible crease, one corner folded, one wing hidden, wrong
   folds and motion blur. Label completed/not-completed states independently.
   Document false positives; never assume every model decision is correct.
7. Enable automatic monitoring only after manual mode works. Verify two distinct
   positive observations, no overlapping requests, cooldown, and no advancement
   on uncertain or stale results. Check unchanged frames cannot repeatedly advance.
8. Stop proxy, disconnect Internet and disconnect glasses separately. Verify no
   advancement on failure, no stale video use, and explicit Retry after recovery.
9. Enter glasses display code. Verify actual overlay placement, legibility,
   instruction updates and pairing-code renewal when sender restarts.
10. Ask a text question. Verify it cannot change task progress or claim a fresh
    visual observation. Check the current step stays unchanged after the answer.
11. Export log, reconnect/resume, and run analyze-assistant-log.py. Verify timestamps,
    completion sources, request counts and human-label associations. Confirm images
    and credentials are absent from the exported file.

Remaining optional work: voice input, annotated reference pictures, additional
tasks, semantic event-triggered sampling (Part D), and a hosted/mobile backend for
untethered use. None is required for this defined USB-proxy baseline.
