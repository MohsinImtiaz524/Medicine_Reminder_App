package com.example.medicine_reminder_app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;
import com.example.medicine_reminder_app.database.DatabaseHelper;
import com.example.medicine_reminder_app.helpers.AlarmScheduler;
import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.models.Reminder;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.view.WindowManager;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class AddMedicineActivity extends BaseActivity {
    public static final String EXTRA_MEDICINE_ID = "medicine_id";
    public static final String EXTRA_GROUP_ID = "group_id";
    private final SimpleDateFormat storageDateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    private DatabaseHelper databaseHelper;
    private LinearLayout timeRowsContainer, medicineRowsContainer;
    private Calendar startDate, endDate;
    private long groupId = -1;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_medicine);

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        );

        applyFormInsets();

        findViewById(R.id.buttonBack)
                .setOnClickListener(view -> finish());
        databaseHelper = new DatabaseHelper(getApplicationContext());
        timeRowsContainer = findViewById(R.id.timeRowsContainer);
        medicineRowsContainer = findViewById(R.id.medicineRowsContainer);
        startDate = Calendar.getInstance(); clearTime(startDate);
        updateDateButton(findViewById(R.id.buttonStartDate), startDate);
        addTimeRow(null);
        addMedicineRow(null);

        findViewById(R.id.buttonAddAnotherMedicine).setOnClickListener(view -> addMedicineRow(null));
        findViewById(R.id.buttonAddTime).setOnClickListener(view -> addTimeRow(null));
        findViewById(R.id.buttonStartDate).setOnClickListener(view -> showDatePicker(true));
        findViewById(R.id.buttonEndDate).setOnClickListener(view -> showDatePicker(false));
        findViewById(R.id.buttonClearEndDate).setOnClickListener(view -> clearEndDate());
        findViewById(R.id.buttonSaveMedicine).setOnClickListener(view -> validateAndSave());
        groupId = getIntent().getLongExtra(EXTRA_GROUP_ID,
                getIntent().getLongExtra(EXTRA_MEDICINE_ID, -1));
        if (groupId != -1) {
            findViewById(R.id.buttonSaveMedicine).setEnabled(false);
            loadMedicine();
        }
    }
    private void applyFormInsets() {

        View root = findViewById(R.id.main);

        ViewCompat.setOnApplyWindowInsetsListener(
                root, (view, windowInsets) -> {

                    Insets bars = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.displayCutout()
                    );

                    Insets keyboard = windowInsets.getInsets(
                            WindowInsetsCompat.Type.ime()
                    );

                    view.setPadding(
                            bars.left,
                            bars.top,
                            bars.right,
                            Math.max(bars.bottom, keyboard.bottom)
                    );

                    return windowInsets;
                });

        ViewCompat.requestApplyInsets(root);
    }

    private void addMedicineRow(Medicine medicine) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_medicine_input, medicineRowsContainer, false);
        EditText name = row.findViewById(R.id.inputMedicineName);
        EditText dosage = row.findViewById(R.id.inputDosage);
        if (medicine != null) { name.setText(medicine.getName()); dosage.setText(medicine.getDosage()); row.setTag(medicine.getId()); }
        row.findViewById(R.id.buttonRemoveMedicine).setOnClickListener(view -> {
            if (medicineRowsContainer.getChildCount() > 1) medicineRowsContainer.removeView(row);
            else { name.setText(""); dosage.setText(""); row.setTag(null); }
        });
        medicineRowsContainer.addView(row);
    }

    private void addTimeRow(Reminder reminder) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_time_row, timeRowsContainer, false);
        Button timeButton = row.findViewById(R.id.buttonTime);
        if (reminder != null) setTimeButton(timeButton, reminder.getHour(), reminder.getMinute());
        timeButton.setOnClickListener(view -> showTimePicker(timeButton));
        row.findViewById(R.id.buttonRemoveTime).setOnClickListener(view -> {
            if (timeRowsContainer.getChildCount() > 1) timeRowsContainer.removeView(row);
            else { timeButton.setText(R.string.choose_time); timeButton.setTag(null); }
        });
        timeRowsContainer.addView(row);
    }

    private void showTimePicker(Button button) {
        Reminder current = button.getTag() instanceof Reminder ? (Reminder) button.getTag() : null;
        Calendar now = Calendar.getInstance();
        int hour = current == null ? now.get(Calendar.HOUR_OF_DAY) : current.getHour();
        int minute = current == null ? now.get(Calendar.MINUTE) : current.getMinute();
        new TimePickerDialog(this, (picker, chosenHour, chosenMinute) -> {
            setTimeButton(button, chosenHour, chosenMinute);
            findViewById(R.id.textTimeError).setVisibility(View.GONE);
        }, hour, minute, android.text.format.DateFormat.is24HourFormat(this)).show();
    }

    private void setTimeButton(Button button, int hour, int minute) {
        Calendar selected = Calendar.getInstance(); selected.set(Calendar.HOUR_OF_DAY, hour); selected.set(Calendar.MINUTE, minute);
        button.setText(android.text.format.DateFormat.getTimeFormat(this).format(selected.getTime()));
        button.setTag(new Reminder(hour, minute));
    }

    private void showDatePicker(boolean selectingStart) {
        Calendar initial = selectingStart ? startDate : endDate != null ? endDate : startDate;
        new DatePickerDialog(this, (picker, year, month, day) -> {
            Calendar selected = Calendar.getInstance(); selected.clear(); selected.set(year, month, day); clearTime(selected);
            if (selectingStart) { startDate = selected; updateDateButton(findViewById(R.id.buttonStartDate), selected); }
            else { endDate = selected; updateDateButton(findViewById(R.id.buttonEndDate), selected); }
            findViewById(R.id.textDateError).setVisibility(View.GONE);
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void clearEndDate() {
        endDate = null;
        ((Button) findViewById(R.id.buttonEndDate)).setText(R.string.select_date);
        findViewById(R.id.textDateError).setVisibility(View.GONE);
    }

    private void validateAndSave() {
        List<Reminder> reminders = collectReminderTimes();
        boolean duplicateTimes = hasDuplicateTimes(reminders);
        TextView timeError = findViewById(R.id.textTimeError);
        timeError.setText(duplicateTimes ? R.string.duplicate_times : R.string.time_required);
        timeError.setVisibility(reminders.isEmpty() || duplicateTimes ? View.VISIBLE : View.GONE);
        boolean invalidRange = endDate != null && endDate.before(startDate);
        boolean once = ((RadioButton) findViewById(R.id.radioOnce)).isChecked();
        boolean invalidOnce = once && !hasFutureOnceOccurrence(reminders);
        TextView dateError = findViewById(R.id.textDateError);
        dateError.setText(invalidRange ? R.string.end_before_start : R.string.once_must_be_future);
        dateError.setVisibility(invalidRange || invalidOnce ? View.VISIBLE : View.GONE);
        List<Medicine> medicines = collectMedicines(reminders, once);
        if (medicines.isEmpty() || reminders.isEmpty() || duplicateTimes || invalidRange || invalidOnce) return;
        saveMedicines(medicines);
    }

    private List<Medicine> collectMedicines(List<Reminder> reminders, boolean once) {
        List<Medicine> medicines = new ArrayList<>(); boolean valid = true;
        for (int i = 0; i < medicineRowsContainer.getChildCount(); i++) {
            View row = medicineRowsContainer.getChildAt(i); EditText nameInput = row.findViewById(R.id.inputMedicineName);
            EditText dosageInput = row.findViewById(R.id.inputDosage); String name = nameInput.getText().toString().trim();
            String dosage = dosageInput.getText().toString().trim(); nameInput.setError(name.isEmpty() ? getString(R.string.required_field) : null);
            dosageInput.setError(dosage.isEmpty() ? getString(R.string.required_field) : null); if (name.isEmpty() || dosage.isEmpty()) { valid = false; continue; }
            long id = row.getTag() instanceof Long ? (Long) row.getTag() : -1;
            Medicine medicine = new Medicine(id, groupId, name, dosage, once ? "ONCE" : "DAILY",
                    storageDateFormat.format(startDate.getTime()), endDate == null ? null : storageDateFormat.format(endDate.getTime()), true);
            List<Reminder> copies = new ArrayList<>(); for (Reminder reminder : reminders) copies.add(new Reminder(reminder.getHour(), reminder.getMinute()));
            medicine.setReminders(copies); medicines.add(medicine);
        }
        if (!valid) medicines.clear(); return medicines;
    }

    private List<Reminder> collectReminderTimes() {
        List<Reminder> reminders = new ArrayList<>();
        for (int i = 0; i < timeRowsContainer.getChildCount(); i++) {
            Object tag = timeRowsContainer.getChildAt(i).findViewById(R.id.buttonTime).getTag();
            if (tag instanceof Reminder) reminders.add((Reminder) tag);
        }
        return reminders;
    }

    private boolean hasDuplicateTimes(List<Reminder> reminders) {
        Set<String> unique = new HashSet<>();
        for (Reminder reminder : reminders)
            if (!unique.add(reminder.getHour() + ":" + reminder.getMinute())) return true;
        return false;
    }

    private boolean hasFutureOnceOccurrence(List<Reminder> reminders) {
        for (Reminder reminder : reminders) {
            Calendar occurrence = (Calendar) startDate.clone();
            occurrence.set(Calendar.HOUR_OF_DAY, reminder.getHour()); occurrence.set(Calendar.MINUTE, reminder.getMinute());
            if (!occurrence.after(Calendar.getInstance())) return false;
        }
        return !reminders.isEmpty();
    }

    private void saveMedicines(List<Medicine> medicines) {
        Button saveButton = findViewById(R.id.buttonSaveMedicine); saveButton.setEnabled(false);
        databaseExecutor.execute(() -> {
            try {
                boolean editing = groupId > 0;
                List<Medicine> previous = editing ? databaseHelper.getMedicineGroup(groupId) : new ArrayList<>();
                long savedGroupId = databaseHelper.saveMedicineGroup(groupId, medicines);
                boolean saved = savedGroupId > 0;
                boolean scheduled = false;
                boolean exactAccess = false;
                if (saved) {
                    AlarmScheduler scheduler = new AlarmScheduler(getApplicationContext());
                    for (Medicine old : previous) scheduler.cancelMedicine(old);
                    List<Medicine> savedGroup = databaseHelper.getMedicineGroup(savedGroupId);
                    Medicine savedMedicine = savedGroup.isEmpty() ? null : savedGroup.get(0);
                    exactAccess = scheduler.canScheduleExactAlarms();
                    scheduled = savedMedicine != null && scheduler.scheduleMedicine(savedMedicine);
                }
                boolean finalScheduled = scheduled;
                boolean finalExactAccess = exactAccess;
                runOnUiThread(() -> {
                    saveButton.setEnabled(true);
                    if (saved) {
                        int message = !finalExactAccess ? R.string.saved_exact_access_required
                                : finalScheduled ? (editing ? R.string.medicine_updated_scheduled : R.string.medicine_saved_scheduled)
                                : R.string.saved_no_future_alarm;
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                        finish();
                    }
                    else Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show();
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> { saveButton.setEnabled(true); Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show(); });
            }
        });
    }

    private void loadMedicine() {
        databaseExecutor.execute(() -> {
            try {
                List<Medicine> medicines = databaseHelper.getMedicineGroup(groupId);
                runOnUiThread(() -> {
                    if (medicines.isEmpty()) { Toast.makeText(this, R.string.load_failed, Toast.LENGTH_LONG).show(); finish(); }
                    else { populateForm(medicines); findViewById(R.id.buttonSaveMedicine).setEnabled(true); }
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> { Toast.makeText(this, R.string.load_failed, Toast.LENGTH_LONG).show(); finish(); });
            }
        });
    }

    private void populateForm(List<Medicine> medicines) {
        Medicine medicine = medicines.get(0);
        ((TextView) findViewById(R.id.textFormTitle)).setText(R.string.edit_medicine);
        medicineRowsContainer.removeAllViews(); for (Medicine item : medicines) addMedicineRow(item);
        ((RadioButton) findViewById(medicine.getFrequency().equals("ONCE") ? R.id.radioOnce : R.id.radioDaily)).setChecked(true);
        startDate = parseDate(medicine.getStartDate()); updateDateButton(findViewById(R.id.buttonStartDate), startDate);
        if (medicine.getEndDate() != null) { endDate = parseDate(medicine.getEndDate()); updateDateButton(findViewById(R.id.buttonEndDate), endDate); }
        timeRowsContainer.removeAllViews();
        for (Reminder reminder : medicine.getReminders()) addTimeRow(reminder);
        if (medicine.getReminders().isEmpty()) addTimeRow(null);
    }

    private Calendar parseDate(String value) {
        Calendar result = Calendar.getInstance();
        try { result.setTime(storageDateFormat.parse(value)); } catch (ParseException ignored) { }
        clearTime(result); return result;
    }

    private void updateDateButton(Button button, Calendar date) { button.setText(DateFormat.getDateInstance(DateFormat.MEDIUM).format(date.getTime())); }
    private void clearTime(Calendar value) { value.set(Calendar.HOUR_OF_DAY, 0); value.set(Calendar.MINUTE, 0); value.set(Calendar.SECOND, 0); value.set(Calendar.MILLISECOND, 0); }
    @Override protected void onDestroy() { databaseExecutor.shutdown(); super.onDestroy(); }
}
