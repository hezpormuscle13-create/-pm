package com.ffspam;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Random;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private WindowManager wm;
    private View overlay;
    private boolean running = false;
    private Handler handler = new Handler(Looper.getMainLooper());
    private int delayMs = 15; // 15ms = cực nhanh, giảm nếu muốn nhanh hơn
    private final Random rnd = new Random();

    // Anti-ban: random nhẹ để không tạo pattern cố định
    private int nextDelay() {
        return delayMs + rnd.nextInt(6); // jitter 0-5ms
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(buildUI());

        // Xin quyền Shizuku (nếu chưa có)
        Shizuku.addRequestPermissionResultListener((req, grant) ->
                Toast.makeText(this, "Shizuku: " + (grant == 0 ? "OK" : "Denied"),
                        Toast.LENGTH_SHORT).show());

        if (Shizuku.isRemote() || Shizuku.checkSelfPermission() != 0) {
            Shizuku.requestPermission(1);
        }

        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:" + getPackageName())));
        }
    }

    private View buildUI() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 60, 40, 40);

        TextView tv = new TextView(this);
        tv.setText("FF Spam Kéo - Shizuku Mode\nNhấn START để bật overlay");
        tv.setTextSize(18);
        root.addView(tv);

        SeekBar sb = new SeekBar(this);
        sb.setMax(50);
        sb.setProgress(delayMs - 1);
        TextView lbl = new TextView(this);
        lbl.setText("Delay: " + delayMs + " ms");
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                delayMs = p + 1;
                lbl.setText("Delay: " + delayMs + " ms");
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        root.addView(lbl);
        root.addView(sb);

        Button btn = new Button(this);
        btn.setText("SHOW OVERLAY");
        btn.setOnClickListener(v -> {
            if (overlay == null) showOverlay();
            else Toast.makeText(this, "Overlay đang bật", Toast.LENGTH_SHORT).show();
        });
        root.addView(btn);

        return root;
    }

    private void showOverlay() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setBackgroundColor(Color.argb(180, 0, 0, 0));
        box.setPadding(20, 10, 20, 10);

        Button toggle = new Button(this);
        toggle.setText("SPAM");
        toggle.setOnClickListener(v -> {
            running = !running;
            toggle.setText(running ? "STOP" : "SPAM");
            if (running) spamLoop();
        });
        box.addView(toggle);

        Button close = new Button(this);
        close.setText("X");
        close.setOnClickListener(v -> {
            running = false;
            wm.removeView(box);
            overlay = null;
        });
        box.addView(close);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 100;
        lp.y = 200;

        box.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy;
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = e.getRawX() - lp.x; dy = e.getRawY() - lp.y;
                        return false;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = (int)(e.getRawX() - dx);
                        lp.y = (int)(e.getRawY() - dy);
                        wm.updateViewLayout(box, lp);
                        return true;
                }
                return false;
            }
        });

        wm.addView(box, lp);
        overlay = box;
    }

    // ===== Vòng lặp spam thông qua Shizuku (input swipe / motionevent) =====
    private void spamLoop() {
        if (!running) return;

        // Gửi 1 cú kéo mượt: DOWN -> nhiều MOVE -> UP thông qua shizuku + input
        // Cách nhanh nhất: dùng lệnh `input motionevent` liên tiếp (Android 12+)
        // Hoặc dùng `input swipe` cho vuốt.
        // Ở đây dùng motionevent cho mượt, nếu máy cũ fallback swipe.
        try {
            int x1 = 400, y1 = 800, x2 = 700, y2 = 800;
            // Nếu có Shizuku thì input chạy trong shell -> nhanh, mượt hơn nhiều
            String cmd = "input touchscreen swipe " + x1 + " " + y1 + " " + x2 + " " + y2 + " " + Math.max(5, delayMs);
            // Hoặc dùng: input motionevent DOWN x y ... (type DOWN/MOVE/UP, Android 12+)
            Shizuku.newProcess(new String[]{"sh", "-c", cmd}, null, null).waitFor();
        } catch (Exception ignored) { }

        handler.postDelayed(this::spamLoop, nextDelay());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        running = false;
    }
}
