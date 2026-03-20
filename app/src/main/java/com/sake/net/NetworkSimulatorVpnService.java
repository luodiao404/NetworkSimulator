package com.sake.net;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import com.sake.net.model.NetworkConfig;
import com.sake.net.model.RequestLog;
import com.sake.net.util.RequestLogManager;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.util.concurrent.atomic.AtomicBoolean;

public class NetworkSimulatorVpnService extends VpnService {
    private static final String TAG = "NetworkSimulatorVPN";
    private static final String CHANNEL_ID = "network_simulator_channel";
    private static final int NOTIFICATION_ID = 1;

    private ParcelFileDescriptor vpnInterface;
    private Thread vpnThread;
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private NetworkConfig config;
    private RequestLogManager logManager;

    @Override
    public void onCreate() {
        super.onCreate();
        logManager = RequestLogManager.getInstance(this);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            config = NetworkConfig.load(this);
            startVpn();
        }
        return START_STICKY;
    }

    private void startVpn() {
        if (isRunning.get()) {
            return;
        }

        startForeground(NOTIFICATION_ID, createNotification());

        Builder builder = new Builder()
                .setSession("NetworkSimulator")
                .addAddress("10.0.0.2", 32)
                .addRoute("0.0.0.0", 0)
                .setMtu(1500);

        vpnInterface = builder.establish();

        if (vpnInterface == null) {
            Log.e(TAG, "Failed to establish VPN interface");
            stopSelf();
            return;
        }

        isRunning.set(true);
        vpnThread = new Thread(this::processVpnPackets, "VPN-Thread");
        vpnThread.start();

        Log.d(TAG, "VPN started with config: " + config.getSummary());
    }

    private void processVpnPackets() {
        FileInputStream in = new FileInputStream(vpnInterface.getFileDescriptor());
        FileOutputStream out = new FileOutputStream(vpnInterface.getFileDescriptor());
        ByteBuffer packet = ByteBuffer.allocate(32767);

        while (isRunning.get()) {
            try {
                int length = in.read(packet.array());
                if (length > 0) {
                    packet.limit(length);

                    // 记录请求
                    recordRequest(packet, length);

                    // 应用弱网模拟
                    applyNetworkSimulation();

                    // 检查是否丢包
                    if (shouldDropPacket()) {
                        Log.d(TAG, "Packet dropped due to packet loss simulation");
                        packet.clear();
                        continue;
                    }

                    // 处理并回写数据包
                    processPacket(packet, out);

                    packet.clear();
                } else {
                    Thread.sleep(100);
                }
            } catch (InterruptedException e) {
                Log.d(TAG, "VPN thread interrupted");
                break;
            } catch (IOException e) {
                Log.e(TAG, "Error processing VPN packet", e);
                break;
            }
        }

        stopVpn();
    }

    private void recordRequest(ByteBuffer packet, int length) {
        try {
            // 解析IP包头获取基本信息
            packet.position(0);
            int version = (packet.get() >> 4) & 0xF;
            
            if (version == 4) {
                packet.position(9);
                int protocol = packet.get() & 0xFF;
                
                packet.position(12);
                byte[] srcIp = new byte[4];
                packet.get(srcIp);
                byte[] dstIp = new byte[4];
                packet.get(dstIp);

                String srcAddr = formatIpAddress(srcIp);
                String dstAddr = formatIpAddress(dstIp);

                RequestLog log = new RequestLog();
                log.setMethod("PROTOCOL:" + protocol);
                log.setUrl(srcAddr + " -> " + dstAddr);
                log.setRequestHeaders("Packet size: " + length + " bytes\nProtocol: " + getProtocolName(protocol));

                logManager.addLog(log);

                Log.d(TAG, "Recorded packet: " + srcAddr + " -> " + dstAddr + " (" + length + " bytes)");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error recording request", e);
        }
    }

    private String formatIpAddress(byte[] ip) {
        return (ip[0] & 0xFF) + "." + (ip[1] & 0xFF) + "." + (ip[2] & 0xFF) + "." + (ip[3] & 0xFF);
    }

    private String getProtocolName(int protocol) {
        switch (protocol) {
            case 6: return "TCP";
            case 17: return "UDP";
            case 1: return "ICMP";
            default: return "Unknown(" + protocol + ")";
        }
    }

    private void applyNetworkSimulation() throws InterruptedException {
        int delay = config.getEffectiveDelay();
        if (delay > 0) {
            Thread.sleep(delay);
        }
    }

    private boolean shouldDropPacket() {
        if (config.getPacketLossPercent() > 0) {
            return Math.random() * 100 < config.getPacketLossPercent();
        }
        return false;
    }

    private void processPacket(ByteBuffer packet, FileOutputStream out) throws IOException {
        // 带宽限制
        if (config.getBandwidthKbps() > 0) {
            try {
                int packetSize = packet.remaining();
                long delayMs = (packetSize * 1000L) / (config.getBandwidthKbps() * 1024);
                if (delayMs > 0) {
                    Thread.sleep(delayMs);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        // 回写数据包
        out.write(packet.array(), 0, packet.limit());
        out.flush();
    }

    private void stopVpn() {
        isRunning.set(false);

        if (vpnInterface != null) {
            try {
                vpnInterface.close();
            } catch (IOException e) {
                Log.e(TAG, "Error closing VPN interface", e);
            }
            vpnInterface = null;
        }

        stopForeground(true);
        stopSelf();
        Log.d(TAG, "VPN stopped");
    }

    @Override
    public void onDestroy() {
        stopVpn();
        super.onDestroy();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "网络模拟器",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("网络环境模拟服务运行中");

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
                .setContentTitle("网络模拟器")
                .setContentText("弱网模拟服务运行中")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
    }
}