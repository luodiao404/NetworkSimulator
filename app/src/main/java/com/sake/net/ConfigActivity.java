package com.sake.net;

import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.sake.net.model.NetworkConfig;

public class ConfigActivity extends AppCompatActivity {
    private static final int DELAY_FACTOR = 5;
    private static final int JITTER_FACTOR = 5;
    private static final int BANDWIDTH_FACTOR = 50;

    private SeekBar seekbarDelay;
    private SeekBar seekbarJitter;
    private SeekBar seekbarPacketLoss;
    private SeekBar seekbarBandwidth;

    private TextView tvDelayValue;
    private TextView tvJitterValue;
    private TextView tvPacketLossValue;
    private TextView tvBandwidthValue;

    private Button btnSave;
    private Button btnReset;
    private Button btn2g;
    private Button btn3g;
    private Button btn4g;

    private NetworkConfig config;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_config);

        initViews();
        loadConfig();
        setupListeners();
    }

    private void initViews() {
        seekbarDelay = findViewById(R.id.seekbar_delay);
        seekbarJitter = findViewById(R.id.seekbar_jitter);
        seekbarPacketLoss = findViewById(R.id.seekbar_packet_loss);
        seekbarBandwidth = findViewById(R.id.seekbar_bandwidth);

        tvDelayValue = findViewById(R.id.tv_delay_value);
        tvJitterValue = findViewById(R.id.tv_jitter_value);
        tvPacketLossValue = findViewById(R.id.tv_packet_loss_value);
        tvBandwidthValue = findViewById(R.id.tv_bandwidth_value);

        btnSave = findViewById(R.id.btn_save);
        btnReset = findViewById(R.id.btn_reset);
        btn2g = findViewById(R.id.btn_2g);
        btn3g = findViewById(R.id.btn_3g);
        btn4g = findViewById(R.id.btn_4g);
    }

    private void loadConfig() {
        config = NetworkConfig.load(this);

        seekbarDelay.setProgress(config.getDelayMs() / DELAY_FACTOR);
        seekbarJitter.setProgress(config.getJitterMs() / JITTER_FACTOR);
        seekbarPacketLoss.setProgress(config.getPacketLossPercent());
        seekbarBandwidth.setProgress(config.getBandwidthKbps() / BANDWIDTH_FACTOR);

        updateValueLabels();
    }

    private void setupListeners() {
        seekbarDelay.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvDelayValue.setText((progress * DELAY_FACTOR) + " ms");
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekbarJitter.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvJitterValue.setText((progress * JITTER_FACTOR) + " ms");
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekbarPacketLoss.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvPacketLossValue.setText(progress + " %");
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekbarBandwidth.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (progress == 0) {
                    tvBandwidthValue.setText("无限制");
                } else {
                    tvBandwidthValue.setText((progress * BANDWIDTH_FACTOR) + " KB/s");
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnSave.setOnClickListener(v -> saveConfig());
        btnReset.setOnClickListener(v -> resetConfig());
        btn2g.setOnClickListener(v -> applyPreset("2G"));
        btn3g.setOnClickListener(v -> applyPreset("3G"));
        btn4g.setOnClickListener(v -> applyPreset("4G"));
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

        seekbarDelay.setProgress(delay / DELAY_FACTOR);
        seekbarJitter.setProgress(jitter / JITTER_FACTOR);
        seekbarPacketLoss.setProgress(packetLoss);
        seekbarBandwidth.setProgress(bandwidth / BANDWIDTH_FACTOR);

        config.setDelayMs(delay);
        config.setJitterMs(jitter);
        config.setPacketLossPercent(packetLoss);
        config.setBandwidthKbps(bandwidth);

        updateValueLabels();
        Toast.makeText(this, "已切换到 " + type + " 预设", Toast.LENGTH_SHORT).show();
    }

    private void updateValueLabels() {
        tvDelayValue.setText(config.getDelayMs() + " ms");
        tvJitterValue.setText(config.getJitterMs() + " ms");
        tvPacketLossValue.setText(config.getPacketLossPercent() + " %");
        tvBandwidthValue.setText(config.getBandwidthKbps() > 0 ? config.getBandwidthKbps() + " KB/s" : "无限制");
    }

    private void saveConfig() {
        config.setDelayMs(seekbarDelay.getProgress() * DELAY_FACTOR);
        config.setJitterMs(seekbarJitter.getProgress() * JITTER_FACTOR);
        config.setPacketLossPercent(seekbarPacketLoss.getProgress());
        config.setBandwidthKbps(seekbarBandwidth.getProgress() * BANDWIDTH_FACTOR);

        config.save(this);
        Toast.makeText(this, "配置已保存", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void resetConfig() {
        seekbarDelay.setProgress(0);
        seekbarJitter.setProgress(0);
        seekbarPacketLoss.setProgress(0);
        seekbarBandwidth.setProgress(0);

        config = new NetworkConfig();
        config.save(this);

        updateValueLabels();
        Toast.makeText(this, "配置已重置", Toast.LENGTH_SHORT).show();
    }
}