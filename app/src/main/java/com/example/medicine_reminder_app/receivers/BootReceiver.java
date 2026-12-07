package com.example.medicine_reminder_app.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.example.medicine_reminder_app.database.DatabaseHelper;
import com.example.medicine_reminder_app.helpers.AlarmScheduler;
import com.example.medicine_reminder_app.helpers.NotificationHelper;
import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.models.MedicineHistory;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.HashSet;
import java.util.Set;

public class BootReceiver extends BroadcastReceiver {
    private static final long CONFIRMATION_GRACE_MILLIS = 60 * 60 * 1000L;

    @Override public void onReceive(Context context, Intent intent) {
        PendingResult result = goAsync();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            try { reconcileReminders(context); }
            finally { result.finish(); executor.shutdown(); }
        });
    }

    private void reconcileReminders(Context context) {
        DatabaseHelper database = new DatabaseHelper(context);
        database.markExpiredPendingAsMissed(System.currentTimeMillis() - CONFIRMATION_GRACE_MILLIS);
        new NotificationHelper(context).createNotificationChannel();
        AlarmScheduler scheduler = new AlarmScheduler(context);
        if (!scheduler.canScheduleExactAlarms()) return;
        Set<String> restoredOccurrences = new HashSet<>();
        for (MedicineHistory history : database.getPendingHistory()) {
            long groupId = database.getGroupIdForReminder(history.getReminderId());
            String key = groupId + ":" + history.getScheduledAt();
            if (restoredOccurrences.add(key)) scheduler.scheduleMissedCheck(history.getReminderId(), history.getScheduledAt());
        }
        for (Medicine medicine : database.getActiveScheduleLeaders()) scheduler.scheduleMedicine(medicine);
    }
}
