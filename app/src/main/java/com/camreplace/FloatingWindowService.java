package com.camreplace;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

public class FloatingWindowService extends Service {

    private WindowManager windowManager;
    private View floatingView;
    private WindowManager.LayoutParams params;

    private static final float PAN_STEP = 30f;
    private static final float ZOOM_STEP = 0.1f;
    private static final float ZOOM_MAX = 4.0f;
    private static final float ZOOM_MIN = 0.5f;

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        floatingView = LayoutInflater.from(this).inflate(R.layout.floating_controls, null);

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 20;
        params.y = 200;

        windowManager.addView(floatingView, params);
        setupControls();
        setupDrag();
    }

    private void setupControls() {
        TextView tvZoom = floatingView.findViewById(R.id.tvZoomLevel);

        floatingView.findViewById(R.id.btnZoomIn).setOnClickListener(v -> {
            CameraInjectService.zoomFactor = Math.min(ZOOM_MAX,
                    CameraInjectService.zoomFactor + ZOOM_STEP);
            tvZoom.setText(String.format("%.1fx", CameraInjectService.zoomFactor));
        });

        floatingView.findViewById(R.id.btnZoomOut).setOnClickListener(v -> {
            CameraInjectService.zoomFactor = Math.max(ZOOM_MIN,
                    CameraInjectService.zoomFactor - ZOOM_STEP);
            tvZoom.setText(String.format("%.1fx", CameraInjectService.zoomFactor));
        });

        floatingView.findViewById(R.id.btnLeft).setOnClickListener(v ->
                CameraInjectService.offsetX -= PAN_STEP);

        floatingView.findViewById(R.id.btnRight).setOnClickListener(v ->
                CameraInjectService.offsetX += PAN_STEP);

        floatingView.findViewById(R.id.btnUp).setOnClickListener(v ->
                CameraInjectService.offsetY -= PAN_STEP);

        floatingView.findViewById(R.id.btnDown).setOnClickListener(v ->
                CameraInjectService.offsetY += PAN_STEP);

        floatingView.findViewById(R.id.btnReset).setOnClickListener(v -> {
            CameraInjectService.zoomFactor = 1.0f;
            CameraInjectService.offsetX = 0f;
            CameraInjectService.offsetY = 0f;
            tvZoom.setText("1.0x");
        });

        floatingView.findViewById(R.id.btnClose).setOnClickListener(v -> stopSelf());
    }

    private void setupDrag() {
        final int[] initialX = {0};
        final int[] initialY = {0};
        final float[] initialTouchX = {0};
        final float[] initialTouchY = {0};

        View dragHandle = floatingView.findViewById(R.id.dragHandle);
        dragHandle.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    initialX[0] = params.x;
                    initialY[0] = params.y;
                    initialTouchX[0] = event.getRawX();
                    initialTouchY[0] = event.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    params.x = initialX[0] + (int)(event.getRawX() - initialTouchX[0]);
                    params.y = initialY[0] + (int)(event.getRawY() - initialTouchY[0]);
                    windowManager.updateViewLayout(floatingView, params);
                    return true;
            }
            return false;
        });
    }

    @Override
    public void onDestroy() {
        if (floatingView != null) windowManager.removeView(floatingView);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
