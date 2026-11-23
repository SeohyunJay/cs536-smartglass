# Gemini setup

The laptop proxy now supports Gemini for both image checks and text tutoring.
The default Gemini model is `gemini-3.5-flash-lite`; override with `GEMINI_MODEL`
if necessary. OpenAI remains the default without `-Provider gemini`.

1. Create a Gemini API key at https://aistudio.google.com/api-keys using a Free
   tier project. Check that project's available quotas. Do not enable paid billing
   merely to run this free-tier test. Free-tier availability is account-dependent.
2. Stop the old proxy with Ctrl+C.
3. From the repository root run:
   `powershell -ExecutionPolicy Bypass -File .\scripts\start-assistant-proxy.ps1 -Provider gemini`
4. Enter the Gemini key only at the hidden laptop prompt. Copy the newly printed
   LOCAL PROXY token into the phone; it is not the Google API key.
5. Run the updated Android app from Android Studio on the phone to update its
   consent wording. Select Real AI via laptop proxy and enable cloud consent.
6. Keep USB forwarding on the phone: `adb -s PHONE_SERIAL reverse tcp:8765 tcp:8765`.
   Keep automatic monitoring off for initial testing. Show the unfolded center
   crease and tap Retry once.

Google lists free image input and text output for this model, subject to quotas.
Google may use free-tier submissions to improve its products: use non-sensitive
paper-only images. See https://ai.google.dev/gemini-api/docs/pricing and your
Google AI Studio project limits. Free tier is not unlimited and may return 429.
The proxy does not activate billing or fall back to paid OpenAI requests.

Backend contract tests cover JPEG transport, structured output, text-only tutor,
truncation, inconsistent completion flags, and safe rate-limit errors. No live
Gemini request has been tested without the user's key. Physical fold recognition
accuracy must be evaluated on the actual glasses frames.
