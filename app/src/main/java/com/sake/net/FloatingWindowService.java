package com.sake.net;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.net.TrafficStats;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import com.sake.net.model.NetworkConfig;

public class FloatingWindowService extends Service {
    private static final String CHANNEL_ID = "floating_window_channel";
    private static final int NOTIFICATION_ID = 2;

    public static final String ACTION_UPDATE_STATUS = "com.sake.net.UPDATE_FLOATING_STATUS";

    private WindowManager windowManager;
    private View floatingView;
    private TextView tvUploadSpeed;
    private TextView tvDownloadSpeed;
    private TextView tvNetworkType;
    private TextView btnOnOff;
    private TextView btn2g;
    private TextView btn3g;
    private TextView btn4g;
    private TextView btnClose;

    private Handler handler;
    private Runnable updateRunnable;

    private long lastRxBytes = 0;
    private long lastTxBytes = 0;
    private long lastTime = 0;

    private int initialX;
    private int initialY;
    private float initialTouchX;
    private float initialTouchY;

    private boolean isVpnRunning = false;
    private String currentNetworkType = "正常网络";
    private boolean isDragging = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, createNotification());
        initFloatingWindow();
        startSpeedUpdate();
    }

    private void initFloatingWindow() {
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        floatingView = LayoutInflater.from(this).inflate(R.layout.layout_floating_window, null);

        tvUploadSpeed = floatingView.findViewById(R.id.tv_upload_speed);
        tvDownloadSpeed = floatingView.findViewById(R.id.tv_download_speed);
        tvNetworkType = floatingView.findViewById(R.id.tv_network_type);
        btnOnOff = floatingView.findViewById(R.id.btn_on_off);
        btn2g = floatingView.findViewById(R.id.btn_2g);
        btn3g = floatingView.findViewById(R.id.btn_3g);
        btn4g = floatingView.findViewById(R.id.btn_4g);
        btnClose = floatingView.findViewById(R.id.btn_close);

        int layoutType;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            layoutType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        } else {
            layoutType = WindowManager.LayoutParams.TYPE_PHONE;
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 20;
        params.y = 100;

        windowManager.addView(floatingView, params);

        setupDrag(params);
        setupButtons();
    }

    private void setupDrag(WindowManager.LayoutParams params) {
        floatingView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        isDragging = false;
                        initialX = params.x;
                        initialY = params.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return false;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - initialTouchX);
                        int dy = (int) (event.getRawY() - initialTouchY);
                        if (Math.abs(dx) > 5 || Math.abs(dy) > 5) {
                            isDragging = true;
                            params.x = initialX + dx;
                            params.y = initialY + dy;
                            windowManager.updateViewLayout(floatingView, params);
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void setupButtons() {
        btnOnOff.setOnClickListener(v -> {
            if (isDragging) return;
            toggleVpn();
        });

        btn2g.setOnClickListener(v -> {
            if (isDragging) return;
            applyPreset("2G");
        });

        btn3g.setOnClickListener(v -> {
            if (isDragging) return;
            applyPreset("3G");
        });

        btn4g.setOnClickListener(v -> {
            if (isDragging) return;
            applyPreset("4G");
        });

        btnClose.setOnClickListener(v -> {
            if (isDragging) return;
            stopSelf();
        });
    }

    private void toggleVpn() {
        Intent intent = new Intent(this, NetworkSimulatorVpnService.class);
        if (isVpnRunning) {
            stopService(intent);
            isVpnRunning = false;
            currentNetworkType = "正常网络";
        } else {
            startService(intent);
            isVpnRunning = true;
            currentNetworkType = NetworkConfig.load(this).getSummary();
        }
        updateStatusUI();
    }

    private void applyPreset(String type) {
        int delay, jitter, packetLoss, bandwidth;

        switch (type) {
            case "2G":
                delay = 400;
                jitter = 100;
                packetLoss = 8;
                bandwidth = 30;
                break;
            case "3G":
                delay = 150;
                jitter = 50;
                packetLoss = 2;
                bandwidth = 350;
                break;
            case "4G":
                delay = 40;
                jitter = 15;
                packetLoss = 0;
                bandwidth = 3000;
                break;
            default:
                return;
        }

        NetworkConfig config = new NetworkConfig(delay, jitter, packetLoss, bandwidth);
        config.save(this);

        currentNetworkType = type;
        updateStatusUI();

        if (isVpnRunning) {
            Intent stopIntent = new Intent(this, NetworkSimulatorVpnService.class);
            stopService(stopIntent);
            Intent startIntent = new Intent(this, NetworkSimulatorVpnService.class);
            startService(startIntent);
        }

        Toast.makeText(this, "已切换到 " + type, Toast.LENGTH_SHORT).show();
    }

    private void updateStatusUI() {
        tvNetworkType.setText(currentNetworkType);

        if (isVpnRunning) {
            btnOnOff.setText("关闭弱网");
            btnOnOff.setBackgroundResource(R.drawable.btn_on_bg);
        } else {
            btnOnOff.setText("开启弱网");
            btnOnOff.setBackgroundResource(R.drawable.btn_normal_bg);
        }
    }

    private void startSpeedUpdate() {
        handler = new Handler();
        lastRxBytes = TrafficStats.getTotalRxBytes();
        lastTxBytes = TrafficStats.getTotalTxBytes();
        lastTime = System.currentTimeMillis();

        updateRunnable = new Runnable() {
            @Override
            public void run() {
                updateSpeed();
                handler.postDelayed(this, 1000);
            }
        };
        handler.post(updateRunnable);
    }

    private void updateSpeed() {
        long currentRxBytes = TrafficStats.getTotalRxBytes();
        long currentTxBytes = TrafficStats.getTotalTxBytes();
        long currentTime = System.currentTimeMillis();

        long timeDiff = currentTime - lastTime;
        if (timeDiff == 0) timeDiff = 1;

        long rxSpeed = (currentRxBytes - lastRxBytes) * 1000 / timeDiff;
        long txSpeed = (currentTxBytes - lastTxBytes) * 1000 / timeDiff;

        tvDownloadSpeed.setText("↓ " + formatSpeed(rxSpeed));
        tvUploadSpeed.setText("↑ " + formatSpeed(txSpeed));

        lastRxBytes = currentRxBytes;
        lastTxBytes = currentTxBytes;
        lastTime = currentTime;
    }

    private String formatSpeed(long bytesPerSecond) {
        if (bytesPerSecond < 1024) {
            return bytesPerSecond + " B/s";
        } else if (bytesPerSecond < 1024 * 1024) {
            return String.format("%.1f KB/s", bytesPerSecond / 1024.0);
        } else {
            return String.format("%.2f MB/s", bytesPerSecond / (1024.0 * 1024.0));
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_UPDATE_STATUS.equals(intent.getAction())) {
            isVpnRunning = intent.getBooleanExtra("vpn_running", false);
            updateStatusUI();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (handler != null && updateRunnable != null) {
            handler.removeCallbacks(updateRunnable);
        }
        if (floatingView != null && windowManager != null) {
            windowManager.removeView(floatingView);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "悬浮窗服务",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("网速悬浮窗服务运行中");

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification createNotification() {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        return builder
                .setContentTitle("网速悬浮窗")
                .setContentText("实时网速监控运行中")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
    }
}