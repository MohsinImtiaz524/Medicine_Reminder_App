package com.example.medicine_reminder_app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.medicine_reminder_app.R;
import com.example.medicine_reminder_app.models.MedicineHistory;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder> {
    private final List<MedicineHistory> records = new ArrayList<>();
    public void setRecords(List<MedicineHistory> items) { records.clear(); records.addAll(items); notifyDataSetChanged(); }
    @NonNull @Override public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new HistoryViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false));
    }
    @Override public void onBindViewHolder(@NonNull HistoryViewHolder holder, int position) { holder.bind(records.get(position)); }
    @Override public int getItemCount() { return records.size(); }

    static class HistoryViewHolder extends RecyclerView.ViewHolder {
        private final TextView name, dosage, scheduled, status, confirmed;
        HistoryViewHolder(View view) {
            super(view); name = view.findViewById(R.id.historyMedicineName); dosage = view.findViewById(R.id.historyDosage);
            scheduled = view.findViewById(R.id.historyScheduledTime); status = view.findViewById(R.id.historyStatus);
            confirmed = view.findViewById(R.id.historyConfirmedTime);
        }
        void bind(MedicineHistory record) {
            name.setText(record.getMedicineName()); dosage.setText(record.getDosage());
            String scheduledTime = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(record.getScheduledAt()));
            scheduled.setText(itemView.getContext().getString(R.string.scheduled_at, scheduledTime));
            status.setText(statusLabel(record.getStatus()));
            if ("TAKEN".equals(record.getStatus())) {
                status.setTextColor(itemView.getContext().getColor(R.color.success)); status.setBackgroundResource(R.drawable.bg_status_success);
            } else if ("MISSED".equals(record.getStatus())) {
                status.setTextColor(itemView.getContext().getColor(R.color.error)); status.setBackgroundResource(R.drawable.bg_status_error);
            } else {
                status.setTextColor(itemView.getContext().getColor(R.color.warning)); status.setBackgroundResource(R.drawable.bg_status_warning);
            }
            if (record.getTakenAt() != null) {
                String takenTime = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(record.getTakenAt()));
                confirmed.setText(itemView.getContext().getString(R.string.confirmed_at, takenTime)); confirmed.setVisibility(View.VISIBLE);
            } else confirmed.setVisibility(View.GONE);
        }
        private int statusLabel(String value) {
            if ("TAKEN".equals(value)) return R.string.status_taken;
            if ("MISSED".equals(value)) return R.string.status_missed;
            return R.string.status_pending;
        }
    }
}
