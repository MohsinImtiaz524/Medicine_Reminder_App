package com.example.medicine_reminder_app.models;

public class Reminder {
    private long id;
    private long medicineId;
    private final int hour;
    private final int minute;
    private final boolean active;

    public Reminder(int hour, int minute) { this(0, 0, hour, minute, true); }
    public Reminder(long id, long medicineId, int hour, int minute, boolean active) {
        this.id = id; this.medicineId = medicineId; this.hour = hour; this.minute = minute; this.active = active;
    }
    public long getId() { return id; }
    public long getMedicineId() { return medicineId; }
    public int getHour() { return hour; }
    public int getMinute() { return minute; }
    public boolean isActive() { return active; }
    public void setId(long id) { this.id = id; }
    public void setMedicineId(long medicineId) { this.medicineId = medicineId; }
}
