# Part A baseline checklist

## Completed

- [x] Install and run on AIR 2 and OnePlus (user verified).
- [x] Camera permission and live capture on AIR 2 (user verified).
- [x] Enumerate supported preview sizes/FPS in diagnostic logs.
- [x] Local JPEG transport over the OnePlus hotspot.
- [x] Receive and display frames in the custom phone app.
- [x] Frame IDs, byte counts, timing and errors in diagnostics.
- [x] Bounded encoding and latest-frame storage.
- [x] Stop/Connect and glasses sender restart recovery (user verified).
- [x] Phone receiver mirrored on laptop over USB (user verified).
- [x] More than one minute of operation; screenshot shows 232 seconds.

See validation-part-a.md for measurements and limits. BONUS-PartA marks this
working baseline; it does not represent completion of future class obligations.

## Remaining documentation and course obligations

- [ ] Record glasses firmware/API/ABI and complete device inventory.
- [ ] Confirm instructor acceptance of USB phone mirroring for laptop display.
- [ ] Optional five-minute stability run and diagnosis of the observed error.
- [ ] In-class demo and required submission.

Cross-device timestamps cannot establish one-way latency without clock alignment.
The implementation uses JPEG, not hardware video encoding. No hardware encoder
capability claim or AI feature is included in this baseline.
