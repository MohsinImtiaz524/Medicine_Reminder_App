
package com.example.medicine_reminder_app.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.RecyclerView;

import com.example.medicine_reminder_app.R;
import com.example.medicine_reminder_app.models.Medicine;
import com.example.medicine_reminder_app.models.Reminder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MedicineAdapter
        extends RecyclerView.Adapter<MedicineAdapter.MedicineViewHolder> {

    public interface MedicineActionListener {
        void onEdit(Medicine medicine);
        void onDelete(Medicine medicine);
    }

    private final List<Medicine> medicines = new ArrayList<>();

    private final Map<Long, List<Medicine>> medicineGroups =
            new HashMap<>();

    private final MedicineActionListener listener;

    public MedicineAdapter(MedicineActionListener listener) {
        this.listener = listener;
    }

    public void setMedicines(List<Medicine> items) {
        medicines.clear();
        medicines.addAll(items);
        medicineGroups.clear();
        notifyDataSetChanged();
    }

    public void setMedicines(
            List<Medicine> items,
            Map<Long, List<Medicine>> groups) {

        medicines.clear();
        medicines.addAll(items);

        medicineGroups.clear();
        medicineGroups.putAll(groups);

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MedicineViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_medicine, parent, false);

        return new MedicineViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull MedicineViewHolder holder,
            int position) {

        Medicine medicine = medicines.get(position);

        holder.bind(
                medicine,
                medicineGroups.get(medicine.getGroupId()),
                listener
        );
    }

    @Override
    public int getItemCount() {
        return medicines.size();
    }

    static class MedicineViewHolder
            extends RecyclerView.ViewHolder {

        private final TextView name;
        private final TextView dosage;
        private final TextView times;
        private final TextView schedule;
        private final TextView frequency;

        private final View membersSection;
        private final LinearLayout membersContainer;
        private final ImageButton menuButton;

        MedicineViewHolder(@NonNull View view) {
            super(view);

            name = view.findViewById(R.id.medicineName);
            dosage = view.findViewById(R.id.medicineDosage);
            times = view.findViewById(R.id.medicineTimes);
            schedule = view.findViewById(R.id.medicineSchedule);
            frequency = view.findViewById(R.id.medicineFrequency);

            membersSection =
                    view.findViewById(R.id.medicineMembersSection);

            membersContainer =
                    view.findViewById(R.id.medicineMembersContainer);

            menuButton =
                    view.findViewById(R.id.buttonMedicineMenu);
        }

        void bind(
                Medicine medicine,
                List<Medicine> members,
                MedicineActionListener listener) {

            Context context = itemView.getContext();

            // Clear recycled medicine rows.
            membersContainer.removeAllViews();

            if (members != null && members.size() > 1) {

                // Multiple medicines in one schedule.
                name.setText(R.string.medicine_schedule_title);

                dosage.setText(
                        context.getResources().getQuantityString(
                                R.plurals.medicine_group_count,
                                members.size(),
                                members.size()
                        )
                );

                membersSection.setVisibility(View.VISIBLE);

                for (Medicine member : members) {

                    View row = LayoutInflater.from(context)
                            .inflate(
                                    R.layout.item_medicine_member,
                                    membersContainer,
                                    false
                            );

                    TextView memberName =
                            row.findViewById(R.id.memberName);

                    TextView memberDosage =
                            row.findViewById(R.id.memberDosage);

                    memberName.setText(member.getName());
                    memberDosage.setText(member.getDosage());

                    membersContainer.addView(row);
                }

            } else {

                // Single medicine or existing display fallback.
                membersSection.setVisibility(View.GONE);

                Medicine display =
                        members != null && members.size() == 1
                                ? members.get(0)
                                : medicine;

                name.setText(display.getName());
                dosage.setText(display.getDosage());
            }

            // Existing reminder times.
            times.setText(
                    formatTimes(context, medicine.getReminders())
            );

            // Display frequency.
            String frequencyValue = medicine.getFrequency();

            if ("DAILY".equalsIgnoreCase(frequencyValue)) {
                frequency.setText(R.string.daily);
            } else if ("ONCE".equalsIgnoreCase(frequencyValue)) {
                frequency.setText(R.string.once);
            } else {
                frequency.setText(frequencyValue);
            }

            // Format dates for presentation only.
            String startDate =
                    formatDate(medicine.getStartDate());

            String range = medicine.getEndDate() == null
                    ? context.getString(
                    R.string.schedule_from,
                    startDate
            )
                    : context.getString(
                    R.string.schedule_range,
                    startDate,
                    formatDate(medicine.getEndDate())
            );

            schedule.setText(range);

            // Existing Edit and Delete functionality.
            menuButton.setOnClickListener(view -> {

                PopupMenu popupMenu =
                        new PopupMenu(context, menuButton);

                popupMenu.getMenu().add(
                        0, 1, 0, R.string.edit_medicine
                );

                popupMenu.getMenu().add(
                        0, 2, 1, R.string.delete_medicine
                );

                popupMenu.setOnMenuItemClickListener(item -> {

                    if (item.getItemId() == 1) {
                        listener.onEdit(medicine);
                        return true;
                    }

                    if (item.getItemId() == 2) {
                        listener.onDelete(medicine);
                        return true;
                    }

                    return false;
                });

                popupMenu.show();
            });
        }

        private String formatDate(String date) {

            if (date == null || date.isEmpty()) {
                return "";
            }

            try {
                return LocalDate.parse(date).format(
                        DateTimeFormatter.ofPattern(
                                "d MMM yyyy",
                                Locale.getDefault()
                        )
                );
            } catch (RuntimeException error) {
                return date;
            }
        }

        private String formatTimes(
                Context context,
                List<Reminder> reminders) {

            List<String> formatted = new ArrayList<>();

            for (Reminder reminder : reminders) {

                Calendar time = Calendar.getInstance();

                time.set(
                        Calendar.HOUR_OF_DAY,
                        reminder.getHour()
                );

                time.set(
                        Calendar.MINUTE,
                        reminder.getMinute()
                );

                formatted.add(
                        android.text.format.DateFormat
                                .getTimeFormat(context)
                                .format(time.getTime())
                );
            }

            return android.text.TextUtils.join(
                    "  •  ", formatted
            );
        }
    }
}
