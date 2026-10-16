# First wireless stream test

1. Keep the OnePlus hotspot enabled and AIR 2 connected to it.
2. In the existing Android Studio project, select AIR 2 and Run the app.
3. Choose **Glasses: start camera sender**. Allow camera/local-network access
   if requested. Note the **Sender IP** displayed above the camera preview.
4. Select OnePlus in Android Studio and Run the same app on the phone.
5. Choose **Phone: receive video**. Enter only the glasses' IPv4 address,
   without http:// or a port, and tap Connect.
6. Verify moving camera imagery on the phone for at least 90 seconds.
7. Tap Stop, then Connect. Leave/reopen the glasses sender and verify the phone
   retries and resumes. When leaving the phone app, reconnect manually on return.

If multiple IPs appear, use the Wi-Fi address shown in the phone's hotspot
connected-device details. Reopen the sender after changing Wi-Fi networks.
ADB must show an online authorized device before Android Studio can deploy.

## Design and metrics

The sender encodes at most 5 JPEGs per second at quality 60 and a supported
resolution nearest 640x480 by pixel count. The receiver polls at most 5 times per
second; actual FPS can be lower. Compression runs off the UI thread with one encode
at a time. Only the latest JPEG is retained; frames older than three seconds are
unavailable. The sender stops when its activity pauses.

Phone status shows unique received/decoded frames, duration, average frame rate,
JPEG payload throughput, HTTP request/decode duration, and error count. Payload
throughput excludes protocol overhead. Request duration is NOT camera-to-display
latency. Logs use SmartGlassCamera and SmartGlassReceiver. No recording is saved.

This local prototype uses unencrypted, unauthenticated HTTP on a trusted
password-protected hotspot. Anyone able to reach port 8080 can request frames.
Do not expose it to the Internet. One receiver is intended. /frame.jpg serves
repeated JPEG images, not H.264 or multipart MJPEG.

Part A remains incomplete until the laptop displays the phone's received stream
and the entire path works for more than one minute. USB phone screen mirroring is
planned, subject to instructor acceptance. No BONUS-PartA tag is created yet.

## Validation

- All Java sources compile against Android API 37 with Java release 11.
- Localhost test passes: empty response, binary body, ID/rotation, invalid route,
  disconnect recovery, stale-frame rejection, and port reuse after shutdown.
- Full Gradle build, wireless stream, lifecycle checks, and laptop display pending.
