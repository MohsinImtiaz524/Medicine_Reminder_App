package com.example.medicine_reminder_app.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.example.medicine_reminder_app.database.DatabaseHelper;
import com.example.medicine_reminder_app.helpers.AlarmScheduler;
import com.example.medicine_reminder_app.helpers.NotificationHelper;
import com.example.medicine_reminder_app.models.MedicineHistory;
import com.example.medicine_reminder_app.models.Reminder;
import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.services.AlarmRingtoneService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NotificationActionReceiver extends BroadcastReceiver {
    public static final String ACTION_TAKEN = "com.example.medicine_reminder_app.ACTION_TAKEN";
    public static final String ACTION_SNOOZE = "com.example.medicine_reminder_app.ACTION_SNOOZE";

    @Override public void onReceive(Context context, Intent intent) {
        PendingResult result = goAsync();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            try { handleAction(context, intent); }
            finally { result.finish(); executor.shutdown(); }
        });
    }

    private void handleAction(Context context, Intent intent) {
        long reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1);
        long scheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, -1);
        if (reminderId < 0 || scheduledAt < 0) return;
        DatabaseHelper database = new DatabaseHelper(context);
        MedicineHistory history = database.getHistoryOccurrence(reminderId, scheduledAt);
        if (history == null || "TAKEN".equals(history.getStatus())) return;

        NotificationHelper notifications = new NotificationHelper(context);
        AlarmScheduler scheduler = new AlarmScheduler(context);
        if (ACTION_TAKEN.equals(intent.getAction())) {
            database.markGroupHistoryTaken(reminderId, scheduledAt, System.currentTimeMillis());
            scheduler.cancelSnooze(reminderId, scheduledAt);
            scheduler.cancelMissedCheck(reminderId, scheduledAt);
            notifications.cancelNotification(reminderId, scheduledAt);
            AlarmRingtoneService.stopAlarm(context, reminderId, scheduledAt);
        } else if (ACTION_SNOOZE.equals(intent.getAction())) {
            Reminder reminder = database.getActiveReminder(reminderId);
            Medicine medicine = reminder == null ? null : database.getMedicine(reminder.getMedicineId());
            if (medicine != null && medicine.isActive() && scheduler.scheduleSnooze(reminderId, scheduledAt)) {
                notifications.cancelNotification(reminderId, scheduledAt);
                AlarmRingtoneService.stopAlarm(context, reminderId, scheduledAt);
            }
        }
    }
}
