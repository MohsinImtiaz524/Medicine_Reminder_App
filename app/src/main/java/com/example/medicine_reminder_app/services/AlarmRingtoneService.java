package com.example.medicine_reminder_app.services;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.example.medicine_reminder_app.helpers.AlarmScheduler;
import com.example.medicine_reminder_app.helpers.AlarmSoundPreferences;
import com.example.medicine_reminder_app.helpers.NotificationHelper;

public class AlarmRingtoneService extends Service {
    private static final String TAG = "MedicineAlarmService";
    public static final String ACTION_START = "com.example.medicine_reminder_app.START_ALARM_SOUND";
    public static final String ACTION_STOP = "com.example.medicine_reminder_app.STOP_ALARM_SOUND";
    public static final String EXTRA_MEDICINE_NAME = "medicine_name";
    public static final String EXTRA_DOSAGE = "dosage";
    private MediaPlayer mediaPlayer;
    private long activeReminderId = -1;
    private long activeScheduledAt = -1;

    public static boolean startAlarm(Context context, String medicineName, String dosage,
                                     long reminderId, long scheduledAt) {
        Intent intent = new Intent(context, AlarmRingtoneService.class);
        intent.setAction(ACTION_START);
        intent.putExtra(EXTRA_MEDICINE_NAME, medicineName);
        intent.putExtra(EXTRA_DOSAGE, dosage);
        intent.putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId);
        intent.putExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, scheduledAt);
        try {
            ContextCompat.startForegroundService(context, intent);
            return true;
        } catch (RuntimeException error) {
            Log.e(TAG, "Unable to start foreground alarm service", error);
            return false;
        }
    }

    public static void stopAlarm(Context context, long reminderId, long scheduledAt) {
        Intent intent = new Intent(context, AlarmRingtoneService.class);
        intent.setAction(ACTION_STOP);
        intent.putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId);
        intent.putExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, scheduledAt);
        context.startService(intent);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        long reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1);
        long scheduledAt = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_AT, -1);
        if (ACTION_STOP.equals(intent.getAction())) {
            if (reminderId == activeReminderId && scheduledAt == activeScheduledAt) stopAlarmAndService();
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(intent.getAction()) || reminderId < 0 || scheduledAt < 0) {
            stopSelf(startId); return START_NOT_STICKY;
        }
        String name = intent.getStringExtra(EXTRA_MEDICINE_NAME);
        String dosage = intent.getStringExtra(EXTRA_DOSAGE);
        NotificationHelper helper = new NotificationHelper(this);
        Notification notification = helper.buildAlarmNotification(name, dosage, reminderId, scheduledAt);
        startForeground(helper.notificationId(reminderId, scheduledAt), notification);
        if (reminderId != activeReminderId || scheduledAt != activeScheduledAt) {
            stopPlayer(); activeReminderId = reminderId; activeScheduledAt = scheduledAt; startLoopingSound();
        }
        return START_NOT_STICKY;
    }

    private void startLoopingSound() {
        AlarmSoundPreferences preferences = new AlarmSoundPreferences(this);
        Uri selected = preferences.getSoundUri();
        try {
            playUri(selected);
        } catch (Exception error) {
            Log.w(TAG, "Selected alarm sound is unavailable; using the built-in sound", error);
            stopPlayer();
            try { playUri(preferences.defaultSoundUri()); }
            catch (Exception fallbackError) {
                Log.e(TAG, "Unable to play the built-in alarm sound", fallbackError);
                stopPlayer();
            }
        }
    }

    private void playUri(Uri uri) throws Exception {
        if (uri == null) throw new IllegalArgumentException("Missing alarm sound");
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        mediaPlayer.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        if ("file".equals(uri.getScheme())) mediaPlayer.setDataSource(uri.getPath());
        else mediaPlayer.setDataSource(this, uri);
        mediaPlayer.setLooping(true); mediaPlayer.prepare(); mediaPlayer.start();
    }

    private void stopPlayer() {
        if (mediaPlayer != null) {
            try { if (mediaPlayer.isPlaying()) mediaPlayer.stop(); } catch (IllegalStateException ignored) { }
            mediaPlayer.release(); mediaPlayer = null;
        }
    }

    private void stopAlarmAndService() {
        stopPlayer(); activeReminderId = -1; activeScheduledAt = -1;
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf();
    }

    @Override public void onDestroy() { stopPlayer(); super.onDestroy(); }
    @Nullable @Override public IBinder onBind(Intent intent) { return null; }
}
