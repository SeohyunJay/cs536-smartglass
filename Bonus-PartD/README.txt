Part D: Conditional frame transfer

Motivation: the selected home baseline contained 77 duplicate JPEG responses,
accounting for 1,397,832 bytes (7.59% of JPEG payload). This is not an achieved
saving. Field comparison remains required.

Implementation:
- Sender supplies an ETag containing a random per-server epoch and frame ID.
- Receiver sends If-None-Match for its last decoded frame.
- A fresh matching frame receives HTTP 304 with no JPEG body.
- A new frame or restarted sender receives HTTP 200 with the JPEG.
- Missing or >3-second-old frames still receive 503, even with a matching ETag.
- An unchanged response never updates the AI frame freshness timestamp.
- Older senders without ETags remain usable with full JPEG transfers.
- Phone checkbox: Avoid repeat frame transfers (reconnect to apply).
  Enabled by default. Disable and reconnect for the baseline condition.

Logs:
stream_config includes conditional_frames.
frame_not_modified includes request_ms, jpeg_bytes=0 and avoided_jpeg_bytes.
Avoided bytes count the last JPEG body that would have been repeated at those
requests. This is a payload counter, not total network savings: HTTP overhead
and polling still exist. frame_received now counts only full 200 JPEG responses;
include 304 responses when calculating total request rates. Compare distinct
frame arrivals, not raw 200 counts, across conditions.

Hardware protocol:
1. Save previous logs. Install the updated app on BOTH devices via Android Studio.
2. Start the glasses sender and note its new IP and pairing code.
3. Keep network, scene, camera position and AI interval the same for both trials.
4. Disable the checkbox, reconnect, and run a baseline trial (>=3 minutes).
   Pause and export; note trial start/end and label baseline-off.
5. Enable the checkbox, reconnect, and repeat (>=3 minutes). Export optimized-on.
6. Confirm normal live video, automatic advancement, and glasses instructions.
7. Restart the glasses sender, reconnect as needed and confirm new frames resume.
   Re-enter its new pairing code. Keep restart testing separate from timing trials.
8. Preserve raw logs and independently note mistakes or interruptions.

Compare actual JPEG bytes/time, unchanged responses, distinct frame arrival rate,
frame gaps, failures, and task behavior. A single pair is a preliminary experiment,
not a general result. Repeat/order-counterbalance if time permits. Do not claim
7.59% measured improvement from baseline data alone. No Part D completion tag
should be assigned before the field comparison is reviewed.
