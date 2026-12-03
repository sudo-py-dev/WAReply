# Development

Use JDK 17 or newer and install Android SDK Platform 37.2. The included Gradle wrapper
pins the build tool. Set `ANDROID_HOME` or configure the SDK in Android Studio.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The code lives in three packages: `rules` (model, matching engine, storage; no UI),
`service` (the notification listener that sends replies) and `ui` (Compose screens,
theme and the view model). `TranslationsTest` fails when a language is missing a key,
has an empty string or uses different placeholders than English.

For a device test, install the debug APK and save a narrow keyword rule. Grant
notification access and enable replies. Send a matching message from a second WhatsApp
account while WhatsApp is in the background. Verify delivery, then check a non-matching
message, a rule limited to one contact or group, a first-message rule (answers once),
several replies sent in order, a delay, a pause, and a matching message with automatic
replies switched off. For follow-ups, save a menu rule with a follow-up for "1", send the
menu keyword, then "1" (answered), and "1" again after the time limit (not answered).
Leave 5 seconds between messages in the same chat.
