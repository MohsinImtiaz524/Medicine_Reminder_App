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

public class SettingsActivity extends BaseActivity {
    private DatabaseHelper databaseHelper;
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
    private final ActivityResultLauncher<String> notificationPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                updateReminderAccessUi();
                if (granted) scheduleAllMedicines();
                else Toast.makeText(this, R.string.notifications_denied, Toast.LENGTH_LONG).show();
            });
    private final ActivityResultLauncher<String[]> soundPickerLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                catch (SecurityException ignored) { }
                pendingSoundUri = uri; pendingSoundName = queryDisplayName(uri);
                if (pendingSoundName == null || pendingSoundName.trim().isEmpty())
                    pendingSoundName = getString(R.string.custom_alarm_sound);
                selectedSoundText.setText(pendingSoundName);
            });


    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState); setContentView(R.layout.activity_settings); applyInsets();
        alarmScheduler = new AlarmScheduler(getApplicationContext());
        notificationHelper = new NotificationHelper(getApplicationContext());
        soundPreferences = new AlarmSoundPreferences(getApplicationContext());
        notificationHelper.createNotificationChannel();
        reminderAccessStatus = findViewById(R.id.textReminderAccessStatus);
        reminderAccessButton = findViewById(R.id.buttonReminderAccess);
        selectedSoundText = findViewById(R.id.textSelectedAlarmSound);
        selectedSoundText.setText(soundPreferences.getSoundName());
        findViewById(R.id.buttonSelectAlarmSound).setOnClickListener(v -> soundPickerLauncher.launch(new String[]{"audio/*"}));
        findViewById(R.id.buttonPreviewAlarmSound).setOnClickListener(v -> previewSound());
        findViewById(R.id.buttonSaveAlarmSound).setOnClickListener(v -> saveSound());
        findViewById(R.id.buttonDefaultAlarmSound).setOnClickListener(v -> setDefaultSound());
        reminderAccessButton.setOnClickListener(v -> requestMissingReminderAccess());
        findViewById(R.id.buttonSettingsBack).setOnClickListener(v -> finish());
    }
    @Override protected void onResume() { super.onResume(); if (notificationHelper != null) updateReminderAccessUi(); }
    private void requestMissingReminderAccess() {
        if (!alarmScheduler.canScheduleExactAlarms()) {
            new AlertDialog.Builder(this).setTitle(R.string.exact_access_title)
                    .setMessage(R.string.exact_access_explanation).setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.open_settings,
                            (dialog, which) -> startActivity(alarmScheduler.exactAlarmSettingsIntent())).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            new AlertDialog.Builder(this).setTitle(R.string.notification_access_title)
                    .setMessage(R.string.notification_access_explanation).setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.allow,
                            (dialog, which) -> notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)).show();
            return;
        }
        if (!notificationHelper.hasHighImportanceChannel()) {
            startActivity(notificationHelper.notificationSettingsIntent());
            return;
        }
        if (!notificationHelper.canUseFullScreenIntent()) {
            new AlertDialog.Builder(this).setTitle(R.string.full_screen_access_title)
                    .setMessage(R.string.full_screen_access_explanation).setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.open_settings,
                            (dialog, which) -> startActivity(notificationHelper.fullScreenSettingsIntent())).show();
            return;
        }
        startActivity(notificationHelper.notificationSettingsIntent());
    }


    private void updateReminderAccessUi() {

        if (alarmScheduler == null || notificationHelper == null) {
            return;
        }

        TextView permissionIndicator =
                findViewById(R.id.textPermissionIndicator);

        // Default visual status when an action is required
        permissionIndicator.setText(
                R.string.permissions_action_required
        );

        permissionIndicator.setTextColor(
                ContextCompat.getColor(this, R.color.error)
        );

        // Exact alarm permission
        if (!alarmScheduler.canScheduleExactAlarms()) {

            reminderAccessStatus.setText(
                    R.string.exact_access_missing_status
            );

            reminderAccessButton.setText(
                    R.string.allow_precise_reminders
            );

            // Notification permission
        } else if (!notificationHelper.canPostNotifications()) {

            reminderAccessStatus.setText(
                    R.string.notification_access_missing_status
            );

            reminderAccessButton.setText(
                    R.string.allow_notifications
            );

            // Notification importance
        } else if (!notificationHelper.hasHighImportanceChannel()) {

            reminderAccessStatus.setText(
                    R.string.alarm_channel_importance_missing_status
            );

            reminderAccessButton.setText(
                    R.string.notification_settings
            );

            // Full-screen alarm permission
        } else if (!notificationHelper.canUseFullScreenIntent()) {

            reminderAccessStatus.setText(
                    R.string.full_screen_access_missing_status
            );

            reminderAccessButton.setText(
                    R.string.allow_full_screen_alarm
            );

        } else {

            reminderAccessStatus.setText(
                    R.string.reminder_access_ready_status
            );

            reminderAccessButton.setText(
                    R.string.notification_settings
            );

            // All existing permission checks passed
            permissionIndicator.setText(
                    R.string.permissions_enabled
            );

            permissionIndicator.setTextColor(
                    ContextCompat.getColor(this, R.color.dark_teal)
            );
        }
    }


    private String queryDisplayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (RuntimeException ignored) { }
        return getString(R.string.custom_alarm_sound);
    }

    private void previewSound() {
        stopPreview();
        Uri uri = pendingSoundUri != null ? pendingSoundUri : soundPreferences.getSoundUri();
        try {
            previewPlayer = new MediaPlayer();
            previewPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            if ("file".equals(uri.getScheme())) previewPlayer.setDataSource(uri.getPath());
            else previewPlayer.setDataSource(this, uri);
            previewPlayer.setOnCompletionListener(player -> stopPreview());
            previewPlayer.prepare(); previewPlayer.start();
        } catch (Exception error) {
            stopPreview(); Toast.makeText(this, R.string.sound_preview_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void saveSound() {
        if (pendingSoundUri != null) {
            Uri soundToSave = pendingSoundUri;
            String nameToSave = pendingSoundName;
            databaseExecutor.execute(() -> {
                boolean saved = soundPreferences.saveCustomSound(soundToSave, nameToSave);
                runOnUiThread(() -> {
                    if (saved) {
                        pendingSoundUri = null; pendingSoundName = null;
                        selectedSoundText.setText(soundPreferences.getSoundName());
                        Toast.makeText(this, R.string.alarm_sound_saved, Toast.LENGTH_SHORT).show();
                    } else Toast.makeText(this, R.string.alarm_sound_save_failed, Toast.LENGTH_LONG).show();
                });
            });
        } else Toast.makeText(this, R.string.select_sound_first, Toast.LENGTH_SHORT).show();
    }

    private void setDefaultSound() {
        stopPreview(); pendingSoundUri = null; pendingSoundName = null;
        soundPreferences.setDefaultSound();
        selectedSoundText.setText(soundPreferences.getSoundName());
        Toast.makeText(this, R.string.default_alarm_sound_set, Toast.LENGTH_SHORT).show();
    }

    private void stopPreview() {
        if (previewPlayer != null) {
            try { if (previewPlayer.isPlaying()) previewPlayer.stop(); } catch (IllegalStateException ignored) { }
            previewPlayer.release(); previewPlayer = null;
        }
    }


    private void scheduleAllMedicines() {
        databaseExecutor.execute(() -> {
            DatabaseHelper database = new DatabaseHelper(getApplicationContext());
            for (Medicine medicine : database.getActiveScheduleLeaders()) alarmScheduler.scheduleMedicine(medicine);
        });
    }
    @Override protected void onDestroy() { stopPreview(); databaseExecutor.shutdown(); super.onDestroy(); }
}

