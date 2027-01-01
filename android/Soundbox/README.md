# Yawmatic Soundbox — Android source, v0.1.0

## Build
Install free Android Studio, JDK 17, Android SDK 35 and Gradle 8.9. Open this directory as a project and sync Gradle (internet required for initial dependencies). This source archive does not contain a Gradle wrapper; use installed Gradle 8.9 to run `gradle wrapper --gradle-version 8.9`, then `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`). APK output: `app/build/outputs/apk/debug/app-debug.apk`. No paid services needed. Android compilation has NOT been verified in the supplied environment.

## Install and configure
Transfer the debug APK to your Android phone, open it and allow installation from that source. On Android 13+ sideloaded apps may require App info > three-dot menu > Allow restricted settings before granting notification access. Open Soundbox, grant notification access in Android settings, select a language, install an offline TTS voice in system settings if needed, and test the ₹500 announcement. Adjust media volume. Disable restrictive battery settings for the app if your device stops delivering notifications. Never disable security protections broadly.

## Privacy and limitations
No INTERNET or READ_SMS permission; reads notification text only, no raw messages saved. SQLite stores amount, source, timestamp, optional reference and notification hash. Android backup disabled. Offline TTS voices only. Notifications are not proof of settlement. Verify actual bank credit independently. SMS sender label can be spoofed. No general bank SMS parsing yet: only UCO sender labels UCOBNK/UCOBANK on three supported messaging packages. Parser templates are synthetic and need real redacted samples. Some valid messages will be missed. Cross-app deduplication requires a matching 12-digit reference; without it duplicates can occur, intentionally avoiding suppression of legitimate same-value payments. Notification updates may also repeat if text changes. History clear removes dedup records. Locked-screen operation depends on Android/OEM, notification visibility and TTS availability. No actual device testing performed. Brand styling uses provisional Material 3 defaults, not verified Yawmatic colors or logo. Voice availability and audio routing require device validation.

## Tests
`kotlinc app/src/main/java/online/yawmatic/soundbox/Parser.kt tests/ParserTest.kt -include-runtime -d parser-tests.jar` then `java -jar parser-tests.jar`. 12 synthetic cases passed after correcting decimal punctuation handling. No Android integration tests executed.

## Device acceptance checklist (pending)
- Build and install on Android 8 and a recent Android device.
- Grant/revoke notification access; test after reboot, lock, and battery restrictions.
- Test real small incoming payments from each provider and UCO SMS; redact samples before sharing.
- Verify exact amounts, decimal amounts, repeated equal-value payments and cross-app duplicates with/without reference.
- Verify debit, failed, OTP, promotional and request notifications do not announce.
- Test all three offline languages, voice selection, volume, mute, history and clear.
- Confirm no network permission in merged manifest and no sensitive raw notification logging.
