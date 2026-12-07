package com.example.medicine_reminder_app;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.medicine_reminder_app.database.DatabaseHelper;
import com.example.medicine_reminder_app.helpers.AlarmScheduler;
import com.example.medicine_reminder_app.helpers.NotificationHelper;
import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.models.MedicineHistory;
import com.example.medicine_reminder_app.models.Reminder;
import com.example.medicine_reminder_app.services.AlarmRingtoneService;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AlarmActivity extends AppCompatActivity {
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    private long reminderId;
    private long scheduledAt;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setShowWhenLocked(true); setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_alarm);
        showOccurrence(getIntent());
        findViewById(R.id.buttonAlarmTaken).setOnClickListener(view -> markTaken());
        findViewById(R.id.buttonAlarmSnooze).setOnClickListener(view -> snooze());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent); showOccurrence(intent); setButtonsEnabled(true);
    }

    private void showOccurrence(Intent intent) {
        reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1);
        scheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, -1);
        ((TextView) findViewById(R.id.alarmMedicineName)).setText(
                intent.getStringExtra(AlarmRingtoneService.EXTRA_MEDICINE_NAME));
        ((TextView) findViewById(R.id.alarmDosage)).setText(
                intent.getStringExtra(AlarmRingtoneService.EXTRA_DOSAGE));
        ((TextView) findViewById(R.id.alarmScheduledTime)).setText(getString(R.string.alarm_scheduled_for,
                DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(scheduledAt))));
    }

    public static Intent createIntent(Context context, String name, String dosage,
                                      long reminderId, long scheduledAt) {
        Intent intent = new Intent(context, AlarmActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.setData(android.net.Uri.parse("medicine-reminder://screen/" + reminderId + "/" + scheduledAt));
        intent.putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId);
        intent.putExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, scheduledAt);
        intent.putExtra(AlarmRingtoneService.EXTRA_MEDICINE_NAME, name);
        intent.putExtra(AlarmRingtoneService.EXTRA_DOSAGE, dosage);
        return intent;
    }

    public static void openIfPermitted(Context context, String name, String dosage,
                                       long reminderId, long scheduledAt) {
        try { context.startActivity(createIntent(context, name, dosage, reminderId, scheduledAt)); }
        catch (RuntimeException ignored) { }
    }

    private void markTaken() {
        setButtonsEnabled(false);
        databaseExecutor.execute(() -> {
            DatabaseHelper database = new DatabaseHelper(this);
            boolean updated = database.markGroupHistoryTaken(reminderId, scheduledAt, System.currentTimeMillis());
            AlarmScheduler scheduler = new AlarmScheduler(this);
            scheduler.cancelSnooze(reminderId, scheduledAt); scheduler.cancelMissedCheck(reminderId, scheduledAt);
            finishAlarm();
            runOnUiThread(() -> {
                Toast.makeText(this, updated ? R.string.dose_marked_taken : R.string.dose_already_handled, Toast.LENGTH_SHORT).show();
                finishAndRemoveTask();
            });
        });
    }

    private void snooze() {
        setButtonsEnabled(false);
        databaseExecutor.execute(() -> {
            DatabaseHelper database = new DatabaseHelper(this);
            MedicineHistory history = database.getHistoryOccurrence(reminderId, scheduledAt);
            Reminder reminder = database.getActiveReminder(reminderId);
            Medicine medicine = reminder == null ? null : database.getMedicine(reminder.getMedicineId());
            AlarmScheduler scheduler = new AlarmScheduler(this);
            boolean scheduled = history != null && !"TAKEN".equals(history.getStatus()) &&
                    medicine != null && medicine.isActive() && scheduler.scheduleSnooze(reminderId, scheduledAt);
            if (scheduled) finishAlarm();
            runOnUiThread(() -> {
                if (scheduled) { Toast.makeText(this, R.string.alarm_snoozed, Toast.LENGTH_SHORT).show(); finishAndRemoveTask(); }
                else { setButtonsEnabled(true); Toast.makeText(this, R.string.snooze_failed, Toast.LENGTH_LONG).show(); }
            });
        });
    }

    private void finishAlarm() {
        new NotificationHelper(this).cancelNotification(reminderId, scheduledAt);
        AlarmRingtoneService.stopAlarm(this, reminderId, scheduledAt);
    }

    private void setButtonsEnabled(boolean enabled) {
        runOnUiThread(() -> { findViewById(R.id.buttonAlarmTaken).setEnabled(enabled); findViewById(R.id.buttonAlarmSnooze).setEnabled(enabled); });
    }

    @Override protected void onDestroy() { databaseExecutor.shutdown(); super.onDestroy(); }
}
