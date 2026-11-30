package com.seohyun.smartglassstream;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import com.seohyun.smartglassstream.assistant.FrameSnapshot;

public class ReceiverActivity extends Activity {
    private EditText address;
    private TextView status;
    private CheckBox conditionalFrames;
    private ImageView image;
    private Session session;
    private Bitmap displayed;
    private FrameSnapshot latestFrame;
    protected final FrameSnapshot latestFrame() { return latestFrame; }
    protected void addAssistantControls(LinearLayout root) { }
    protected void streamEvent(String name,Object... values) { }
    private String connectedHost="";
    protected final String glassesHost() { return connectedHost; }
    private static final class Session {
        volatile boolean active = true;
        volatile HttpURLConnection connection;
        Thread thread;
        final AtomicBoolean displayPending = new AtomicBoolean();
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(12, 12, 12, 12);
        address = new EditText(this);
        address.setSingleLine(true);
        address.setHint("Glasses Wi-Fi IP, e.g. 192.168.x.x");
        address.setText(getPreferences(0).getString("address", ""));
        root.addView(address);
        LinearLayout controls = new LinearLayout(this);
        Button connect = new Button(this);
        connect.setText("Connect");
        connect.setOnClickListener(v -> connect());
        controls.addView(connect);
        Button stop = new Button(this);
        stop.setText("Stop");
        stop.setOnClickListener(v -> { stop(); status.setText("Stopped"); });
        controls.addView(stop);
        root.addView(controls);
        conditionalFrames = new CheckBox(this);
        conditionalFrames.setText("Avoid repeat frame transfers (reconnect to apply)");
        conditionalFrames.setChecked(true);
        root.addView(conditionalFrames);
        status = new TextView(this);
        status.setText("Start the glasses sender, then enter its Wi-Fi IP above.");
        root.addView(status);
        addAssistantControls(root);
        image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(image, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }
    private void connect() {
        stop();
        String host = address.getText().toString().trim();
        // Numeric IPv4 only: avoid accidental external URL or hostname requests.
        String[] parts = host.split("\\.");
        try {
            if (parts.length != 4) throw new IllegalArgumentException();
            for (String part : parts) {
                if (!part.matches("[0-9]{1,3}") || Integer.parseInt(part) > 255) throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException error) { status.setText("Enter the glasses' IPv4 address only (no http:// or port)."); return; }
        getPreferences(0).edit().putString("address", host).apply();
        Session current = new Session();
        connectedHost=host;
        session = current;
        status.setText("Connecting to " + host + "...");
        boolean conditional = conditionalFrames.isChecked();
        streamEvent("stream_config", "conditional_frames", conditional);
        current.thread = new Thread(() -> receive(current, host, conditional), "frame-receiver");
        current.thread.start();
    }
    private void receive(Session current, String host, boolean conditional) {
        long received = 0, bytes = 0, failures = 0, lastFrame = -1;
        long started = SystemClock.elapsedRealtime();
        long previousReceived=0;
        String lastEtag = null;
        int lastJpegBytes = 0;
        while (current.active) {
            long begin = SystemClock.elapsedRealtime();
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection)new URL("http://" + host + ":8080/frame.jpg").openConnection(Proxy.NO_PROXY);
                current.connection = connection;
                if (!current.active) break;
                connection.setConnectTimeout(2000);
                connection.setReadTimeout(2000);
                connection.setUseCaches(false);
                connection.setInstanceFollowRedirects(false);
                if (conditional && lastEtag != null) connection.setRequestProperty("If-None-Match", lastEtag);
                int responseCode = connection.getResponseCode();
                if (responseCode == 304) {
                    if (!conditional || lastEtag == null || !lastEtag.equals(connection.getHeaderField("ETag")))
                        throw new IOException("Unexpected unchanged-frame response");
                    long unchangedAt = SystemClock.elapsedRealtime();
                    int avoidedBytes = lastJpegBytes;
                    // Do not refresh the image timestamp: a repeat is not new evidence.
                    runOnUiThread(() -> { if (session == current && current.active)
                        streamEvent("frame_not_modified", "jpeg_bytes", 0,
                                "avoided_jpeg_bytes", avoidedBytes, "request_ms", unchangedAt-begin); });
                } else {
                if (responseCode != 200) throw new IOException("Sender has no frame yet (HTTP " + connection.getResponseCode() + ")");
                String etag = connection.getHeaderField("ETag");
                long frameId = Long.parseLong(connection.getHeaderField("X-Frame-Id"));
                int rotation = Integer.parseInt(connection.getHeaderField("X-Rotation"));
                if (rotation != 0 && rotation != 90 && rotation != 180 && rotation != 270) throw new IOException("Invalid rotation");
                int length = connection.getContentLength();
                if (length <= 0 || length > 2 * 1024 * 1024) throw new IOException("Invalid JPEG length");
                byte[] jpeg = new byte[length];
                try (DataInputStream input = new DataInputStream(connection.getInputStream())) { input.readFully(jpeg); }
                long receivedElapsedMs = SystemClock.elapsedRealtime();
                long gap=previousReceived==0?0:receivedElapsedMs-previousReceived;
                previousReceived=receivedElapsedMs;
                runOnUiThread(() -> {if(session==current&&current.active)streamEvent("frame_received",
                        "frame_id",frameId,"received_elapsed_ms",receivedElapsedMs,"jpeg_bytes",length,
                        "request_ms",receivedElapsedMs-begin,"interarrival_ms",gap,
                        "stall_over_1000ms",gap>1000);});
                bytes += length;
                if ((frameId != lastFrame || (etag != null && !etag.equals(lastEtag))) && !current.displayPending.get()) {
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, bounds);
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || (long)bounds.outWidth * bounds.outHeight > 4000000) throw new IOException("Invalid image dimensions");
                    Bitmap bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
                    if (bitmap == null) throw new IOException("Cannot decode JPEG");
                    if (rotation != 0) {
                        Matrix matrix = new Matrix(); matrix.postRotate(rotation);
                        Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                        if (rotated != bitmap) bitmap.recycle();
                        bitmap = rotated;
                    }
                    lastFrame = frameId;
                    lastEtag = etag;
                    lastJpegBytes = length;
                    received++;
                    double seconds = Math.max(0.001, (SystemClock.elapsedRealtime() - started) / 1000.0);
                    String message = String.format(Locale.US, "Frames: %d | %.1f fps | %.0fs\nJPEG: %.2f Mbps avg | request: %d ms | errors: %d",
                            received, received / seconds, seconds, bytes * 8 / seconds / 1000000.0,
                            SystemClock.elapsedRealtime() - begin, failures);
                    Log.i("SmartGlassReceiver", message.replace('\n', ' '));
                    Bitmap next = bitmap;
                    current.displayPending.set(true);
                    runOnUiThread(() -> {
                        if (session == current && current.active) {
                            latestFrame = new FrameSnapshot(jpeg, frameId, rotation, receivedElapsedMs);
                            image.setImageBitmap(next); displayed = next;
                            // ImageView/rendering may still reference the old bitmap; let GC reclaim it.
                            status.setText(message);
                        } else next.recycle();
                        current.displayPending.set(false);
                    });
                }
                } // Full JPEG response
            } catch (Exception error) {
                failures++;
                lastEtag = null;
                lastFrame = -1; // Sender IDs restart when its activity resumes.
                Log.w("SmartGlassReceiver", "Receive failed", error);
                runOnUiThread(() -> { if (session == current && current.active) {
                    latestFrame = null;
                    streamEvent("stream_failure","error_type",error.getClass().getSimpleName());
                    image.setImageDrawable(null); displayed = null;
                    status.setText("No live video. Retrying: " + error.getClass().getSimpleName() + ": " + error.getMessage());
                }});
                try { Thread.sleep(1000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); break; }
            } finally {
                if (connection != null) connection.disconnect();
                current.connection = null;
            }
            try { Thread.sleep(Math.max(1, 200 - (SystemClock.elapsedRealtime() - begin))); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); break; }
        }
    }
    private void stop() {
        connectedHost="";
        latestFrame = null;
        Session old = session; session = null;
        if (old != null) {
            old.active = false;
            if (old.connection != null) old.connection.disconnect();
            old.thread.interrupt();
        }
        if (image != null) image.setImageDrawable(null);
        displayed = null;
    }
    @Override protected void onPause() { stop(); status.setText("Stopped. Tap Connect to resume."); super.onPause(); }
}
