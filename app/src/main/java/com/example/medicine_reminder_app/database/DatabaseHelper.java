package com.example.medicine_reminder_app.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.models.MedicineHistory;
import com.example.medicine_reminder_app.models.Reminder;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "medicine_reminder.db";
    private static final int DATABASE_VERSION = 2;

    public static final String TABLE_MEDICINES = "medicines";
    public static final String TABLE_REMINDERS = "reminders";
    public static final String TABLE_HISTORY = "medicine_history";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_MEDICINES + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, dosage TEXT NOT NULL, " +
                "frequency TEXT NOT NULL CHECK(frequency IN ('ONCE','DAILY')), " +
                "start_date TEXT NOT NULL, end_date TEXT, group_id INTEGER, " +
                "is_active INTEGER NOT NULL DEFAULT 1 CHECK(is_active IN (0,1)))");

        db.execSQL("CREATE TABLE " + TABLE_REMINDERS + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, medicine_id INTEGER NOT NULL, " +
                "hour INTEGER NOT NULL CHECK(hour BETWEEN 0 AND 23), " +
                "minute INTEGER NOT NULL CHECK(minute BETWEEN 0 AND 59), " +
                "is_active INTEGER NOT NULL DEFAULT 1 CHECK(is_active IN (0,1)), " +
                "FOREIGN KEY(medicine_id) REFERENCES " + TABLE_MEDICINES + "(id), " +
                "UNIQUE(medicine_id, hour, minute))");

        db.execSQL("CREATE TABLE " + TABLE_HISTORY + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, reminder_id INTEGER NOT NULL, " +
                "scheduled_at INTEGER NOT NULL, medicine_name TEXT NOT NULL, " +
                "dosage TEXT NOT NULL, status TEXT NOT NULL " +
                "CHECK(status IN ('PENDING','TAKEN','MISSED')), taken_at INTEGER, " +
                "FOREIGN KEY(reminder_id) REFERENCES " + TABLE_REMINDERS + "(id), " +
                "UNIQUE(reminder_id, scheduled_at))");
        db.execSQL("CREATE INDEX idx_reminders_medicine ON " + TABLE_REMINDERS + "(medicine_id)");
        db.execSQL("CREATE INDEX idx_history_scheduled ON " + TABLE_HISTORY + "(scheduled_at)");
        db.execSQL("CREATE INDEX idx_medicines_group ON " + TABLE_MEDICINES + "(group_id)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE_MEDICINES + " ADD COLUMN group_id INTEGER");
            db.execSQL("UPDATE " + TABLE_MEDICINES + " SET group_id = id WHERE group_id IS NULL");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_medicines_group ON " + TABLE_MEDICINES + "(group_id)");
        }
    }

    public long addMedicine(Medicine medicine) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long medicineId = db.insertOrThrow(TABLE_MEDICINES, null, medicineValues(medicine));
            ContentValues group = new ContentValues(); group.put("group_id", medicineId);
            db.update(TABLE_MEDICINES, group, "id = ?", new String[]{String.valueOf(medicineId)});
            saveReminderTimes(db, medicineId, medicine.getReminders());
            db.setTransactionSuccessful();
            return medicineId;
        } finally {
            db.endTransaction();
        }
    }

    public long saveMedicineGroup(long groupId, List<Medicine> medicines) {
        if (medicines.isEmpty()) return -1;
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            long resolvedGroupId = groupId;
            if (resolvedGroupId > 0) {
                ContentValues inactive = new ContentValues(); inactive.put("is_active", 0);
                db.update(TABLE_MEDICINES, inactive, "group_id = ?", new String[]{String.valueOf(resolvedGroupId)});
                db.execSQL("UPDATE " + TABLE_REMINDERS + " SET is_active=0 WHERE medicine_id IN " +
                        "(SELECT id FROM " + TABLE_MEDICINES + " WHERE group_id=?)", new Object[]{resolvedGroupId});
            }
            for (Medicine medicine : medicines) {
                ContentValues values = medicineValues(medicine);
                if (resolvedGroupId > 0) values.put("group_id", resolvedGroupId);
                long id = medicine.getId();
                if (id > 0) {
                    int changed = db.update(TABLE_MEDICINES, values, "id = ? AND group_id = ?",
                            new String[]{String.valueOf(id), String.valueOf(resolvedGroupId)});
                    if (changed == 0) id = db.insertOrThrow(TABLE_MEDICINES, null, values);
                } else id = db.insertOrThrow(TABLE_MEDICINES, null, values);
                if (resolvedGroupId <= 0) {
                    resolvedGroupId = id;
                    ContentValues group = new ContentValues(); group.put("group_id", resolvedGroupId);
                    db.update(TABLE_MEDICINES, group, "id = ?", new String[]{String.valueOf(id)});
                }
                saveReminderTimes(db, id, medicine.getReminders());
            }
            db.setTransactionSuccessful(); return resolvedGroupId;
        } finally { db.endTransaction(); }
    }

    public List<Medicine> getMedicineGroup(long groupId) {
        List<Medicine> result = new ArrayList<>(); SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_MEDICINES, null, "group_id = ? AND is_active = 1",
                new String[]{String.valueOf(groupId)}, null, null, "id")) {
            while (cursor.moveToNext()) { Medicine medicine = medicineFromCursor(cursor); medicine.setReminders(getReminders(db, medicine.getId())); result.add(medicine); }
        }
        return result;
    }

    public List<Medicine> getActiveScheduleLeaders() {
        List<Medicine> result = new ArrayList<>(); SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT m.* FROM " + TABLE_MEDICINES + " m WHERE m.is_active=1 AND m.id=" +
                "(SELECT MIN(x.id) FROM " + TABLE_MEDICINES + " x WHERE x.is_active=1 AND x.group_id=m.group_id) ORDER BY m.name COLLATE NOCASE";
        try (Cursor cursor = db.rawQuery(sql, null)) {
            while (cursor.moveToNext()) { Medicine medicine = medicineFromCursor(cursor); medicine.setReminders(getReminders(db, medicine.getId())); result.add(medicine); }
        }
        return result;
    }

    public List<Medicine> getActiveGroupDisplays() {
        List<Medicine> displays = new ArrayList<>();
        for (Medicine leader : getActiveScheduleLeaders()) {
            List<Medicine> members = getMedicineGroup(leader.getGroupId());
            StringBuilder names = new StringBuilder(); StringBuilder dosages = new StringBuilder();
            for (Medicine member : members) {
                if (names.length() > 0) { names.append("\n"); dosages.append("\n"); }
                names.append(member.getName()); dosages.append(member.getName()).append(": ").append(member.getDosage());
            }
            Medicine display = new Medicine(leader.getId(), leader.getGroupId(), names.toString(), dosages.toString(),
                    leader.getFrequency(), leader.getStartDate(), leader.getEndDate(), true);
            display.setReminders(leader.getReminders()); displays.add(display);
        }
        return displays;
    }

    public boolean deactivateMedicineGroup(long groupId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try { ContentValues inactive = new ContentValues(); inactive.put("is_active", 0);
            db.execSQL("UPDATE " + TABLE_REMINDERS + " SET is_active=0 WHERE medicine_id IN (SELECT id FROM " + TABLE_MEDICINES + " WHERE group_id=?)", new Object[]{groupId});
            int changed = db.update(TABLE_MEDICINES, inactive, "group_id = ?", new String[]{String.valueOf(groupId)});
            db.setTransactionSuccessful(); return changed > 0;
        } finally { db.endTransaction(); }
    }

    public boolean createPendingHistoryForGroup(Medicine leader, long reminderId, long scheduledAt) {
        List<Medicine> group = getMedicineGroup(leader.getGroupId()); boolean inserted = false;
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try { Reminder leaderReminder = getActiveReminder(reminderId); if (leaderReminder == null) return false;
            for (Medicine medicine : group) {
                Reminder matching = findReminderAt(medicine.getReminders(), leaderReminder.getHour(), leaderReminder.getMinute());
                if (matching == null) continue;
                ContentValues values = new ContentValues(); values.put("reminder_id", matching.getId()); values.put("scheduled_at", scheduledAt);
                values.put("medicine_name", medicine.getName()); values.put("dosage", medicine.getDosage()); values.put("status", "PENDING"); values.putNull("taken_at");
                if (db.insertWithOnConflict(TABLE_HISTORY, null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1) inserted = true;
            }
            db.setTransactionSuccessful(); return inserted;
        } finally { db.endTransaction(); }
    }

    public boolean markGroupHistoryTaken(long reminderId, long scheduledAt, long takenAt) { return updateGroupHistory(reminderId, scheduledAt, "TAKEN", takenAt); }
    public boolean markGroupHistoryMissed(long reminderId, long scheduledAt) { return updateGroupHistory(reminderId, scheduledAt, "MISSED", null); }

    private boolean updateGroupHistory(long reminderId, long scheduledAt, String status, Long takenAt) {
        Reminder reminder = getActiveReminder(reminderId); if (reminder == null) return false;
        Medicine medicine = getMedicine(reminder.getMedicineId()); if (medicine == null) return false;
        ContentValues values = new ContentValues(); values.put("status", status); if (takenAt == null) values.putNull("taken_at"); else values.put("taken_at", takenAt);
        String allowedStatus = "MISSED".equals(status) ? " AND status='PENDING'" : " AND status!='TAKEN'";
        String where = "scheduled_at=? AND reminder_id IN (SELECT r.id FROM " + TABLE_REMINDERS + " r JOIN " + TABLE_MEDICINES + " m ON m.id=r.medicine_id WHERE m.group_id=?)" + allowedStatus;
        return getWritableDatabase().update(TABLE_HISTORY, values, where, new String[]{String.valueOf(scheduledAt), String.valueOf(medicine.getGroupId())}) > 0;
    }

    private Reminder findReminderAt(List<Reminder> reminders, int hour, int minute) {
        for (Reminder reminder : reminders) if (reminder.getHour() == hour && reminder.getMinute() == minute) return reminder;
        return null;
    }

    public boolean updateMedicine(Medicine medicine) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = medicineValues(medicine);
            values.put("is_active", 1);
            int changed = db.update(TABLE_MEDICINES, values, "id = ?", new String[]{String.valueOf(medicine.getId())});
            if (changed == 0) return false;

            ContentValues inactive = new ContentValues();
            inactive.put("is_active", 0);
            db.update(TABLE_REMINDERS, inactive, "medicine_id = ?", new String[]{String.valueOf(medicine.getId())});
            saveReminderTimes(db, medicine.getId(), medicine.getReminders());
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public boolean deactivateMedicine(long medicineId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues inactive = new ContentValues();
            inactive.put("is_active", 0);
            db.update(TABLE_REMINDERS, inactive, "medicine_id = ?", new String[]{String.valueOf(medicineId)});
            int changed = db.update(TABLE_MEDICINES, inactive, "id = ?", new String[]{String.valueOf(medicineId)});
            db.setTransactionSuccessful();
            return changed > 0;
        } finally {
            db.endTransaction();
        }
    }

    public Medicine getMedicine(long medicineId) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_MEDICINES, null, "id = ?", new String[]{String.valueOf(medicineId)}, null, null, null)) {
            if (!cursor.moveToFirst()) return null;
            Medicine medicine = medicineFromCursor(cursor);
            medicine.setReminders(getReminders(db, medicineId));
            return medicine;
        }
    }

    public List<Medicine> getActiveMedicines() {
        List<Medicine> medicines = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_MEDICINES, null, "is_active = 1", null, null, null, "name COLLATE NOCASE")) {
            while (cursor.moveToNext()) {
                Medicine medicine = medicineFromCursor(cursor);
                medicine.setReminders(getReminders(db, medicine.getId()));
                medicines.add(medicine);
            }
        }
        return medicines;
    }

    private ContentValues medicineValues(Medicine medicine) {
        ContentValues values = new ContentValues();
        values.put("name", medicine.getName());
        values.put("dosage", medicine.getDosage());
        values.put("frequency", medicine.getFrequency());
        values.put("start_date", medicine.getStartDate());
        if (medicine.getEndDate() == null) values.putNull("end_date");
        else values.put("end_date", medicine.getEndDate());
        values.put("is_active", 1);
        if (medicine.getGroupId() > 0) values.put("group_id", medicine.getGroupId());
        return values;
    }

    private void saveReminderTimes(SQLiteDatabase db, long medicineId, List<Reminder> reminders) {
        for (Reminder reminder : reminders) {
            ContentValues values = new ContentValues();
            values.put("medicine_id", medicineId);
            values.put("hour", reminder.getHour());
            values.put("minute", reminder.getMinute());
            values.put("is_active", 1);
            int changed = db.update(TABLE_REMINDERS, values,
                    "medicine_id = ? AND hour = ? AND minute = ?",
                    new String[]{String.valueOf(medicineId), String.valueOf(reminder.getHour()), String.valueOf(reminder.getMinute())});
            if (changed == 0) db.insertOrThrow(TABLE_REMINDERS, null, values);
        }
    }

    public Reminder getActiveReminder(long reminderId) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_REMINDERS, null,
                "id = ? AND is_active = 1", new String[]{String.valueOf(reminderId)},
                null, null, null)) {
            if (!cursor.moveToFirst()) return null;
            return new Reminder(
                    cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    cursor.getLong(cursor.getColumnIndexOrThrow("medicine_id")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("hour")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("minute")), true);
        }
    }

    public long getGroupIdForReminder(long reminderId) {
        String sql = "SELECT m.group_id FROM " + TABLE_REMINDERS + " r JOIN " + TABLE_MEDICINES +
                " m ON m.id=r.medicine_id WHERE r.id=?";
        try (Cursor cursor = getReadableDatabase().rawQuery(sql, new String[]{String.valueOf(reminderId)})) {
            return cursor.moveToFirst() ? cursor.getLong(0) : -1;
        }
    }

    public List<Reminder> getActiveReminders(long medicineId) {
        return getReminders(getReadableDatabase(), medicineId);
    }

    public boolean createPendingHistory(Medicine medicine, long reminderId, long scheduledAt) {
        ContentValues values = new ContentValues();
        values.put("reminder_id", reminderId);
        values.put("scheduled_at", scheduledAt);
        values.put("medicine_name", medicine.getName());
        values.put("dosage", medicine.getDosage());
        values.put("status", "PENDING");
        values.putNull("taken_at");
        return getWritableDatabase().insertWithOnConflict(
                TABLE_HISTORY, null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1;
    }

    public boolean markHistoryTaken(long reminderId, long scheduledAt, long takenAt) {
        ContentValues values = new ContentValues();
        values.put("status", "TAKEN");
        values.put("taken_at", takenAt);
        return getWritableDatabase().update(TABLE_HISTORY, values,
                "reminder_id = ? AND scheduled_at = ? AND status != 'TAKEN'",
                new String[]{String.valueOf(reminderId), String.valueOf(scheduledAt)}) > 0;
    }

    public int markExpiredPendingAsMissed(long cutoffTime) {
        ContentValues values = new ContentValues();
        values.put("status", "MISSED");
        return getWritableDatabase().update(TABLE_HISTORY, values,
                "status = 'PENDING' AND scheduled_at <= ?",
                new String[]{String.valueOf(cutoffTime)});
    }

    public boolean markHistoryMissed(long reminderId, long scheduledAt) {
        ContentValues values = new ContentValues();
        values.put("status", "MISSED");
        return getWritableDatabase().update(TABLE_HISTORY, values,
                "reminder_id = ? AND scheduled_at = ? AND status = 'PENDING'",
                new String[]{String.valueOf(reminderId), String.valueOf(scheduledAt)}) > 0;
    }

    public MedicineHistory getHistoryOccurrence(long reminderId, long scheduledAt) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_HISTORY, null,
                "reminder_id = ? AND scheduled_at = ?",
                new String[]{String.valueOf(reminderId), String.valueOf(scheduledAt)},
                null, null, null)) {
            return cursor.moveToFirst() ? historyFromCursor(cursor) : null;
        }
    }

    public List<MedicineHistory> getHistoryBetween(long startInclusive, long endExclusive) {
        List<MedicineHistory> history = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_HISTORY, null,
                "scheduled_at >= ? AND scheduled_at < ?",
                new String[]{String.valueOf(startInclusive), String.valueOf(endExclusive)},
                null, null, "scheduled_at")) {
            while (cursor.moveToNext()) history.add(historyFromCursor(cursor));
        }
        return history;
    }

    public List<MedicineHistory> getPendingHistory() {
        List<MedicineHistory> history = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_HISTORY, null, "status = 'PENDING'",
                null, null, null, "scheduled_at")) {
            while (cursor.moveToNext()) history.add(historyFromCursor(cursor));
        }
        return history;
    }

    public int countTakenHistoryBetween(long startInclusive, long endExclusive) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM " + TABLE_HISTORY +
                        " WHERE scheduled_at >= ? AND scheduled_at < ? AND status = 'TAKEN'",
                new String[]{String.valueOf(startInclusive), String.valueOf(endExclusive)})) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    private List<Reminder> getReminders(SQLiteDatabase db, long medicineId) {
        List<Reminder> reminders = new ArrayList<>();
        try (Cursor cursor = db.query(TABLE_REMINDERS, null,
                "medicine_id = ? AND is_active = 1", new String[]{String.valueOf(medicineId)},
                null, null, "hour, minute")) {
            while (cursor.moveToNext()) {
                reminders.add(new Reminder(
                        cursor.getLong(cursor.getColumnIndexOrThrow("id")), medicineId,
                        cursor.getInt(cursor.getColumnIndexOrThrow("hour")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("minute")), true));
            }
        }
        return reminders;
    }

    private Medicine medicineFromCursor(Cursor cursor) {
        int endDateIndex = cursor.getColumnIndexOrThrow("end_date");
        return new Medicine(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.isNull(cursor.getColumnIndexOrThrow("group_id")) ? cursor.getLong(cursor.getColumnIndexOrThrow("id")) : cursor.getLong(cursor.getColumnIndexOrThrow("group_id")),
                cursor.getString(cursor.getColumnIndexOrThrow("name")),
                cursor.getString(cursor.getColumnIndexOrThrow("dosage")),
                cursor.getString(cursor.getColumnIndexOrThrow("frequency")),
                cursor.getString(cursor.getColumnIndexOrThrow("start_date")),
                cursor.isNull(endDateIndex) ? null : cursor.getString(endDateIndex),
                cursor.getInt(cursor.getColumnIndexOrThrow("is_active")) == 1);
    }

    private MedicineHistory historyFromCursor(Cursor cursor) {
        int takenAtIndex = cursor.getColumnIndexOrThrow("taken_at");
        return new MedicineHistory(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getLong(cursor.getColumnIndexOrThrow("reminder_id")),
                cursor.getLong(cursor.getColumnIndexOrThrow("scheduled_at")),
                cursor.getString(cursor.getColumnIndexOrThrow("medicine_name")),
                cursor.getString(cursor.getColumnIndexOrThrow("dosage")),
                cursor.getString(cursor.getColumnIndexOrThrow("status")),
                cursor.isNull(takenAtIndex) ? null : cursor.getLong(takenAtIndex));
    }
}
