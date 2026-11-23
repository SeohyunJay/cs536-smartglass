# Android project

This repository's android directory is the active Android Studio project.
Do not edit the old standalone AndroidStudioProjects copy independently.

The same APK offers Glasses sender and Phone receiver roles. The sender uses
INMO's documented legacy Camera API, camera 0, NV21 frames, and a local JPEG
endpoint. The phone requests and displays frames. UI is created in Java;
activity_main.xml is unused.

The Paper Airplane Assistant role extends the same receiver with manual/automatic AI checks,
text questions, exportable logs, and optional text returned to glasses.
See ../docs/part-b.md for mock mode, local proxy setup and limitations.

See ../docs/streaming-test.md for setup, implementation limits, and validation.
Camera preview, wireless streaming, recovery, and laptop display are user verified.
Java compilation and localhost protocol tests passed; user successfully built and ran the app.

Camera API reference: https://gitee.com/inmolens/docs/blob/master/README.en.md
