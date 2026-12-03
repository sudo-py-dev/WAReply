# Development

Use JDK 17 or newer and install Android SDK Platform 37.2. The included Gradle wrapper
pins the build tool. Set `ANDROID_HOME` or configure the SDK in Android Studio.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

For a device test, install the debug APK and save a narrow test rule. Grant notification
access and enable replies. Send a matching message from a second WhatsApp account while
WhatsApp is in the background. Verify delivery, then check a non-matching message,
a group message, and a matching message with automatic replies switched off.
