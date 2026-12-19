# SyyIly

SyyIly is an open-source Android app for rule-based custom notification sounds.
It is designed to work offline and does not use a backend, cloud service, login,
or analytics.

## Current status

The app has three bottom tabs: **Home**, **Rules**, and **History**. Home links
to the rule list and the **Sound library**. Rules and their condition trees are
stored on-device in Room (database version 1). Rule evaluation uses ordered
first-match-wins: enabled rules are checked from top to bottom, and checking
stops at the first matching rule. Rules can be reordered with the ↑ and ↓
buttons. When a captured notification matches an enabled rule, SyyIly plays the
rule's custom sound, or the default sound if the rule has none. The rule editor
can preview a sound locally.

Sounds come from three places:
- Seven built-in sounds (Chime, Bell, Ping, Pop, Pulse, Harp, Drop). They never
  need document permission.
- Files picked with the Android document picker. Each file is saved to the
  sound library with a persistable URI permission.
- A default sound, set under **Sound library**.

Sound files remain on the device; no storage permission or network upload is
used. Android may still play the original notification sound.

Rule conditions:
- **Text**: matches the app, sender, title, or text field using equals, contains,
  starts with, ends with, or a regular expression. Matching can be case-sensitive.
- **Word/character count**: compares the word or character count of a field
  with equals, greater than, or less than.
- **Category**: matches the notification's Android category, for example `msg`,
  `email`, or `reminder`.
- **Time window**: `HH:mm-HH:mm`. The end time is not included, and a start
  later than the end wraps past midnight.
- **AND / OR groups**: combine conditions. Groups can be nested.

Add conditions from the rule editor's condition menu. Rules can be exported to
a JSON file and imported again from the Rules screen. Imported rules are
validated before they are saved, and any rule that is skipped is listed in the
import message.

The **History** tab has two parts:
- A list of captured notifications. Notifications that matched a rule show a
  check mark and `Matched: <rule name>`. Opening one shows the app, time, title,
  text, sender, and category as the notification bar would show them, plus
  which conditions matched and the evidence for each.

Captured notifications and rule matches are kept in memory only, limited to the
50 most recent items each. They are not logged, saved to disk, or transmitted.
Group summary notifications are ignored to avoid duplicates.

To test notification capture, open **History** and grant SyyIly Notification
Access in Android Settings. Android and individual apps may hide or omit notification
fields; sender information is best-effort and varies by app. The listener
observes notifications after they are posted and does not change or silence the
original notification sound.

## Project structure

- `app/src/main/java/com/syyily/app/MainActivity.kt` starts the Compose UI and
  switches between screens.
- `app/src/main/java/com/syyily/app/ui/home/` contains the home screen, UI state,
  and ViewModel.
- `app/src/main/java/com/syyily/app/ui/navigation/` contains the bottom
  navigation bar (Home, Rules, History).
- `app/src/main/java/com/syyily/app/ui/theme/` contains the Material 3 color
  palette and theme.
- `app/src/main/java/com/syyily/app/ui/rules/` contains the rule dashboard,
  editor, and ViewModels.
- `app/src/main/java/com/syyily/app/ui/monitoring/` contains the History screen
  (captured notifications and test-notification buttons) and its ViewModel.
- `app/src/main/java/com/syyily/app/ui/sound/` contains the sound library
  screen, sound picker, and ViewModel.
- `app/src/main/java/com/syyily/app/service/` contains the notification listener
  service, which matches rules and plays sounds.
- `app/src/main/java/com/syyily/app/domain/` contains captured-notification and
  match models, repository contracts, the rule model, rule matching, validation,
  and JSON import/export (`RuleTransfer`, `SimpleJson`).
- `app/src/main/java/com/syyily/app/data/rules/` contains Room entities, DAO,
  database, repository, and condition-tree mapping.
- `app/src/main/java/com/syyily/app/data/notification/` contains the in-memory
  captured-notification and rule-match history repositories (50 items each).
- `app/src/main/java/com/syyily/app/data/sound/` contains sound playback, audio
  focus, the sound library, bundled sounds, and document URI resolution.
- `app/src/main/res/raw/` contains the seven built-in sound files.
- `app/schemas/` contains the exported Room database schema used to track
  future database migrations.
- `docs/FEATURE_PLAN.md` tracks the feature phases and their status.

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
