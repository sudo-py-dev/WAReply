# Development

Use JDK 17 or newer and install Android SDK Platform 37.2. The included Gradle wrapper
pins the build tool. Set `ANDROID_HOME` or configure the SDK in Android Studio.

```sh
./gradlew :app:testGithubDebugUnitTest :app:lintGithubDebug :app:assembleGithubDebug
```

There are three flavors with the same features, including online replies: `github` (also
in-app updates from GitHub releases), `fdroid` and `play` (updates come from the store). Voice input on the AI draft page
uses Android's `SpeechRecognizer`, with no library: `fdroid` sets `ON_DEVICE_SPEECH` and uses only the on-device recognizer
(Android 12 and later), `github` and `play` use the phone's default speech service. Task names include the flavor, for example
`assembleFdroidRelease`. Release builds are signed when `WAREPLY_KEYSTORE_PASSWORD` or an
untracked `keystore.password` file and `release.keystore` exist; never commit either.
Push a tag `v<versionName>` to run the release workflow, which publishes
`WAReply-<version>.apk` with its `.sha256` file, the names the updater looks for.

The code is in `app/src/main/java/com/wareply/app`:

| Folder | What is in it |
| --- | --- |
| `rules` | The rule model, matching, times, reply texts, storage and backup files. No screens and no network code. |
| `service` | The notification listener (`ReplyListener`) and its parts: reading a notification, stop words, online answers, sending, waiting replies and alerts. |
| `web` | Online replies: web address, AI, Dialogflow and sheets, and the AI that drafts rules. |
| `stats` | Daily counts and counts for each rule. |
| `update` | Release checks and downloads from GitHub. Pure version logic is in `Releases.kt`. |
| `automation` | Broadcasts to and from apps like Tasker. |
| `secret` | Encrypts keys with the Android Keystore. |
| `crash`, `check`, `battery` | The crash report, the "Doesn't work?" check and battery steps for each phone brand. |
| `ui` | The view model, page state and main tabs, with one folder for each area: `home`, `editor`, `wizard`, `draft`, `settings`, `stats` and `help`. |
| `ui/components`, `ui/theme` | Parts and sizes that every screen shares. They never use a feature folder. |

Settings classes sit beside their feature (`ReplyPrefs`, `AiPrefs`, `DialogflowPrefs`, `UpdatePrefs`, `AutomationPrefs`, and
`AppPrefs` for the look) and share one preference file. `SavedSettingsTest` guards the saved keys.

Backup files are untrusted input: they are size-limited and cleaned like stored rules. `TranslationsTest` fails when a language is missing a key,
has an empty string or uses different placeholders than English.

## Testing with fake messages

The [AutoResponder parity checklist](docs/autoresponder-parity.md) maps the reference features
to WAReply behavior and lists the scenarios that need device verification.

On a personal phone, use a separate debug installation for reply testing. The test app
(`.fakechat`) has its own storage and answers only synthetic chats, so it never touches your
real rules or replies to a real person. Approve the USB install prompt on the phone if
Android displays one.

```sh
./gradlew -PisolatedFakeChat=true :app:assembleGithubDebug
adb install -r app/build/outputs/apk/github/debug/app-github-debug.apk
```

Give **WAReply Fake Chat Test** notification access, add rules, then send messages from
**Settings > Developer > Send a fake message**. Replies appear in the fake chat's notification.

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

## Notification and listener edge cases

Use the isolated fake chat for listener and delayed-reply tests. Its synthetic messages are posted
by the test app itself, so blocking all notifications for that package also blocks the test input.
Use a separate WhatsApp test account to verify WAReply's posting permission independently.

| Scenario | Expected behavior |
| --- | --- |
| Android 13+: allow WAReply to post notifications and turn on automation | The silent Background replies notification appears and remains after returning to the launcher. Tap it to reopen the app. Turning off automation or revoking listener access removes it. |
| Deny WAReply's posting permission or block its background status channel | Home and Settings lead to Android notification settings. No foreground status service is kept running, but the Android-bound listener can still reply. |
| Block only the delayed-reply channel | The Send now and Cancel notification buttons are unavailable. Eligible WhatsApp messages and the background status notification still work. |
| Reopen with granted access while the listener is binding | Home shows Connecting if automation is on, or Automation is off if it is off. A prolonged disconnect gets its own retry action, distinct from an actual missing grant. |
| Revoke notification access while a delayed or online reply is waiting | Queued work from that listener connection is discarded. Pending alerts and history reservations are cleared on disconnect. |
| Grant access again or reconnect after a process restart | Checkup updates when Android connects. Test with a fresh message. The listener skips messages from before the connection. |
| Block WhatsApp notifications at app or chat level | If WhatsApp posts no notification, WAReply has nothing to process. Checkup explains what to verify in Android and WhatsApp. Repeat for WhatsApp Business if installed. |
| Cancel a WhatsApp notification action while a reply is delayed | If Android withdraws the action, the log reports an unavailable Reply action and no successful reply is recorded. |
| Force-stop WAReply with a reply waiting | The in-memory queue is lost. Reopen WAReply, confirm notification access, and test with a fresh message. |

The Android 14+ foreground service uses the `specialUse` type for user-enabled background
auto-replies. Declare that use in the Play Console before distributing a build on Google Play.
