package com.example.medicine_reminder_app.models;

public class MedicineHistory {
    private final long id, reminderId, scheduledAt;
    private final String medicineName, dosage, status;
    private final Long takenAt;
    public MedicineHistory(long id, long reminderId, long scheduledAt, String medicineName, String dosage, String status, Long takenAt) {
        this.id = id; this.reminderId = reminderId; this.scheduledAt = scheduledAt;
        this.medicineName = medicineName; this.dosage = dosage; this.status = status; this.takenAt = takenAt;
    }
    public long getId() { return id; }
    public long getReminderId() { return reminderId; }
    public long getScheduledAt() { return scheduledAt; }
    public String getMedicineName() { return medicineName; }
    public String getDosage() { return dosage; }
    public String getStatus() { return status; }
    public Long getTakenAt() { return takenAt; }
}
