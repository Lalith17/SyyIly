# SyyIly

SyyIly is an open-source Android app for rule-based custom notification sounds.
It is designed to work offline and does not use a backend, cloud service, login,
or analytics.

## Current status

The project contains a Jetpack Compose home screen, a temporary notification
monitoring test screen, and a local rule dashboard/editor backed by Room. Rules
and their condition trees are stored on-device. Rule evaluation uses ordered
first-match-wins: enabled rules are checked from top to bottom, and checking
stops at the first matching rule. Rules can store a custom sound selected from
the Android document picker, and the rule editor can preview it locally. Sound
files remain on the device; no storage permission or network upload is used.
The custom sound feature is preview-only and is not yet connected to notification
matching or playback. Android may still play the original notification sound.

To test notification capture, open **Monitor** from the home screen and grant
SyyIly Notification Access in Android Settings. Use **Chat**, **Email**, or
**Reminder** under **Send a mock notification** to post sample Android
notifications, or trigger one from another app. Android 13 and later may ask
for permission to show notifications. Captured notifications are
shown in memory only, limited to the 50 most recent items, and are not logged,
saved to disk, or transmitted. Android and individual apps may hide or omit
notification fields; sender information is best-effort and varies by app. The
listener observes notifications after they are posted and does not change or
silence the original notification sound.

## Project structure

- `app/src/main/java/com/syyily/app/MainActivity.kt` starts the Compose UI.
- `app/src/main/java/com/syyily/app/ui/home/` contains the home screen, UI state,
  and ViewModel.
- `app/src/main/java/com/syyily/app/ui/theme/` contains the Material 3 color
  palette and theme.
- `app/src/main/java/com/syyily/app/service/` receives notification callbacks.
- `app/src/main/java/com/syyily/app/domain/` defines captured-notification data,
  the repository contract, and the future rule-matching boundary.
- `app/src/main/java/com/syyily/app/data/notification/` contains the temporary
  in-memory repository.
- `app/src/main/java/com/syyily/app/data/rules/` contains Room entities, DAO,
  database, repository, and condition-tree mapping.
- `app/src/main/java/com/syyily/app/ui/rules/` contains the rule dashboard,
  editor, and ViewModels.
- `app/src/main/java/com/syyily/app/ui/monitoring/` contains the monitoring
  screen and its ViewModel.
- `app/schemas/` contains the exported Room database schema used to track
  future database migrations.

## Build and run

Open the project in Android Studio and let Gradle sync. Connect an Android
device with USB debugging enabled, select it in Android Studio, and press
**Run**. You can also build a debug APK from a terminal with:

```shell
./gradlew assembleDebug
```

On Windows, use `gradlew.bat assembleDebug`.

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE).
