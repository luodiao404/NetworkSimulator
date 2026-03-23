package com.sake.net.model;

import android.content.Context;
import android.content.SharedPreferences;

public class NetworkConfig {
    public static final int MODE_VPN = 0;
    public static final int MODE_PROXY = 1;

    private static final String PREF_NAME = "network_config";
    private static final String KEY_DELAY = "delay";
    private static final String KEY_JITTER = "jitter";
    private static final String KEY_PACKET_LOSS = "packet_loss";
    private static final String KEY_BANDWIDTH = "bandwidth";
    private static final String KEY_MODE = "mode";
    private static final String KEY_PROXY_PORT = "proxy_port";

    private int delayMs;
    private int jitterMs;
    private int packetLossPercent;
    private int bandwidthKbps;
    private int mode;
    private int proxyPort;

    public NetworkConfig() {
        this.delayMs = 0;
        this.jitterMs = 0;
        this.packetLossPercent = 0;
        this.bandwidthKbps = 0;
        this.mode = MODE_VPN;
        this.proxyPort = 8888;
    }

    public NetworkConfig(int delayMs, int jitterMs, int packetLossPercent, int bandwidthKbps) {
        this.delayMs = delayMs;
        this.jitterMs = jitterMs;
        this.packetLossPercent = packetLossPercent;
        this.bandwidthKbps = bandwidthKbps;
        this.mode = MODE_VPN;
        this.proxyPort = 8888;
    }

    public int getDelayMs() {
        return delayMs;
    }

    public void setDelayMs(int delayMs) {
        this.delayMs = delayMs;
    }

    public int getJitterMs() {
        return jitterMs;
    }

    public void setJitterMs(int jitterMs) {
        this.jitterMs = jitterMs;
    }

    public int getPacketLossPercent() {
        return packetLossPercent;
    }

    public void setPacketLossPercent(int packetLossPercent) {
        this.packetLossPercent = packetLossPercent;
    }

    public int getBandwidthKbps() {
        return bandwidthKbps;
    }

    public void setBandwidthKbps(int bandwidthKbps) {
        this.bandwidthKbps = bandwidthKbps;
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int mode) {
        this.mode = mode;
    }

    public int getProxyPort() {
        return proxyPort;
    }

    public void setProxyPort(int proxyPort) {
        this.proxyPort = proxyPort;
    }

    public boolean isVpnMode() {
        return mode == MODE_VPN;
    }

    public boolean isProxyMode() {
        return mode == MODE_PROXY;
    }

    public int getEffectiveDelay() {
        if (jitterMs > 0) {
            return delayMs + (int) (Math.random() * jitterMs);
        }
        return delayMs;
    }

    public void save(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit()
                .putInt(KEY_DELAY, delayMs)
                .putInt(KEY_JITTER, jitterMs)
                .putInt(KEY_PACKET_LOSS, packetLossPercent)
                .putInt(KEY_BANDWIDTH, bandwidthKbps)
                .putInt(KEY_MODE, mode)
                .putInt(KEY_PROXY_PORT, proxyPort)
                .apply();
    }

    public static NetworkConfig load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        NetworkConfig config = new NetworkConfig(
                prefs.getInt(KEY_DELAY, 0),
                prefs.getInt(KEY_JITTER, 0),
                prefs.getInt(KEY_PACKET_LOSS, 0),
                prefs.getInt(KEY_BANDWIDTH, 0)
        );
        config.setMode(prefs.getInt(KEY_MODE, MODE_VPN));
        config.setProxyPort(prefs.getInt(KEY_PROXY_PORT, 8888));
        return config;
    }

    public String getModeName() {
        return mode == MODE_VPN ? "VPN模式" : "代理模式";
    }

    public String getSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("模式: ").append(getModeName());
        sb.append("\n延迟: ").append(delayMs).append("ms");
        sb.append(" | 抖动: ").append(jitterMs).append("ms");
        sb.append(" | 丢包: ").append(packetLossPercent).append("%");
        sb.append(" | 带宽: ").append(bandwidthKbps > 0 ? bandwidthKbps + "KB/s" : "无限制");
        if (isProxyMode()) {
            sb.append("\n代理端口: ").append(proxyPort);
        }
        return sb.toString();
    }
}