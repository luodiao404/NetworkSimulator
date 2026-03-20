package com.sake.net.util;

import android.content.Context;
import android.content.SharedPreferences;
import com.sake.net.model.RequestLog;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class RequestLogManager {
    private static final String PREF_NAME = "request_logs";
    private static final String KEY_LOGS = "logs";
    private static final int MAX_LOGS = 500;

    private static RequestLogManager instance;
    private List<RequestLog> logs;
    private SharedPreferences prefs;
    private Gson gson;
    private List<LogUpdateListener> listeners;

    public interface LogUpdateListener {
        void onLogAdded(RequestLog log);
        void onLogsCleared();
    }

    private RequestLogManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        gson = new Gson();
        listeners = new ArrayList<>();
        loadLogs();
    }

    public static synchronized RequestLogManager getInstance(Context context) {
        if (instance == null) {
            instance = new RequestLogManager(context.getApplicationContext());
        }
        return instance;
    }

    private void loadLogs() {
        String json = prefs.getString(KEY_LOGS, "[]");
        Type type = new TypeToken<List<RequestLog>>(){}.getType();
        logs = gson.fromJson(json, type);
        if (logs == null) {
            logs = new ArrayList<>();
        }
    }

    private void saveLogs() {
        String json = gson.toJson(logs);
        prefs.edit().putString(KEY_LOGS, json).apply();
    }

    public void addLog(RequestLog log) {
        logs.add(0, log);
        if (logs.size() > MAX_LOGS) {
            logs = logs.subList(0, MAX_LOGS);
        }
        saveLogs();
        notifyLogAdded(log);
    }

    public void updateLog(RequestLog log) {
        for (int i = 0; i < logs.size(); i++) {
            if (logs.get(i).getId().equals(log.getId())) {
                logs.set(i, log);
                break;
            }
        }
        saveLogs();
    }

    public List<RequestLog> getLogs() {
        return new ArrayList<>(logs);
    }

    public void clearLogs() {
        logs.clear();
        saveLogs();
        notifyLogsCleared();
    }

    public void addListener(LogUpdateListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(LogUpdateListener listener) {
        listeners.remove(listener);
    }

    private void notifyLogAdded(RequestLog log) {
        for (LogUpdateListener listener : listeners) {
            listener.onLogAdded(log);
        }
    }

    private void notifyLogsCleared() {
        for (LogUpdateListener listener : listeners) {
            listener.onLogsCleared();
        }
    }
}