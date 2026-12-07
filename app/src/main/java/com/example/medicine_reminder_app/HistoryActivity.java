package com.example.medicine_reminder_app;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.medicine_reminder_app.adapters.HistoryAdapter;
import com.example.medicine_reminder_app.database.DatabaseHelper;
import com.example.medicine_reminder_app.models.MedicineHistory;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HistoryActivity extends BaseActivity {
    private static final long GRACE_MILLIS = 60 * 60 * 1000L;
    private final Calendar selectedDate = Calendar.getInstance();
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    private Button dateButton;
    private View emptyState;
    private HistoryAdapter adapter;
    private DatabaseHelper databaseHelper;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history); applyInsets(); setupBottomNavigation(NAV_HISTORY);
        databaseHelper = new DatabaseHelper(getApplicationContext());
        dateButton = findViewById(R.id.buttonHistoryDate); emptyState = findViewById(R.id.historyEmptyState);
        adapter = new HistoryAdapter();
        RecyclerView recyclerView = findViewById(R.id.historyRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this)); recyclerView.setAdapter(adapter);
        updateDate();
        dateButton.setOnClickListener(view -> showDatePicker());
        findViewById(R.id.buttonPreviousDate).setOnClickListener(view -> changeDay(-1));
        findViewById(R.id.buttonNextDate).setOnClickListener(view -> changeDay(1));
    }

    @Override protected void onResume() { super.onResume(); if (databaseHelper != null) loadHistory(); }

    private void changeDay(int amount) { selectedDate.add(Calendar.DAY_OF_MONTH, amount); updateDate(); loadHistory(); }
    private void showDatePicker() {
        new DatePickerDialog(this, (picker, year, month, day) -> {
            selectedDate.set(year, month, day); updateDate(); loadHistory();
        }, selectedDate.get(Calendar.YEAR), selectedDate.get(Calendar.MONTH), selectedDate.get(Calendar.DAY_OF_MONTH)).show();
    }
    private void updateDate() { dateButton.setText(DateFormat.getDateInstance(DateFormat.FULL).format(selectedDate.getTime())); }

    private void loadHistory() {
        Calendar start = (Calendar) selectedDate.clone();
        start.set(Calendar.HOUR_OF_DAY, 0); start.set(Calendar.MINUTE, 0); start.set(Calendar.SECOND, 0); start.set(Calendar.MILLISECOND, 0);
        Calendar end = (Calendar) start.clone(); end.add(Calendar.DAY_OF_MONTH, 1);
        long startMillis = start.getTimeInMillis(), endMillis = end.getTimeInMillis();
        databaseExecutor.execute(() -> {
            try {
                databaseHelper.markExpiredPendingAsMissed(System.currentTimeMillis() - GRACE_MILLIS);
                List<MedicineHistory> records = databaseHelper.getHistoryBetween(startMillis, endMillis);
                runOnUiThread(() -> { adapter.setRecords(records); emptyState.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE); });
            } catch (RuntimeException error) {
                runOnUiThread(() -> Toast.makeText(this, R.string.history_load_failed, Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override protected void onDestroy() { databaseExecutor.shutdown(); super.onDestroy(); }
}
