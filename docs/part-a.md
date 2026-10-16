# Part A implementation gates

## 1. Device access

- [ ] Both devices appear as `device` in `adb devices -l`.
- [ ] Record model, Android version, API level, and ABI.
- [ ] Install and launch a minimal APK on AIR 2.

## 2. Camera capture

- [ ] Obtain camera permission and display a live preview on AIR 2.
- [ ] Enumerate camera IDs, capture sizes, and supported frame rates.
- [ ] Verify camera release and reacquisition when pausing/resuming.
- [ ] Verify available encoder capabilities before selecting a codec.

## 3. Glasses to phone

- [ ] Establish a controlled local wireless connection.
- [ ] Receive and display camera frames in our phone app.
- [ ] Add frame sequence numbers, byte counters, error logging, and timestamps.
- [ ] Bound queues to prevent unbounded latency and memory use.
- [ ] Handle disconnect and reconnect without restarting both devices.

Transport and encoding are intentionally undecided until capture works.
Initial low-resolution settings are engineering targets, not assignment rules.

## 4. Laptop and acceptance

- [ ] Display the phone's received stream on the laptop.
- [ ] Confirm whether USB screen mirroring meets the instructor's laptop expectation.
- [ ] Demonstrate continuous end-to-end operation for more than 60 seconds.
- [ ] Perform an additional five-minute stability run.
- [ ] Document setup, device versions, network topology, and measured behavior.
- [ ] Commit working source and create `BONUS-PartA` only after validation.

Cross-device timestamps cannot be directly subtracted for one-way latency without
clock alignment. Start with within-device durations and clearly defined counters.
Keep the initial streaming implementation independent of AI functionality.
