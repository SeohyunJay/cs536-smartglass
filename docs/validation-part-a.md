# Part A baseline validation - October 16, 2026

Hardware: INMO AIR 2, OnePlus 12R (CPH2611, Android API 34 as shown by Android
Studio), Windows laptop. Glasses firmware/API/ABI were not recorded.

Path: AIR 2 camera -> JPEG over local HTTP on OnePlus hotspot -> custom Android
receiver -> USB device mirroring in Android Studio on laptop.

The user confirmed camera preview, wireless streaming, the laptop display,
Stop/Connect recovery, and recovery after leaving/reopening the glasses sender.
The user reported that all checks worked after being asked about freezes and
recovery. These are user-observed results, not automated hardware measurements.

The supplied screenshot shows 1,018 frames, 232 seconds, 4.4 FPS average,
0.66 Mbps average JPEG payload throughput, 88 ms latest request/decode duration,
and one recorded error. Earlier user-reported rates were 4.0-4.3 FPS.

The error's cause is not established. Do not claim a zero-error run. The 88 ms
value is not camera-to-display latency, and payload throughput excludes overhead.
No five-minute stability run or independently measured latency is documented.

Local validation: all Java sources compiled against installed API 37 with release
11. Localhost tests covered empty-frame response, exact binary body, frame ID and
rotation, invalid route, disconnected client recovery, stale-frame rejection,
and server restart. Successful user installation/run verifies a device build.

This baseline is tagged BONUS-PartA. In-class demo and submission remain future
course obligations. Instructor confirmation of laptop USB mirroring remains
outstanding. Part B is not included.
