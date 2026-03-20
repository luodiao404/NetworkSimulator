package com.sake.net;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.sake.net.model.RequestLog;
import com.sake.net.util.RequestLogManager;
import java.util.ArrayList;
import java.util.List;

public class RequestLogActivity extends AppCompatActivity implements RequestLogManager.LogUpdateListener {
    private RecyclerView rvLogs;
    private TextView tvEmpty;
    private Button btnClear;
    private RequestLogAdapter adapter;
    private RequestLogManager logManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_request_log);

        logManager = RequestLogManager.getInstance(this);
        logManager.addListener(this);

        rvLogs = findViewById(R.id.rv_logs);
        tvEmpty = findViewById(R.id.tv_empty);
        btnClear = findViewById(R.id.btn_clear);

        rvLogs.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RequestLogAdapter(logManager.getLogs());
        rvLogs.setAdapter(adapter);

        updateEmptyState();

        btnClear.setOnClickListener(v -> {
            logManager.clearLogs();
            adapter.updateLogs(new ArrayList<>());
            updateEmptyState();
        });
    }

    private void updateEmptyState() {
        if (adapter.getItemCount() == 0) {
            tvEmpty.setVisibility(View.VISIBLE);
            rvLogs.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            rvLogs.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onLogAdded(RequestLog log) {
        runOnUiThread(() -> {
            adapter.addLog(log);
            updateEmptyState();
        });
    }

    @Override
    public void onLogsCleared() {
        runOnUiThread(() -> {
            adapter.updateLogs(new ArrayList<>());
            updateEmptyState();
        });
    }

    @Override
    protected void onDestroy() {
        logManager.removeListener(this);
        super.onDestroy();
    }

    private static class RequestLogAdapter extends RecyclerView.Adapter<RequestLogAdapter.ViewHolder> {
        private List<RequestLog> logs;

        public RequestLogAdapter(List<RequestLog> logs) {
            this.logs = logs != null ? logs : new ArrayList<>();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_request_log, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            RequestLog log = logs.get(position);
            holder.tvMethod.setText(log.getMethod());
            holder.tvUrl.setText(log.getUrl());
            holder.tvTimestamp.setText(log.getFormattedTime());
            holder.tvStatusCode.setText(log.getStatusText());
            holder.tvResponseTime.setText("耗时: " + log.getDuration() + "ms");
        }

        @Override
        public int getItemCount() {
            return logs.size();
        }

        public void updateLogs(List<RequestLog> newLogs) {
            this.logs = newLogs;
            notifyDataSetChanged();
        }

        public void addLog(RequestLog log) {
            logs.add(0, log);
            notifyItemInserted(0);
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvMethod;
            TextView tvUrl;
            TextView tvTimestamp;
            TextView tvStatusCode;
            TextView tvResponseTime;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvMethod = itemView.findViewById(R.id.tv_method);
                tvUrl = itemView.findViewById(R.id.tv_url);
                tvTimestamp = itemView.findViewById(R.id.tv_timestamp);
                tvStatusCode = itemView.findViewById(R.id.tv_status_code);
                tvResponseTime = itemView.findViewById(R.id.tv_response_time);
            }
        }
    }
}