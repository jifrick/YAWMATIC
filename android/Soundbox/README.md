# Yawmatic Soundbox 1.1.0

Native Android 8+ payment alert app, package online.yawmatic.soundbox. This is a sideload build for device testing. It needs no paid account, new QR, credentials or backend. It does not verify settlement or replace bank records.

## Install on the merchant phone

1. Use the supplied APK. Open it from Files and follow the package installer. If required, enable installation only for that source and turn the permission back off afterwards. Keep Play Protect on.
2. Open Soundbox. Read the access notice and tap **Allow notification access**. Select Yawmatic Soundbox and confirm only if you trust this build. Android grants broad access to notifications, including private messages. Revoke it under Settings → Notification access to stop detection.
3. Some Android versions restrict sideloaded apps. If you have verified the source, look under Settings → Apps → Yawmatic Soundbox → ⋮ → Allow restricted settings. Return to Notification access. See [Android Help](https://support.google.com/android/answer/12623953).
4. Select English, മലയാളം or हिन्दी. If needed install an offline voice using the speech engine's language settings. Reopen Soundbox, increase media volume and tap **Test voice · ₹500**. The test is labelled as a test and does not create history. Bluetooth or headphones may redirect audio.
5. Keep payment and SMS notifications enabled on this same phone. Verify a normal incoming payment against your bank with the app open and again with the screen locked. Android/OEM restrictions, hidden message text, force stops, low memory, DND and missing voices can prevent alerts. Check access after a reboot. The listener is bound by Android. The app does not poll the bank.
6. The switch mutes announcements. History continues until notification access is revoked. Clear history removes saved alerts and clears duplicate checks.

## Privacy and scope

- No Internet, contacts, microphone, direct SMS or bank API permission. The notification listener selects known packages before extracting text. The Android speech engine receives a short amount phrase and must advertise an installed offline voice. Use a trusted engine.
- Only amount in paise, time, provider and digests of notification identity, body and reference are retained in private SQLite storage. Android backup is disabled. History is paginated in groups of 100 with no fixed cap. Clear it from the History tab. Neither raw notification text nor sender names are saved.
- English-language message patterns for Google Pay, PhonePe, Paytm and bank credit messages on selected SMS apps. SMS labels UCOBNK and UCOBANK may include carrier and category suffixes. No general support for every bank, messaging client or language of incoming text. The selected voice language is independent of the notification text.
- A notification can be spoofed. Group summaries, uncertain amounts and common debit, promotion, OTP and failure text are skipped. If the same payment repeats, a matching 12-digit reference and amount are used when available. Without a shared reference, two same-value alerts from bank and app within 8 seconds can be flagged as possible repeats and the second voice alert muted. Possible repeats remain visible. Identical reposts and same-reference duplicates merge. Delayed duplicates may still repeat.
- Merchant data never enters the build. All tests use synthetic fixtures. Real bank templates and audible speech still need validation on the intended phone.

## Build from the extracted source

Open the project in Android Studio with JDK 17 and Android SDK 35. The included Gradle wrapper downloads Gradle 8.9 and free dependencies on first use.

    ./gradlew testPilotUnitTest assemblePilot assemblePilotAndroidTest

Use gradlew.bat on Windows. Output is app/build/outputs/apk/pilot/app-pilot.apk. The pilot build is non-debuggable and uses the build machine's temporary Android debug certificate for sideloading. A new build with another key requires uninstalling the old app, which deletes its history. Before long-term distribution, use your own securely backed-up release key and build the release variant in Android Studio. Never commit a signing key.

The emulator script is for a disposable API 34 emulator only. It grants test access and resets the test database. Never run it on a merchant phone. The GitHub workflow is provided for the repository layout where the project lives at android/Soundbox and the workflow lives at repository root.

## Code map

- PaymentListener.kt handles Android notification callbacks, background storage and connection status.
- Parser.kt and Rules.kt contain parsing, deduplication and localized amount phrases.
- Store.kt handles local history and atomic duplicate checks.
- Voice.kt queues speech during startup and checks offline voice availability.
- MainActivity.kt implements the Compose settings and history views.
- app/src/test and app/src/androidTest cover rules, app lifecycle, storage and synthetic notification callbacks.
