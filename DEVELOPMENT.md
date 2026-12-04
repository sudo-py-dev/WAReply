# Development

Use JDK 17 or newer and install Android SDK Platform 37.2. The included Gradle wrapper
pins the build tool. Set `ANDROID_HOME` or configure the SDK in Android Studio.

```sh
./gradlew :app:testGithubDebugUnitTest :app:lintGithubDebug :app:assembleGithubDebug
```

There are three flavors: `github` (internet access for in-app updates from GitHub releases),
`fdroid` and `play` (no internet permission). Task names include the flavor, for example
`assembleFdroidRelease`. Release builds are signed when `WAREPLY_KEYSTORE_PASSWORD` or an
untracked `keystore.password` file and `release.keystore` exist; never commit either.
Push a tag `v<versionName>` to run the release workflow, which publishes
`WAReply-<version>.apk` with its `.sha256` file, the names the updater looks for.

The code lives in five packages: `rules` (model, matching engine, storage and backup
files; no UI), `stats` (daily and per-rule counts), `service` (the notification listener
that sends replies), `update` (GitHub release checks; pure version logic in `Releases.kt`)
and `ui` (Compose screens, theme and the view model). Backup files
are untrusted input: they are size-limited and cleaned like stored rules. `TranslationsTest` fails when a language is missing a key,
has an empty string or uses different placeholders than English.

## Testing with fake messages

The [AutoResponder parity checklist](docs/autoresponder-parity.md) maps the reference features
to WAReply behavior and lists the scenarios that need device verification.

On a personal phone, use a separate debug installation for the full reply suite.
The test app has its own storage and accepts only synthetic chats. The script temporarily
grants this app notification access, seeds its rules, and revokes access on exit.
Approve the USB install prompt on the phone if Android displays one.

```sh
./gradlew -PisolatedFakeChat=true :app:assembleGithubDebug
adb install -r app/build/outputs/apk/github/debug/app-github-debug.apk
python3 scripts/fake_chat_phone_test.py
```

The suite sends messages with WAReply in the background. It checks matching modes, chat
filters, schedules, delayed and multiple replies, welcome messages, pauses, and follow-ups.
It takes about two minutes, including a deliberate wait for a follow-up to expire.

Debug builds answer only a built-in fake chat while **Settings > Developer > Fake chat
only** is on (the default), so testing on a personal phone never replies to a real person.
Grant notification access, turn on automatic replies, then send a fake message from
**Settings > Send a fake message**, or from a computer:

```sh
adb shell pm grant com.wareply.app android.permission.POST_NOTIFICATIONS
adb shell am broadcast -a com.wareply.app.debug.FAKE_MESSAGE -n com.wareply.app/.debug.FakeChatReceiver --es sender "Dana Levi" --es text "hello"
adb shell am broadcast -a com.wareply.app.debug.FAKE_MESSAGE -n com.wareply.app/.debug.FakeChatReceiver --es sender "Omer" --es group "Family" --es text "menu"
adb logcat -s WAReplyFakeChat
```

The reply appears in the fake chat's notification and in logcat. Add `--es number +972501234567`
to test number lists. Release builds contain none of this.

## Testing with real WhatsApp

Turn off **Fake chat only** in a debug build, or use a release build. Install the APK and save a narrow keyword rule. Grant
notification access and enable replies. Send a matching message from a second WhatsApp
account while WhatsApp is in the background. Verify delivery, then check a non-matching
message, a rule limited to one contact or group, a first-message rule (answers once),
several replies sent in order, a delay, a pause, and a matching message with automatic
replies switched off. For follow-ups, save a menu rule with a follow-up for "1", send the
menu keyword, then "1" (answered), and "1" again after the time limit (not answered).
Leave 5 seconds between messages in the same chat. Then open **Statistics** and check
that the counts went up, back up the rules, delete one, and restore with both Replace
and Add.
