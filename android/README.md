# Android project

Importable snapshot of the active project at
C:\Users\seohy\AndroidStudioProjects\SmartGlassStream.
Keep this snapshot in sync; avoid independent edits to both copies.

The same APK offers Glasses sender and Phone receiver roles. The sender uses
INMO's documented legacy Camera API, camera 0, NV21 frames, and a local JPEG
endpoint. The phone requests and displays frames. UI is created in Java;
activity_main.xml is unused.

See ../docs/streaming-test.md for setup, implementation limits, and validation.
Camera preview, wireless streaming, recovery, and laptop display are user verified.
Java compilation and localhost protocol tests passed; user successfully built and ran the app.

Camera API reference: https://gitee.com/inmolens/docs/blob/master/README.en.md

