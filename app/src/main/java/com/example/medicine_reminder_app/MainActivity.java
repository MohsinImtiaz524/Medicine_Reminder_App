package com.example.medicine_reminder_app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ProgressBar;
import android.provider.OpenableColumns;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.medicine_reminder_app.adapters.MedicineAdapter;
import com.example.medicine_reminder_app.database.DatabaseHelper;
import com.example.medicine_reminder_app.helpers.AlarmScheduler;
import com.example.medicine_reminder_app.helpers.AlarmSoundPreferences;
import com.example.medicine_reminder_app.helpers.NotificationHelper;
import com.example.medicine_reminder_app.models.Medicine;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends BaseActivity implements MedicineAdapter.MedicineActionListener {
    private DatabaseHelper databaseHelper;
    private MedicineAdapter adapter;
    private View emptyState;
    private TextView reminderAccessStatus;
    private android.widget.Button reminderAccessButton;
    private AlarmScheduler alarmScheduler;
    private NotificationHelper notificationHelper;
    private TextView todayProgressText;
    private ProgressBar todayProgressBar;
    private TextView selectedSoundText;
    private AlarmSoundPreferences soundPreferences;
    private Uri pendingSoundUri;
    private String pendingSoundName;
    private MediaPlayer previewPlayer;
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        applyInsets(); setupBottomNavigation(NAV_HOME);
        databaseHelper = new DatabaseHelper(getApplicationContext());
        alarmScheduler = new AlarmScheduler(getApplicationContext());
        notificationHelper = new NotificationHelper(getApplicationContext());
        soundPreferences = new AlarmSoundPreferences(getApplicationContext());
        notificationHelper.createNotificationChannel();
        ((TextView) findViewById(R.id.textCurrentDate)).setText(
                new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(new Date()));
        emptyState = findViewById(R.id.emptyState);
        todayProgressText = findViewById(R.id.textTodayProgress);
        todayProgressBar = findViewById(R.id.todayProgressBar);
        findViewById(R.id.buttonSettings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        adapter = new MedicineAdapter(this);
        RecyclerView recyclerView = findViewById(R.id.medicineRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
        findViewById(R.id.buttonAddMedicine).setOnClickListener(view -> startActivity(new Intent(this, AddMedicineActivity.class)));
    }

    @Override protected void onResume() {
        super.onResume();
        if (databaseHelper != null) {
            loadMedicines();

            if (alarmScheduler.canScheduleExactAlarms()) scheduleAllMedicines();
        }
    }

    private void scheduleAllMedicines() {
        databaseExecutor.execute(() -> {
            try {
                for (Medicine medicine : databaseHelper.getActiveScheduleLeaders()) alarmScheduler.scheduleMedicine(medicine);
            } catch (RuntimeException ignored) { }
        });
    }

    private void loadMedicines() {
        databaseExecutor.execute(() -> {
            try {
                List<Medicine> medicines = databaseHelper.getActiveMedicines();
                List<Medicine> groupDisplays = databaseHelper.getActiveGroupDisplays();

                // NEW: Retrieve individual medicines for grouped cards
                Map<Long, List<Medicine>> medicineGroups = new HashMap<>();

                for (Medicine group : groupDisplays) {
                    medicineGroups.put(
                            group.getGroupId(),
                            databaseHelper.getMedicineGroup(group.getGroupId())
                    );
                }

                databaseHelper.markExpiredPendingAsMissed(
                        System.currentTimeMillis() - 60 * 60 * 1000L
                );

                LocalDate today = LocalDate.now();

                long dayStart = today.atStartOfDay(ZoneId.systemDefault())
                        .toInstant().toEpochMilli();

                long dayEnd = today.plusDays(1)
                        .atStartOfDay(ZoneId.systemDefault())
                        .toInstant().toEpochMilli();

                int total = countScheduledOccurrences(medicines, today);
                int recorded = databaseHelper.getHistoryBetween(dayStart, dayEnd).size();

                total = Math.max(total, recorded);

                int taken = databaseHelper.countTakenHistoryBetween(dayStart, dayEnd);
                int finalTotal = total;

                runOnUiThread(() -> {

                    // UPDATED: Pass grouped medicine information
                    adapter.setMedicines(groupDisplays, medicineGroups);

                    emptyState.setVisibility(
                            groupDisplays.isEmpty() ? View.VISIBLE : View.GONE
                    );

                    todayProgressText.setText(
                            getString(R.string.progress_count, taken, finalTotal)
                    );

                    todayProgressBar.setMax(Math.max(finalTotal, 1));
                    todayProgressBar.setProgress(Math.min(taken, finalTotal));
                });

            } catch (RuntimeException error) {
                runOnUiThread(() -> Toast.makeText(
                        this,
                        R.string.load_failed,
                        Toast.LENGTH_LONG
                ).show());
            }
        });
    }

    private int countScheduledOccurrences(List<Medicine> medicines, LocalDate date) {
        int total = 0;
        for (Medicine medicine : medicines) {
            LocalDate start = LocalDate.parse(medicine.getStartDate());
            LocalDate end = medicine.getEndDate() == null ? null : LocalDate.parse(medicine.getEndDate());
            boolean inRange = !date.isBefore(start) && (end == null || !date.isAfter(end));
            boolean occursToday = inRange && ("DAILY".equals(medicine.getFrequency()) || date.equals(start));
            if (occursToday) total += medicine.getReminders().size();
        }
        return total;
    }

    @Override public void onEdit(Medicine medicine) {
        Intent intent = new Intent(this, AddMedicineActivity.class);
        intent.putExtra(AddMedicineActivity.EXTRA_GROUP_ID, medicine.getGroupId());
        startActivity(intent);
    }

    @Override public void onDelete(Medicine medicine) {
        new AlertDialog.Builder(this).setTitle(R.string.delete_title)
                .setMessage(getString(R.string.delete_message, medicine.getName()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.deactivate, (dialog, which) -> deactivateMedicine(medicine.getGroupId())).show();
    }

    private void deactivateMedicine(long groupId) {
        databaseExecutor.execute(() -> {
            try {
                List<Medicine> medicines = databaseHelper.getMedicineGroup(groupId);
                boolean deleted = databaseHelper.deactivateMedicineGroup(groupId);
                if (deleted) for (Medicine medicine : medicines) alarmScheduler.cancelMedicine(medicine);
                runOnUiThread(() -> {
                    if (deleted) { Toast.makeText(this, R.string.medicine_deactivated, Toast.LENGTH_SHORT).show(); loadMedicines(); }
                    else Toast.makeText(this, R.string.load_failed, Toast.LENGTH_LONG).show();
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> Toast.makeText(this, R.string.load_failed, Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override protected void onDestroy() {

        databaseExecutor.shutdown();
        super.onDestroy();
    }
}
