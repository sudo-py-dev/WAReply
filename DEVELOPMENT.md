# Development

Use JDK 17 or newer and install Android SDK Platform 37.2. The included Gradle wrapper
pins the build tool. Set `ANDROID_HOME` or configure the SDK in Android Studio.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

For a device test, install the debug APK and save a narrow test rule. Grant notification
access and enable replies. Send a matching message from a second WhatsApp account while
WhatsApp is in the background. Verify delivery, then check a non-matching message,
a message from a configured international phone number, a matching named group,
and a matching message with automatic replies switched off. Leave 30 seconds
between successful sends. Verify a direct-chat rule never replies to a group, that
number rules take priority when WhatsApp provides the sender number, and that a saved
rule from the single-rule version appears in the rule list after updating.
