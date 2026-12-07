package com.example.medicine_reminder_app.helpers;

import android.content.Context;
import android.net.Uri;
import com.example.medicine_reminder_app.R;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class AlarmSoundPreferences {
    private static final String PREFERENCES = "alarm_sound_preferences";
    private static final String KEY_MODE = "alarm_sound_mode";
    private static final String KEY_NAME = "alarm_sound_name";
    private static final String MODE_DEFAULT = "DEFAULT";
    private static final String MODE_CUSTOM = "CUSTOM";
    private static final String CUSTOM_FILE_NAME = "medicine_alarm_custom_audio";
    private final Context context;

    public AlarmSoundPreferences(Context context) { this.context = context.getApplicationContext(); }

    public boolean saveCustomSound(Uri source, String displayName) {
        if (source == null) return false;
        File target = new File(context.getFilesDir(), CUSTOM_FILE_NAME);
        try (InputStream input = context.getContentResolver().openInputStream(source);
             OutputStream output = new FileOutputStream(target, false)) {
            if (input == null) return false;
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
                    .putString(KEY_MODE, MODE_CUSTOM)
                    .putString(KEY_NAME, displayName)
                    .apply();
            return true;
        } catch (Exception error) {
            if (target.exists()) target.delete();
            return false;
        }
    }

    public void setDefaultSound() {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
                .putString(KEY_MODE, MODE_DEFAULT)
                .putString(KEY_NAME, context.getString(R.string.default_alarm_sound))
                .apply();
    }

    public Uri getSoundUri() {
        String mode = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(KEY_MODE, MODE_DEFAULT);
        File custom = new File(context.getFilesDir(), CUSTOM_FILE_NAME);
        if (MODE_CUSTOM.equals(mode) && custom.isFile() && custom.length() > 0) return Uri.fromFile(custom);
        return defaultSoundUri();
    }

    public Uri defaultSoundUri() {
        return Uri.parse("android.resource://" + context.getPackageName() + "/" + R.raw.default_alarm);
    }

    public String getSoundName() {
        String mode = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(KEY_MODE, MODE_DEFAULT);
        File custom = new File(context.getFilesDir(), CUSTOM_FILE_NAME);
        if (!MODE_CUSTOM.equals(mode) || !custom.isFile() || custom.length() == 0)
            return context.getString(R.string.default_alarm_sound);
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(KEY_NAME, context.getString(R.string.custom_alarm_sound));
    }
}
