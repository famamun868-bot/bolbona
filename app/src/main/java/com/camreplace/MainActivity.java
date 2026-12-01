package com.camreplace;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQUEST_VIDEO_PICK = 1001;
    private static final int REQUEST_OVERLAY_PERMISSION = 1002;

    private Uri selectedVideoUri = null;
    private TextView tvStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = findViewById(R.id.tvStatus);
        Button btnSelectVideo = findViewById(R.id.btnSelectVideo);
        Button btnReplace = findViewById(R.id.btnReplace);
        Button btnStop = findViewById(R.id.btnStop);

        btnSelectVideo.setOnClickListener(v -> pickVideo());

        btnReplace.setOnClickListener(v -> {
            if (selectedVideoUri == null) {
                Toast.makeText(this, "আগে ভিডিও সিলেক্ট করুন", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!RootUtils.isRooted()) {
                Toast.makeText(this, "Root পাওয়া যাচ্ছে না", Toast.LENGTH_SHORT).show();
                return;
            }
            checkOverlayAndStart();
        });

        btnStop.setOnClickListener(v -> stopServices());

        updateStatus();
    }

    private void pickVideo() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI);
        intent.setType("video/*");
        startActivityForResult(intent, REQUEST_VIDEO_PICK);
    }

    private void checkOverlayAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION);
        } else {
            startInjectService();
        }
    }

    private void startInjectService() {
        Intent injectIntent = new Intent(this, CameraInjectService.class);
        injectIntent.putExtra("video_uri", selectedVideoUri.toString());
        startForegroundService(injectIntent);

        Intent floatIntent = new Intent(this, FloatingWindowService.class);
        startService(floatIntent);

        tvStatus.setText("✅ Active — ভিডিও inject হচ্ছে");
        Toast.makeText(this, "Camera replace চালু হয়েছে", Toast.LENGTH_SHORT).show();
    }

    private void stopServices() {
        stopService(new Intent(this, CameraInjectService.class));
        stopService(new Intent(this, FloatingWindowService.class));
        tvStatus.setText("⛔ Stopped");
    }

    private void updateStatus() {
        if (selectedVideoUri != null) {
            tvStatus.setText("ভিডিও সিলেক্ট করা আছে");
        } else {
            tvStatus.setText("কোনো ভিডিও সিলেক্ট নেই");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_VIDEO_PICK && resultCode == RESULT_OK && data != null) {
            selectedVideoUri = data.getData();
            tvStatus.setText("✅ ভিডিও সিলেক্ট হয়েছে");
            Toast.makeText(this, "ভিডিও সিলেক্ট হয়েছে", Toast.LENGTH_SHORT).show();
        }

        if (requestCode == REQUEST_OVERLAY_PERMISSION) {
            if (Settings.canDrawOverlays(this)) {
                startInjectService();
            } else {
                Toast.makeText(this, "Overlay permission দরকার", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
