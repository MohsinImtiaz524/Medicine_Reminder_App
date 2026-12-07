package com.example.medicine_reminder_app.helpers;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import com.example.medicine_reminder_app.AlarmActivity;
import com.example.medicine_reminder_app.R;
import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.services.AlarmRingtoneService;
import java.text.DateFormat;
import java.util.Date;

public class NotificationHelper {
    public static final String CHANNEL_ID = "medicine_alarm_alerts_v2";
    private final Context context;
    public NotificationHelper(Context context) { this.context = context.getApplicationContext(); }

    public void createNotificationChannel() {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.reminder_channel_name), NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(context.getString(R.string.reminder_channel_description));
        channel.enableVibration(true); channel.setVibrationPattern(new long[]{0, 300, 200, 300});
        channel.setSound(null, null);
        manager.createNotificationChannel(channel);
    }

    public boolean canPostNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            return false;
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager == null ? null : manager.getNotificationChannel(CHANNEL_ID);
        return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    public boolean canUseFullScreenIntent() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        return manager != null && manager.canUseFullScreenIntent();
    }

    public boolean hasHighImportanceChannel() {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return false;
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL_ID);
        return channel == null || channel.getImportance() >= NotificationManager.IMPORTANCE_HIGH;
    }

    public boolean canLaunchFullScreenAlarm() {
        return canPostNotifications() && hasHighImportanceChannel() && canUseFullScreenIntent();
    }

    public Intent notificationSettingsIntent() {
        Intent intent = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
        intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
        intent.putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID);
        return intent;
    }

    public Intent fullScreenSettingsIntent() {
        return new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.parse("package:" + context.getPackageName()));
    }

    public Notification buildAlarmNotification(String medicineName, String dosage,
                                                long reminderId, long scheduledAt) {
        createNotificationChannel();
        PendingIntent alarmScreen = alarmScreenPendingIntent(medicineName, dosage, reminderId, scheduledAt);
        String time = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(scheduledAt));
        String details = context.getString(R.string.notification_details, dosage, time);
        return new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(medicineName)
                .setContentText(details)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(details))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(alarmScreen)
                .setFullScreenIntent(alarmScreen, true)
                .build();
    }

    public boolean showMedicineReminder(Medicine medicine, long reminderId, long scheduledAt) {
        if (!canPostNotifications()) return false;
        try {
            NotificationManagerCompat.from(context).notify(notificationId(reminderId, scheduledAt),
                    buildAlarmNotification(medicine.getName(), medicine.getDosage(), reminderId, scheduledAt));
            return true;
        } catch (SecurityException error) { return false; }
    }

    public void cancelNotification(long reminderId, long scheduledAt) {
        NotificationManagerCompat.from(context).cancel(notificationId(reminderId, scheduledAt));
    }

    public int notificationId(long reminderId, long scheduledAt) {
        long value = reminderId * 31L + scheduledAt;
        int id = (int) (value ^ (value >>> 32)) & 0x7fffffff;
        return id == 0 ? 1 : id;
    }

    private PendingIntent alarmScreenPendingIntent(String name, String dosage, long reminderId, long scheduledAt) {
        Intent intent = AlarmActivity.createIntent(context, name, dosage, reminderId, scheduledAt);
        return PendingIntent.getActivity(context, notificationId(reminderId, scheduledAt), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
