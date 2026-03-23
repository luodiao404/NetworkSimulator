package com.sake.net;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import androidx.annotation.Nullable;
import com.sake.net.model.NetworkConfig;
import com.sake.net.model.RequestLog;
import com.sake.net.util.RequestLogManager;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class ProxyServerService extends Service {
    private static final String TAG = "ProxyServerService";
    private static final String CHANNEL_ID = "proxy_server_channel";
    private static final int NOTIFICATION_ID = 3;
    private static final int DEFAULT_PORT = 8888;

    private ServerSocket serverSocket;
    private ExecutorService executor;
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private NetworkConfig config;
    private RequestLogManager logManager;
    private int port = DEFAULT_PORT;

    @Override
    public void onCreate() {
        super.onCreate();
        logManager = RequestLogManager.getInstance(this);
        executor = Executors.newCachedThreadPool();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        config = NetworkConfig.load(this);
        if (intent != null && intent.hasExtra("port")) {
            port = intent.getIntExtra("port", DEFAULT_PORT);
        }
        startProxy();
        startForeground(NOTIFICATION_ID, createNotification());
        return START_STICKY;
    }

    private void startProxy() {
        if (isRunning.get()) return;

        executor.execute(() -> {
            try {
                serverSocket = new ServerSocket();
                serverSocket.setReuseAddress(true);
                serverSocket.bind(new InetSocketAddress("0.0.0.0", port));
                isRunning.set(true);
                Log.d(TAG, "Proxy server started on port " + port);

                while (isRunning.get()) {
                    try {
                        Socket clientSocket = serverSocket.accept();
                        executor.execute(() -> handleClient(clientSocket));
                    } catch (IOException e) {
                        if (isRunning.get()) {
                            Log.e(TAG, "Error accepting connection", e);
                        }
                    }
                }
            } catch (IOException e) {
                Log.e(TAG, "Error starting proxy server", e);
            }
        });
    }

    private void handleClient(Socket clientSocket) {
        try {
            InputStream clientIn = clientSocket.getInputStream();
            OutputStream clientOut = clientSocket.getOutputStream();

            byte[] buffer = new byte[8192];
            int bytesRead = clientIn.read(buffer);
            if (bytesRead <= 0) {
                clientSocket.close();
                return;
            }

            String request = new String(buffer, 0, bytesRead);
            String[] lines = request.split("\r\n");
            if (lines.length == 0) {
                clientSocket.close();
                return;
            }

            String requestLine = lines[0];
            String[] parts = requestLine.split(" ");
            if (parts.length < 3) {
                clientSocket.close();
                return;
            }

            String method = parts[0];
            String url = parts[1];

            RequestLog log = new RequestLog();
            log.setMethod(method);
            log.setUrl(url);
            log.setRequestHeaders(request);
            logManager.addLog(log);

            if ("CONNECT".equalsIgnoreCase(method)) {
                handleHttps(clientSocket, clientIn, clientOut, url, log);
            } else {
                handleHttp(clientSocket, clientIn, clientOut, request, url, log);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error handling client", e);
            try {
                clientSocket.close();
            } catch (IOException ignored) {}
        }
    }

    private void handleHttps(Socket clientSocket, InputStream clientIn, OutputStream clientOut, 
                            String target, RequestLog log) throws IOException {
        String[] hostPort = target.split(":");
        String host = hostPort[0];
        int port = hostPort.length > 1 ? Integer.parseInt(hostPort[1]) : 443;

        applyNetworkDelay();

        if (shouldDropPacket()) {
            clientSocket.close();
            return;
        }

        Socket remoteSocket = new Socket(host, port);
        clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes());
        clientOut.flush();

        ExecutorService tunnelExecutor = Executors.newFixedThreadPool(2);
        tunnelExecutor.execute(() -> {
            try {
                tunnel(clientIn, remoteSocket.getOutputStream(), log);
            } catch (IOException e) {
                Log.e(TAG, "Tunnel error", e);
            }
        });
        tunnelExecutor.execute(() -> {
            try {
                tunnel(remoteSocket.getInputStream(), clientOut, log);
            } catch (IOException e) {
                Log.e(TAG, "Tunnel error", e);
            }
        });
    }

    private void handleHttp(Socket clientSocket, InputStream clientIn, OutputStream clientOut, 
                           String request, String url, RequestLog log) throws IOException {
        String[] lines = request.split("\r\n");
        String host = null;
        for (String line : lines) {
            if (line.toLowerCase().startsWith("host:")) {
                host = line.substring(5).trim();
                break;
            }
        }

        if (host == null) {
            clientSocket.close();
            return;
        }

        String[] hostParts = host.split(":");
        String targetHost = hostParts[0];
        int targetPort = hostParts.length > 1 ? Integer.parseInt(hostParts[1]) : 80;

        applyNetworkDelay();

        if (shouldDropPacket()) {
            clientSocket.close();
            return;
        }

        try (Socket remoteSocket = new Socket(targetHost, targetPort)) {
            OutputStream remoteOut = remoteSocket.getOutputStream();
            InputStream remoteIn = remoteSocket.getInputStream();

            remoteOut.write(request.getBytes());
            remoteOut.flush();

            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = remoteIn.read(buffer)) != -1) {
                applyBandwidthLimit(buffer.length);
                clientOut.write(buffer, 0, bytesRead);
                clientOut.flush();
            }
        }

        log.setResponseTime(System.currentTimeMillis());
        logManager.updateLog(log);
    }

    private void tunnel(InputStream in, OutputStream out, RequestLog log) {
        try {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                applyBandwidthLimit(buffer.length);
                out.write(buffer, 0, bytesRead);
                out.flush();
            }
        } catch (IOException e) {
            Log.d(TAG, "Tunnel closed");
        }
    }

    private void applyNetworkDelay() {
        int delay = config.getEffectiveDelay();
        if (delay > 0) {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private boolean shouldDropPacket() {
        if (config.getPacketLossPercent() > 0) {
            return Math.random() * 100 < config.getPacketLossPercent();
        }
        return false;
    }

    private void applyBandwidthLimit(int bytes) {
        if (config.getBandwidthKbps() > 0) {
            try {
                long delayMs = (bytes * 1000L) / (config.getBandwidthKbps() * 1024);
                if (delayMs > 0) {
                    Thread.sleep(delayMs);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public int getPort() {
        return port;
    }

    @Override
    public void onDestroy() {
        isRunning.set(false);
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                Log.e(TAG, "Error closing server socket", e);
            }
        }
        if (executor != null) {
            executor.shutdownNow();
        }
        stopForeground(true);
        super.onDestroy();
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
                    "代理服务器",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("HTTP代理服务器运行中");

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
                .setContentTitle("弱网代理")
                .setContentText("HTTP代理运行在端口 " + port)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
    }
}