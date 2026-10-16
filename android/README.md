# Android applications

This is an importable snapshot of the working Android Studio project at
`C:\Users\seohy\AndroidStudioProjects\SmartGlassStream`.
The original project is currently the active editing location; this snapshot is
versioned for GitHub preparation. Avoid editing both independently.

The current app is a local camera-preview probe, not a streaming application.
It requests runtime permission, opens camera 0 (INMO's documented AIR 2 RGB
camera), selects a supported preview size near 640x480, preserves display aspect
ratio, and reports delivered callback frames and average FPS. It releases the
camera when paused and reopens it when resumed. It does not record or transmit.

Uses the deprecated Android Camera API deliberately for the initial AIR 2 probe,
following https://gitee.com/inmolens/docs/blob/master/README.en.md .
The camera preview UI is created in Java; the template activity_main.xml is unused.
Supported sizes and FPS ranges appear in Logcat under SmartGlassCamera.

Validation: MainActivity.java compiled against installed Android API 37 with
Java source/target 11. Full Gradle build and hardware preview are pending.

Device checklist:
1. Run on AIR 2 and allow camera permission.
2. Verify moving imagery and increasing frame counts for 60 seconds.
3. Leave and reopen the app; verify camera capture resumes.
4. If capture fails, collect the displayed error and SmartGlassCamera Logcat.
