package com.example.medicine_reminder_app.receivers;

import com.example.medicine_reminder_app.AlarmActivity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.example.medicine_reminder_app.database.DatabaseHelper;
import com.example.medicine_reminder_app.helpers.AlarmScheduler;
import com.example.medicine_reminder_app.helpers.NotificationHelper;
import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.models.MedicineHistory;
import com.example.medicine_reminder_app.models.Reminder;
import com.example.medicine_reminder_app.services.AlarmRingtoneService;
import java.util.List;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        // Keep delivery on the receiver callback. Alarm broadcasts receive a temporary
        // background-start allowance which may be lost after handing work to an executor.
        if (AlarmScheduler.ACTION_MEDICINE_ALARM.equals(intent.getAction()))
            deliverReminder(context, intent);
        else if (AlarmScheduler.ACTION_SNOOZE_ALARM.equals(intent.getAction()))
            deliverSnooze(context, intent);
        else if (AlarmScheduler.ACTION_MISSED_CHECK.equals(intent.getAction()))
            markMissed(context, intent);
    }

    private void deliverReminder(Context context, Intent intent) {
        long reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1);
        long scheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, -1);
        if (reminderId < 0 || scheduledAt < 0) return;
        DatabaseHelper database = new DatabaseHelper(context);
        Reminder reminder = database.getActiveReminder(reminderId);
        if (reminder == null) return;
        Medicine medicine = database.getMedicine(reminder.getMedicineId());
        if (medicine == null || !medicine.isActive()) return;
        AlarmScheduler scheduler = new AlarmScheduler(context);
        if (!scheduler.isOccurrenceConfigurationValid(medicine, reminder, scheduledAt)) return;
        scheduler.scheduleNextDaily(medicine, reminder, scheduledAt);
        if (!scheduler.isOccurrenceValid(medicine, reminder, scheduledAt)) return;
        if (!database.createPendingHistoryForGroup(medicine, reminderId, scheduledAt)) return;
        scheduler.scheduleMissedCheck(reminderId, scheduledAt);
        Medicine display = groupDisplayMedicine(database.getMedicineGroup(medicine.getGroupId()), medicine);
        NotificationHelper notifications = new NotificationHelper(context);
        if (!AlarmRingtoneService.startAlarm(context, display.getName(), display.getDosage(), reminderId, scheduledAt))
            new NotificationHelper(context).showMedicineReminder(display, reminderId, scheduledAt);
        if (notifications.canLaunchFullScreenAlarm())
            AlarmActivity.openIfPermitted(context, display.getName(), display.getDosage(), reminderId, scheduledAt);
    }

    private void deliverSnooze(Context context, Intent intent) {
        long reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1);
        long scheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, -1);
        if (reminderId < 0 || scheduledAt < 0) return;
        DatabaseHelper database = new DatabaseHelper(context);
        Reminder reminder = database.getActiveReminder(reminderId);
        MedicineHistory history = database.getHistoryOccurrence(reminderId, scheduledAt);
        if (reminder == null || history == null || "TAKEN".equals(history.getStatus())) return;
        Medicine medicine = database.getMedicine(reminder.getMedicineId());
        AlarmScheduler scheduler = new AlarmScheduler(context);
        if (medicine == null || !medicine.isActive() ||
                !scheduler.isOccurrenceConfigurationValid(medicine, reminder, scheduledAt)) return;
        Medicine display = groupDisplayMedicine(database.getMedicineGroup(medicine.getGroupId()), medicine);
        NotificationHelper notifications = new NotificationHelper(context);
        if (!AlarmRingtoneService.startAlarm(context, display.getName(), display.getDosage(), reminderId, scheduledAt))
            new NotificationHelper(context).showMedicineReminder(display, reminderId, scheduledAt);
        if (notifications.canLaunchFullScreenAlarm())
            AlarmActivity.openIfPermitted(context, display.getName(), display.getDosage(), reminderId, scheduledAt);
    }

    private void markMissed(Context context, Intent intent) {
        long reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1);
        long scheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, -1);
        if (reminderId >= 0 && scheduledAt >= 0)
            new DatabaseHelper(context).markGroupHistoryMissed(reminderId, scheduledAt);
    }

    private Medicine groupDisplayMedicine(List<Medicine> medicines, Medicine fallback) {
        if (medicines.isEmpty()) return fallback;
        StringBuilder names = new StringBuilder(); StringBuilder doses = new StringBuilder();
        for (Medicine medicine : medicines) {
            if (names.length() > 0) { names.append("\n"); doses.append("\n"); }
            names.append(medicine.getName()); doses.append(medicine.getName()).append(" — ").append(medicine.getDosage());
        }
        Medicine display = new Medicine(names.toString(), doses.toString(), fallback.getFrequency(), fallback.getStartDate(), fallback.getEndDate());
        display.setId(fallback.getId()); display.setGroupId(fallback.getGroupId()); return display;
    }
}
