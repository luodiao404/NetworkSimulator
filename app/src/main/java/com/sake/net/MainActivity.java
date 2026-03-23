package com.sake.net;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.sake.net.model.NetworkConfig;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "MainActivity";

    private TextView tvStatus;
    private TextView tvConfigSummary;
    private Button btnToggle;
    private Button btnConfig;
    private Button btnLogs;
    private Button btnFloating;

    private boolean isRunning = false;
    private boolean isFloatingShowing = false;
    private NetworkConfig config;

    private final ActivityResultLauncher<Intent> vpnPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    startService();
                } else {
                    Toast.makeText(this, "需要VPN权限才能进行网络模拟", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> overlayPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    if (Settings.canDrawOverlays(this)) {
                        startFloatingWindow();
                    } else {
                        Toast.makeText(this, "需要悬浮窗权限", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        loadConfig();
        setupListeners();
    }

    private void initViews() {
        tvStatus = findViewById(R.id.tv_status);
        tvConfigSummary = findViewById(R.id.tv_config_summary);
        btnToggle = findViewById(R.id.btn_toggle);
        btnConfig = findViewById(R.id.btn_config);
        btnLogs = findViewById(R.id.btn_logs);
        btnFloating = findViewById(R.id.btn_floating);
    }

    private void loadConfig() {
        config = NetworkConfig.load(this);
        updateConfigSummary();
    }

    private void setupListeners() {
        btnToggle.setOnClickListener(v -> toggleService());

        btnConfig.setOnClickListener(v -> {
            Intent intent = new Intent(this, ConfigActivity.class);
            startActivity(intent);
        });

        btnLogs.setOnClickListener(v -> {
            Intent intent = new Intent(this, RequestLogActivity.class);
            startActivity(intent);
        });

        btnFloating.setOnClickListener(v -> toggleFloatingWindow());
    }

    private void toggleService() {
        if (isRunning) {
            stopService();
        } else {
            startService();
        }
    }

    private void startService() {
        if (config.isVpnMode()) {
            startVpnService();
        } else {
            startProxyService();
        }
    }

    private void stopService() {
        if (config.isVpnMode()) {
            Intent intent = new Intent(this, NetworkSimulatorVpnService.class);
            stopService(intent);
        } else {
            Intent intent = new Intent(this, ProxyServerService.class);
            stopService(intent);
        }
        isRunning = false;
        updateUI();
        Toast.makeText(this, "弱网模拟已停止", Toast.LENGTH_SHORT).show();
    }

    private void startVpnService() {
        Intent intent = VpnService.prepare(this);
        if (intent != null) {
            vpnPermissionLauncher.launch(intent);
        } else {
            Intent serviceIntent = new Intent(this, NetworkSimulatorVpnService.class);
            startService(serviceIntent);
            isRunning = true;
            updateUI();
            Toast.makeText(this, "VPN弱网模拟已启动", Toast.LENGTH_SHORT).show();
        }
    }

    private void startProxyService() {
        Intent intent = new Intent(this, ProxyServerService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        isRunning = true;
        updateUI();

        String proxyInfo = "代理已启动: 127.0.0.1:" + config.getProxyPort();
        Toast.makeText(this, proxyInfo, Toast.LENGTH_LONG).show();

        copyProxyAddress();
    }

    private void copyProxyAddress() {
        String address = "127.0.0.1:" + config.getProxyPort();
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("代理地址", address);
        clipboard.setPrimaryClip(clip);
        Toast.makeText(this, "代理地址已复制到剪贴板", Toast.LENGTH_SHORT).show();
    }

    private void toggleFloatingWindow() {
        if (isFloatingShowing) {
            stopFloatingWindow();
        } else {
            checkOverlayPermission();
        }
    }

    private void checkOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                overlayPermissionLauncher.launch(intent);
                return;
            }
        }
        startFloatingWindow();
    }

    private void startFloatingWindow() {
        Intent intent = new Intent(this, FloatingWindowService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        isFloatingShowing = true;
        btnFloating.setText("关闭悬浮窗");
        Toast.makeText(this, "悬浮窗已开启", Toast.LENGTH_SHORT).show();
    }

    private void stopFloatingWindow() {
        Intent intent = new Intent(this, FloatingWindowService.class);
        stopService(intent);
        isFloatingShowing = false;
        btnFloating.setText("开启悬浮窗");
        Toast.makeText(this, "悬浮窗已关闭", Toast.LENGTH_SHORT).show();
    }

    private void updateUI() {
        if (isRunning) {
            tvStatus.setText(config.getModeName() + "运行中");
            tvStatus.setTextColor(getResources().getColor(R.color.green));
            btnToggle.setText(R.string.stop_simulate);
            btnToggle.setBackgroundTintList(getResources().getColorStateList(R.color.red));
        } else {
            tvStatus.setText(R.string.status_stopped);
            tvStatus.setTextColor(getResources().getColor(R.color.red));
            btnToggle.setText(R.string.start_simulate);
            btnToggle.setBackgroundTintList(getResources().getColorStateList(R.color.green));
        }
    }

    private void updateConfigSummary() {
        tvConfigSummary.setText(config.getSummary());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadConfig();
    }
}