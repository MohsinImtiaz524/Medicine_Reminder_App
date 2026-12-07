package com.example.medicine_reminder_app.helpers;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.models.Reminder;
import com.example.medicine_reminder_app.receivers.AlarmReceiver;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public class AlarmScheduler {
    public static final String ACTION_MEDICINE_ALARM = "com.example.medicine_reminder_app.MEDICINE_ALARM";
    public static final String ACTION_SNOOZE_ALARM = "com.example.medicine_reminder_app.SNOOZE_ALARM";
    public static final String ACTION_MISSED_CHECK = "com.example.medicine_reminder_app.MISSED_CHECK";
    public static final String EXTRA_REMINDER_ID = "reminder_id";
    public static final String EXTRA_SCHEDULED_AT = "scheduled_at";
    private final Context context;
    private final AlarmManager alarmManager;

    public AlarmScheduler(Context context) {
        this.context = context.getApplicationContext();
        this.alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    }

    public boolean canScheduleExactAlarms() {
        return alarmManager != null && alarmManager.canScheduleExactAlarms();
    }

    public Intent exactAlarmSettingsIntent() {
        return new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:" + context.getPackageName()));
    }

    public boolean scheduleMedicine(Medicine medicine) {
        if (!medicine.isActive() || !canScheduleExactAlarms()) return false;
        boolean allScheduled = true;
        for (Reminder reminder : medicine.getReminders()) {
            Long triggerAt = calculateNextOccurrence(medicine, reminder);
            if (triggerAt == null || !scheduleReminder(reminder.getId(), triggerAt)) allScheduled = false;
        }
        return allScheduled;
    }

    public void cancelMedicine(Medicine medicine) {
        for (Reminder reminder : medicine.getReminders()) cancelReminder(reminder.getId());
    }

    public void cancelReminder(long reminderId) {
        if (alarmManager == null) return;
        PendingIntent pendingIntent = createPendingIntent(reminderId, 0, PendingIntent.FLAG_NO_CREATE);
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }

    public boolean scheduleNextDaily(Medicine medicine, Reminder reminder, long currentScheduledAt) {
        if (!"DAILY".equals(medicine.getFrequency()) || !medicine.isActive() || !reminder.isActive()) return false;
        Long triggerAt = calculateNextOccurrence(medicine, reminder);
        return triggerAt != null && scheduleReminder(reminder.getId(), triggerAt);
    }

    public boolean scheduleSnooze(long reminderId, long originalScheduledAt) {
        if (alarmManager == null || !canScheduleExactAlarms()) return false;
        PendingIntent pendingIntent = createSnoozePendingIntent(reminderId, originalScheduledAt, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + 5 * 60 * 1000L, pendingIntent);
            return true;
        } catch (SecurityException error) {
            return false;
        }
    }

    public void cancelSnooze(long reminderId, long originalScheduledAt) {
        if (alarmManager == null) return;
        PendingIntent pendingIntent = createSnoozePendingIntent(reminderId, originalScheduledAt, PendingIntent.FLAG_NO_CREATE);
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }

    public boolean scheduleMissedCheck(long reminderId, long scheduledAt) {
        if (alarmManager == null || !canScheduleExactAlarms()) return false;
        PendingIntent pendingIntent = createOccurrencePendingIntent(
                ACTION_MISSED_CHECK, "missed", reminderId, scheduledAt, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                    scheduledAt + 60 * 60 * 1000L, pendingIntent);
            return true;
        } catch (SecurityException error) {
            return false;
        }
    }

    public void cancelMissedCheck(long reminderId, long scheduledAt) {
        if (alarmManager == null) return;
        PendingIntent pendingIntent = createOccurrencePendingIntent(
                ACTION_MISSED_CHECK, "missed", reminderId, scheduledAt, PendingIntent.FLAG_NO_CREATE);
        if (pendingIntent != null) { alarmManager.cancel(pendingIntent); pendingIntent.cancel(); }
    }

    public boolean isOccurrenceValid(Medicine medicine, Reminder reminder, long scheduledAt) {
        ZonedDateTime occurrence = java.time.Instant.ofEpochMilli(scheduledAt).atZone(ZoneId.systemDefault());
        ZonedDateTime now = ZonedDateTime.now();
        if (occurrence.isAfter(now.plusMinutes(1)) || occurrence.isBefore(now.minusMinutes(60))) return false;
        return isOccurrenceConfigurationValid(medicine, reminder, scheduledAt);
    }

    public boolean isOccurrenceConfigurationValid(Medicine medicine, Reminder reminder, long scheduledAt) {
        ZonedDateTime occurrence = java.time.Instant.ofEpochMilli(scheduledAt).atZone(ZoneId.systemDefault());
        LocalDate date = occurrence.toLocalDate();
        LocalDate start = LocalDate.parse(medicine.getStartDate());
        LocalDate end = medicine.getEndDate() == null ? null : LocalDate.parse(medicine.getEndDate());
        if (date.isBefore(start) || (end != null && date.isAfter(end))) return false;
        if ("ONCE".equals(medicine.getFrequency()) && !date.equals(start)) return false;
        return occurrence.getHour() == reminder.getHour() && occurrence.getMinute() == reminder.getMinute();
    }

    private boolean scheduleReminder(long reminderId, long triggerAt) {
        if (alarmManager == null || !canScheduleExactAlarms()) return false;
        PendingIntent pendingIntent = createPendingIntent(reminderId, triggerAt, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            return true;
        } catch (SecurityException error) {
            return false;
        }
    }

    private PendingIntent createPendingIntent(long reminderId, long scheduledAt, int creationFlag) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(ACTION_MEDICINE_ALARM);
        intent.setData(Uri.parse("medicine-reminder://alarm/" + reminderId));
        intent.putExtra(EXTRA_REMINDER_ID, reminderId);
        intent.putExtra(EXTRA_SCHEDULED_AT, scheduledAt);
        int requestCode = (int) (reminderId ^ (reminderId >>> 32));
        return PendingIntent.getBroadcast(context, requestCode, intent,
                creationFlag | PendingIntent.FLAG_IMMUTABLE);
    }

    private PendingIntent createSnoozePendingIntent(long reminderId, long originalScheduledAt, int creationFlag) {
        return createOccurrencePendingIntent(
                ACTION_SNOOZE_ALARM, "snooze", reminderId, originalScheduledAt, creationFlag);
    }

    private PendingIntent createOccurrencePendingIntent(String action, String path, long reminderId,
                                                         long originalScheduledAt, int creationFlag) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(action);
        intent.setData(Uri.parse("medicine-reminder://" + path + "/" + reminderId + "/" + originalScheduledAt));
        intent.putExtra(EXTRA_REMINDER_ID, reminderId);
        intent.putExtra(EXTRA_SCHEDULED_AT, originalScheduledAt);
        long identity = reminderId * 31L + originalScheduledAt + action.hashCode();
        int requestCode = (int) (identity ^ (identity >>> 32));
        return PendingIntent.getBroadcast(context, requestCode, intent,
                creationFlag | PendingIntent.FLAG_IMMUTABLE);
    }

    private Long calculateNextOccurrence(Medicine medicine, Reminder reminder) {
        LocalDate start = LocalDate.parse(medicine.getStartDate());
        LocalDate end = medicine.getEndDate() == null ? null : LocalDate.parse(medicine.getEndDate());
        LocalDateTime now = LocalDateTime.now();
        LocalDate occurrenceDate;

        if ("ONCE".equals(medicine.getFrequency())) {
            occurrenceDate = start;
        } else {
            occurrenceDate = now.toLocalDate().isBefore(start) ? start : now.toLocalDate();
            LocalDateTime candidate = occurrenceDate.atTime(reminder.getHour(), reminder.getMinute());
            if (!candidate.isAfter(now)) occurrenceDate = occurrenceDate.plusDays(1);
        }

        if (end != null && occurrenceDate.isAfter(end)) return null;
        LocalDateTime occurrence = occurrenceDate.atTime(reminder.getHour(), reminder.getMinute());
        if (!occurrence.isAfter(now)) return null;
        return occurrence.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
