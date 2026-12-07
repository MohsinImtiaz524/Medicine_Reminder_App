Metadata
name
medicine-reminder
description
Follow these requirements when implementing or editing any phase of the Java/XML Android Medicine Reminder project.
Medicine Reminder — Project Skill
1. Project requirements
Offline Android app using Java, XML and SQLite.
Screens: Home, Add/Edit Medicine and History.
Add, view, edit and delete medicines with name, dosage, multiple reminder times, Once/Daily frequency, start date and optional end date.
Scheduled notifications with sound and vibration, Mark as Taken, five-minute snooze and medicine history.
No login, Firebase, external APIs or AI. A foreground ringtone service is allowed only while a due medicine alarm is actively waiting for Taken or Snooze; it must stop immediately after either action and must not become an unbounded background process.
2. Coding standards
Use simple Java logic, meaningful names, short methods and clear comments where needed.
Use advanced logic only when necessary for alarms, permissions, background events and data consistency.
Use Activities, RecyclerView, SQLiteOpenHelper and small helper classes. Avoid unnecessary libraries, MVVM and complex architecture.
Organize Java files into activities, models, adapters, database, helpers and receivers. Keep XML resources organized and reusable.
Preserve the existing package, Gradle configuration and working functionality. Use minimum API 26 for a new project.
Validate inputs, handle errors, avoid duplicate code and keep database work responsive.
3. UI design
Clean light healthcare theme with Roboto, white cards and teal accents.
Colors: primary #0D9488, dark teal #115E59, background #F8FAFC, cards #FFFFFF, text #1E293B, secondary text #64748B, border #E2E8F0, selected background #E6F5F2, success #16A34A, warning #D97706, error #DC2626.
Use 16dp screen padding, consistent 8–24dp spacing, 16dp card corners, 12dp button/input corners and 48dp minimum touch targets. Use dark teal for white-text buttons.
Titles 22–24sp, headings 16–18sp, body 14–16sp. Ensure readable contrast, labels and scrollable forms.
Bottom navigation: Home, Add, History; icon above text, rounded backgrounds, slightly raised active item with a dot below.
Home: today's progress, medicine cards, edit/delete, empty state, and an Alarm Sound control that chooses a custom audio file, previews it, copies it into app-private storage when saved, or restores the built-in res/raw default tone. Add/Edit: reuse one vertically scrollable form with date/time pickers and an always-reachable Save button. History: date filter and actual dose records.
Keep all colors, strings, dimensions and styles in reusable XML resources. No unnecessary decoration.
4. Database
Use SQLiteOpenHelper with three related tables:

medicines: id, name, dosage, frequency, start_date, end_date, is_active.
reminders: id, medicine_id, hour, minute, is_active.
medicine_history: id, reminder_id, scheduled_at, medicine_name, dosage, status, taken_at.
Use foreign keys, parameterized queries, transactions for related writes and unique history records per reminder and occurrence. Prevent duplicate reminder times and invalid dates. Preserve history snapshots and existing data; deactivate deleted medicines when needed.

Multiple medicines may share one schedule through a nullable `group_id` on `medicines`. Existing rows migrate with `group_id = id`, so no data is removed and the project still uses only the same three tables. Store matching reminder rows for every group member so history remains separate, but schedule Android alarms only for the active group leader. Editing a group may add, update or deactivate individual medicines; it must not delete history.

5. Reminder functionality
Use AlarmManager, PendingIntent, BroadcastReceiver, NotificationManager/NotificationChannel, a dedicated Alarm Activity and a narrowly scoped media-playback foreground service. Schedule the next valid local occurrence, not a continuous timer or polling loop.
Use unique alarm IDs and exact alarms when permitted. Handle Android 12+ exact alarm access and Android 13+ notification permission; show a clear warning when reminders cannot be scheduled or displayed.
At the scheduled time, verify the medicine is active, start the foreground alarm service, play the app-private custom audio or built-in res/raw fallback in a loop, show medicine name/dosage/time in an urgent notification, and schedule the next daily occurrence independently. Request the Alarm Activity immediately only where Android permits; the full-screen notification remains the supported launch path and heads-up fallback. The notification contains no action buttons; tapping it reopens the same Alarm Activity without restarting the occurrence. Respect start/end dates; Once reminders do not repeat.
Cancel/reschedule alarms when medicines change. Restore eligible reminders after reboot and reconcile time, time-zone and permission changes.
The Alarm Activity shows Mark as Taken and Snooze. Taken confirms the matching occurrence, stops the foreground service, cancels the matching notification/snooze and dismisses the screen. Snooze stops the service and delays the same original occurrence five minutes without changing the daily schedule. Closing or minimizing the Alarm Activity does not stop its active foreground service. Prevent duplicate alarms, services, notifications and history.
History statuses: Pending, Taken, Missed (not confirmed within 60 minutes). Never mark a dose taken automatically or invent past records.
Handle SCHEDULE_EXACT_ALARM, POST_NOTIFICATIONS, USE_FULL_SCREEN_INTENT and foreground-service restrictions honestly. Declare the mediaPlayback foreground-service type and its permissions. Reminders are best effort and depend on permissions, DND, volume, device settings and power state. Do not promise guaranteed delivery or override system settings.
6. Implementation phases
Project setup, UI and navigation.
SQLite database and medicine CRUD.
Alarm scheduling, notifications and sound.
Daily recurrence, restart restoration, Taken, Snooze and history.
Code review, error fixes, UI polish and README.
7. Codex workflow
Inspect existing files before making changes. Implement only the requested phase.
Do not run Gradle, build or launch the app, start an emulator, or execute tests. The user will do these manually in Android Studio.
Review code for obvious errors without executing it. After each phase, summarize changed files, remaining limitations and manual verification steps in simple English.
Fix errors reported by the user. Never claim a build or test passed without ev
