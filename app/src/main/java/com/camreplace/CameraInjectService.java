package com.camreplace;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.IBinder;
import android.util.Log;

import java.io.File;

public class CameraInjectService extends Service {

    private static final String TAG = "CameraInjectService";
    private static final String CHANNEL_ID = "camreplace_channel";
    private static final int NOTIF_ID = 1;

    public static volatile float zoomFactor = 1.0f;
    public static volatile float offsetX = 0f;
    public static volatile float offsetY = 0f;

    private volatile boolean running = false;
    private Thread injectThread;
    private String videoUriStr;

    private static final String[] CAMERA_DEVICES = {"/dev/video0", "/dev/video1", "/dev/video2"};
    private String activeCameraDevice = null;

    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int FPS = 30;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            videoUriStr = intent.getStringExtra("video_uri");
        }

        startForeground(NOTIF_ID, buildNotification());

        activeCameraDevice = findCameraDevice();
        if (activeCameraDevice == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        running = true;
        injectThread = new Thread(this::injectLoop);
        injectThread.start();

        return START_STICKY;
    }

    private String findCameraDevice() {
        for (String dev : CAMERA_DEVICES) {
            if (new File(dev).exists()) return dev;
        }
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "ls /dev/video*"});
            byte[] out = p.getInputStream().readAllBytes();
            String result = new String(out).trim();
            if (!result.isEmpty()) {
                return result.split("\n")[0].trim();
            }
        } catch (Exception e) {
            Log.e(TAG, e.getMessage());
        }
        return null;
    }

    private void injectLoop() {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(getApplicationContext(), Uri.parse(videoUriStr));
            String durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long durationMs = Long.parseLong(durationStr);
            long frameInterval = 1000L / FPS;
            long startTime = System.currentTimeMillis();

            while (running) {
                long elapsed = (System.currentTimeMillis() - startTime) % durationMs;
                Bitmap frame = retriever.getFrameAtTime(elapsed * 1000,
                        MediaMetadataRetriever.OPTION_CLOSEST);

                if (frame != null) {
                    Bitmap processed = applyTransform(frame);
                    byte[] yuv = bitmapToYUV420(processed);
                    writeToDevice(yuv);
                    if (processed != frame) processed.recycle();
                    frame.recycle();
                }

                Thread.sleep(frameInterval);
            }
        } catch (Exception e) {
            Log.e(TAG, e.getMessage());
        } finally {
            try { retriever.release(); } catch (Exception ignored) {}
        }
    }

    private Bitmap applyTransform(Bitmap src) {
        float zoom = zoomFactor;
        float dx = offsetX;
        float dy = offsetY;

        Bitmap scaled = Bitmap.createScaledBitmap(src, WIDTH, HEIGHT, true);
        if (zoom == 1.0f && dx == 0f && dy == 0f) return scaled;

        Bitmap result = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.drawColor(0xFF000000);
        Matrix matrix = new Matrix();
        matrix.postScale(zoom, zoom, WIDTH / 2f, HEIGHT / 2f);
        matrix.postTranslate(dx, dy);
        canvas.drawBitmap(scaled, matrix, null);
        scaled.recycle();
        return result;
    }

    private void writeToDevice(byte[] data) {
        try {
            String cmd = "dd bs=" + data.length + " count=1 of=" + activeCameraDevice;
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            p.getOutputStream().write(data);
            p.getOutputStream().flush();
            p.getOutputStream().close();
            p.waitFor();
        } catch (Exception e) {
            Log.e(TAG, e.getMessage());
        }
    }

    private byte[] bitmapToYUV420(Bitmap bmp) {
        Bitmap scaled = Bitmap.createScaledBitmap(bmp, WIDTH, HEIGHT, true);
        int[] argb = new int[WIDTH * HEIGHT];
        scaled.getPixels(argb, 0, WIDTH, 0, 0, WIDTH, HEIGHT);
        if (scaled != bmp) scaled.recycle();

        byte[] yuv = new byte[WIDTH * HEIGHT * 3 / 2];
        int yIndex = 0;
        int uvIndex = WIDTH * HEIGHT;

        for (int j = 0; j < HEIGHT; j++) {
            for (int i = 0; i < WIDTH; i++) {
                int pixel = argb[j * WIDTH + i];
                int r = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8) & 0xFF;
                int b = pixel & 0xFF;

                int Y = ((66 * r + 129 * g + 25 * b + 128) >> 8) + 16;
                int U = ((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128;
                int V = ((112 * r - 94 * g - 18 * b + 128) >> 8) + 128;

                yuv[yIndex++] = (byte) Math.max(0, Math.min(255, Y));
                if (j % 2 == 0 && i % 2 == 0 && uvIndex < yuv.length - 1) {
                    yuv[uvIndex++] = (byte) Math.max(0, Math.min(255, V));
                    yuv[uvIndex++] = (byte) Math.max(0, Math.min(255, U));
                }
            }
        }
        return yuv;
    }

    @Override
    public void onDestroy() {
        running = false;
        if (injectThread != null) injectThread.interrupt();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Camera Inject", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("CamReplace Active")
                .setContentText("ভিডিও inject হচ্ছে")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .build();
    }
}
