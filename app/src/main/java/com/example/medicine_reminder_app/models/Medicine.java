package com.example.medicine_reminder_app.models;

import java.util.ArrayList;
import java.util.List;

public class Medicine {
    private long id;
    private long groupId;
    private final String name;
    private final String dosage;
    private final String frequency;
    private final String startDate;
    private final String endDate;
    private final boolean active;
    private List<Reminder> reminders = new ArrayList<>();

    public Medicine(String name, String dosage, String frequency, String startDate, String endDate) {
        this(0, name, dosage, frequency, startDate, endDate, true);
    }
    public Medicine(long id, String name, String dosage, String frequency, String startDate, String endDate, boolean active) {
        this.id = id; this.name = name; this.dosage = dosage; this.frequency = frequency;
        this.startDate = startDate; this.endDate = endDate; this.active = active;
    }
    public Medicine(long id, long groupId, String name, String dosage, String frequency, String startDate, String endDate, boolean active) {
        this(id, name, dosage, frequency, startDate, endDate, active); this.groupId = groupId;
    }
    public long getId() { return id; }
    public long getGroupId() { return groupId > 0 ? groupId : id; }
    public String getName() { return name; }
    public String getDosage() { return dosage; }
    public String getFrequency() { return frequency; }
    public String getStartDate() { return startDate; }
    public String getEndDate() { return endDate; }
    public boolean isActive() { return active; }
    public List<Reminder> getReminders() { return reminders; }
    public void setId(long id) { this.id = id; }
    public void setGroupId(long groupId) { this.groupId = groupId; }
    public void setReminders(List<Reminder> reminders) { this.reminders = reminders; }
}
