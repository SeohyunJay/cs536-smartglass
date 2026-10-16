package com.seohyun.smartglassstream;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.List;
import java.util.Locale;

/** AIR 2 capture probe. Uses the legacy Camera API recommended by INMO. */
@SuppressWarnings("deprecation")
public class MainActivity extends Activity implements SurfaceHolder.Callback {
    private static final String TAG = "SmartGlassCamera";
    private static final int CAMERA_PERMISSION = 10;
    private Camera camera;
    private SurfaceView preview;
    private TextView status;
    private boolean resumed;
    private boolean surfaceReady;
    private long frames;
    private long startTime;
    private long lastUpdate;
    private String captureSize = "";
    private int previewWidth;
    private int previewHeight;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        preview = new SurfaceView(this);
        root.addView(preview, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setBackgroundColor(0xBB000000);
        status.setTextSize(16);
        status.setPadding(12, 8, 12, 8);
        status.setText("Waiting for camera permission...");
        root.addView(status, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        setContentView(root);
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fitPreview());
        preview.getHolder().addCallback(this);
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        startCamera();
    }

    @Override protected void onPause() {
        resumed = false;
        releaseCamera();
        super.onPause();
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        startCamera();
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) { }

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        releaseCamera();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == CAMERA_PERMISSION) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                status.setText("Camera permission denied. Enable it in app settings, then reopen.");
            }
        }
    }

    private void startCamera() {
        if (!resumed || !surfaceReady || camera != null ||
                checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        try {
            int count = Camera.getNumberOfCameras();
            Log.i(TAG, "Camera count=" + count);
            if (count == 0) throw new IllegalStateException("No camera exposed by this device");
            // INMO documents camera 0 as the AIR 2 RGB camera.
            camera = Camera.open(0);
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(0, info);
            Camera.Parameters parameters = camera.getParameters();
            List<Camera.Size> sizes = parameters.getSupportedPreviewSizes();
            Camera.Size chosen = parameters.getPreviewSize();
            if (sizes != null && !sizes.isEmpty()) {
                long best = Long.MAX_VALUE;
                for (Camera.Size size : sizes) {
                    Log.i(TAG, "Preview size=" + size.width + "x" + size.height);
                    long distance = Math.abs((long)size.width * size.height - 640L * 480L);
                    if (distance < best) { best = distance; chosen = size; }
                }
            }
            List<int[]> ranges = parameters.getSupportedPreviewFpsRange();
            if (ranges != null) for (int[] range : ranges) {
                Log.i(TAG, "Supported FPS range=" + range[0] + ".." + range[1] + " (1000 units/fps)");
            }
            parameters.setPreviewSize(chosen.width, chosen.height);
            camera.setParameters(parameters);
            Camera.Size actual = camera.getParameters().getPreviewSize();
            captureSize = actual.width + "x" + actual.height;
            int rotation = getWindowManager().getDefaultDisplay().getRotation();
            int degrees = rotation == Surface.ROTATION_90 ? 90 :
                    rotation == Surface.ROTATION_180 ? 180 : rotation == Surface.ROTATION_270 ? 270 : 0;
            int orientation;
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
                orientation = (360 - (info.orientation + degrees) % 360) % 360;
            } else {
                orientation = (info.orientation - degrees + 360) % 360;
            }
            camera.setDisplayOrientation(orientation);
            previewWidth = orientation % 180 == 0 ? actual.width : actual.height;
            previewHeight = orientation % 180 == 0 ? actual.height : actual.width;
            fitPreview();
            camera.setPreviewDisplay(preview.getHolder());
            frames = 0;
            startTime = lastUpdate = SystemClock.elapsedRealtime();
            camera.setErrorCallback((error, source) -> {
                Log.e(TAG, "Camera error=" + error);
                releaseCamera();
                status.setText("Camera error " + error + ". Reopen the app to retry.");
            });
            camera.setPreviewCallback((data, source) -> {
                frames++;
                long now = SystemClock.elapsedRealtime();
                if (now - lastUpdate >= 1000) {
                    double seconds = (now - startTime) / 1000.0;
                    String message = String.format(Locale.US,
                            "Camera 0 | %s\nFrames: %d | %.1f fps avg | %.0fs",
                            captureSize, frames, frames / seconds, seconds);
                    status.setText(message);
                    Log.i(TAG, message.replace('\n', ' '));
                    lastUpdate = now;
                }
            });
            camera.startPreview();
            status.setText("Camera 0 | " + captureSize + "\nWaiting for frames...");
        } catch (Exception error) {
            Log.e(TAG, "Cannot start preview", error);
            releaseCamera();
            status.setText("Camera failed: " + error.getClass().getSimpleName() + "\n" + error.getMessage());
        }
    }

    private void fitPreview() {
        if (previewWidth <= 0 || previewHeight <= 0) return;
        android.view.View parent = (android.view.View)preview.getParent();
        if (parent.getWidth() == 0 || parent.getHeight() == 0) return;
        float scale = Math.min((float)parent.getWidth() / previewWidth,
                (float)parent.getHeight() / previewHeight);
        int width = Math.round(previewWidth * scale);
        int height = Math.round(previewHeight * scale);
        if (preview.getLayoutParams().width != width || preview.getLayoutParams().height != height) {
            preview.setLayoutParams(new FrameLayout.LayoutParams(width, height, Gravity.CENTER));
        }
    }

    private void releaseCamera() {
        Camera oldCamera = camera;
        camera = null;
        if (oldCamera == null) return;
        try { oldCamera.setPreviewCallback(null); oldCamera.stopPreview(); }
        catch (RuntimeException error) { Log.w(TAG, "Preview cleanup", error); }
        finally { oldCamera.release(); }
    }
}
