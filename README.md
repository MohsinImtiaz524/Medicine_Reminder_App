# 💊 Medicine Reminder App (Medicare)

An offline, privacy-first Android application designed to help users manage their medication schedules effortlessly, ensuring doses are never missed.

---

## 🛑 The Problem

Managing daily medications can be challenging and stressful, especially for individuals with complex medical regimens, multiple daily dosages, or chronic conditions:
- **Memory Lapses:** It is easy to forget whether a pill was taken or missed, leading to missed doses or accidental double-dosings.
- **Complex Schedules:** Tracking different medicines with varying frequencies (once daily, multiple specific times) and date ranges is difficult with standard alarm apps.
- **Privacy & Connectivity Issues:** Many existing reminder apps require user accounts, cloud syncing, internet connectivity, or intrusive tracking, raising privacy concerns and failing when offline.
- **Alarm Unreliability:** Standard notifications often get dismissed or missed in silent/Do Not Disturb modes or aggressive battery optimization states without urgent persistent alerting.

---

## 💡 Our Solution

The **Medicine Reminder App** is a robust, local-first Android application built to solve medication management friction with zero cloud dependency:
- **Smart Scheduling & Alarms:** Add medicines with custom dosages, multiple reminder times per day, flexible frequencies (Once / Daily), and optional start/end dates.
- **Urgent Alarms & Snooze:** When a dose is due, the app triggers a foreground ringtone service with custom audio or default alert tones, accompanied by a full-screen notification and Alarm Activity offering **Mark as Taken** and **5-minute Snooze** options.
- **Comprehensive History Tracking:** Automatically records dose statuses (**Pending**, **Taken**, or **Missed**) with date filters to review adherence over time.
- **Customizable Audio:** Choose and preview custom alarm sound files, which are securely copied into app-private storage.
- **100% Offline & Private:** Operates entirely on-device using SQLite. No login, no cloud sync, no tracking, and no external API calls required.

---

## 🛠️ Tech Stack

- **Language:** Java (JDK 11)
- **UI & Layouts:** XML Layouts, Material Design 3 Components (`com.google.android.material:material`), RecyclerView, ConstraintLayout
- **Local Storage:** SQLite (`SQLiteOpenHelper`) with relational tables (`medicines`, `reminders`, `medicine_history`)
- **Background Processing & Alarms:** 
  - `AlarmManager` (Exact alarms support)
  - `BroadcastReceiver` (`AlarmReceiver`, `BootReceiver`, `NotificationActionReceiver`)
  - `Foreground Service` (`AlarmRingtoneService` for active alarm sound playback)
  - `NotificationManager` (Notification channels with high importance)
- **Architecture:** Traditional Android Activities, Adapters, Helpers, and Services following clean separation of concerns and optimized performance.

---

## 🚀 How to Install & Run

### Prerequisites
- **Android Studio:** Ladybug, Jellyfish, or newer.
- **Android SDK:** Compile SDK 37, Min SDK 31 (Android 12+).
- **Device / Emulator:** An Android device running Android 12 (API 31) or higher, or an Android Virtual Device (AVD).

### Installation Steps

1. **Clone or Download the Project:**
   Download or clone the repository to your local machine.

2. **Open in Android Studio:**
   - Launch Android Studio.
   - Click **File > Open** and select the `Medicine_Reminder_App` root folder.

3. **Sync Project with Gradle:**
   - Android Studio will automatically prompt you to sync Gradle files. If not, click **File > Sync Project with Gradle Files**.

4. **Run the App:**
   - Connect an Android device via USB (with USB Debugging enabled) or start an emulator from the Device Manager.
   - Click the **Run** (green play triangle) button in the top toolbar or press `Shift + F10`.
   - Select your target device and let Android Studio build, install, and launch the app.
