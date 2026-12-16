# DrinkPace

An Android-first hydration reminder app built with Kotlin, Jetpack Compose, Jetpack Glance, and local DataStore persistence.

## What is included

- First-run setup for a daily goal and waking hours, followed by an editable AMOLED-black dashboard.
- Morning, Noon, and Evening intake bars. Each block receives a share of the daily goal based on its active duration.
- One local Preferences DataStore repository shared by Compose, the Glance widget, reminders, and notification actions.
- A resizable Glance home widget with +200 ml, +500 ml, Undo, and a Dorm Mode toggle.
- AlarmManager reminders with normal and Dorm Mode intervals, notification actions, a snooze action, boot/time-change rescheduling, and a local-midnight refresh.
- Separate `data`, `domain`, `ui`, `widget`, and `notifications` packages inside the installable `app` module.

DrinkPace is a tracking and reminder tool. The daily target is a configurable user preference, not a medical recommendation.

## Build an APK

Requirements: Android Studio with Android SDK Platform 36, JDK 17, and Gradle 8.13.

1. Open the `drinkpace-android` folder in Android Studio, or open a terminal in that folder.
2. The Gradle wrapper distribution is pinned in `gradle/wrapper/gradle-wrapper.properties`. If the wrapper scripts are not present yet, generate them once with an installed Gradle 8.13: `gradle wrapper --gradle-version 8.13`.
3. Build a debug APK from the project folder:

   ```shell
   ./gradlew assembleDebug
   ```

   On Windows PowerShell, use `./gradlew.bat assembleDebug`.

4. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`. In Android Studio, use **Build > Build Bundle(s) / APK(s) > Build APK(s)** after Gradle sync.

For a release APK, configure a signing key in Android Studio's **Build > Generate Signed Bundle / APK** flow; do not commit signing credentials.

## Project layout

```text
app/src/main/java/com/drinkpace/app/
  data/           Preferences DataStore implementation
  domain/         hydration models, time blocks, and repository contract
  notifications/  AlarmManager scheduling and notification receivers/actions
  ui/             Compose setup, dashboard, and AMOLED theme
  widget/         Glance widget and direct action callbacks
```

## Reminder behavior

Normal Mode starts at 105 minutes (adjustable from 90–120). Dorm Mode starts at 40 minutes (adjustable from 30–60) and is rescheduled only while the active time block remains below its allocated goal. Android notification permission is requested from the app's Reminders section. Exact-alarm access can be granted there as well; when Android does not allow exact alarms, the app falls back to an inexact idle-safe alarm.

Project setup in progress.

An Android-first hydration reminder app built with Kotlin, Jetpack Compose, Jetpack Glance, and local DataStore persistence.
