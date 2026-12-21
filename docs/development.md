# Developing NotiNone

[Back to the app guide](../README.md)

NotiNone is a single-module Android app. It uses Java, framework views and
XML resources. JUnit and Robolectric are test dependencies only. There is no
application server to start, account to provision or API key to configure.

## Local setup

| Component | Project setting |
| --- | --- |
| Android runtime | Android 8.0 (API 26) or newer; targets API 36 |
| Android SDK | Platform 36.1 (Android 16 QPR2), Build Tools 36.1.0 |
| Java | JDK 21 for Gradle; source and target level 17 |
| Build system | [Gradle wrapper 8.14.3](../gradle/wrapper/gradle-wrapper.properties), [Android Gradle Plugin 8.13.2](../build.gradle) |
| App ID | `app.notinone` |

Install the SDK packages in Android Studio's **SDK Manager**. Open the
directory containing `settings.gradle` and let Gradle sync. For command-line
builds, set `JAVA_HOME` to the JDK and `ANDROID_HOME` to the SDK root. These
PowerShell examples use Android Studio's default Windows install locations:

```powershell
$env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug
```

Use `./gradlew` on Linux or macOS. The first build downloads the wrapper and
dependencies. The first Robolectric run also downloads Android test runtimes.
The installed app itself needs no network access.

Select **app** and a device in Android Studio, then choose **Run**. A device
or emulator needs notification access granted in Settings before filtering
will work. You can edit and preview rules without granting access.

## Where to change behavior

| Source | Responsibility |
| --- | --- |
| [MainActivity](../app/src/main/java/app/notinone/MainActivity.java) | Displays saved apps and distinguishes access granted, listener connected, paused and active states. |
| [PickerActivity](../app/src/main/java/app/notinone/PickerActivity.java) | Combines launcher apps, configured packages and active notification senders. The picker owns its loading thread and icon cache. |
| [RuleActivity](../app/src/main/java/app/notinone/RuleActivity.java) | Edits a draft, previews outcomes, preserves edits across rotation, and handles save or deletion. |
| [NotiNone](../app/src/main/java/app/notinone/NotiNone.java) | Loads the package-to-rules map and pause state from private preferences. Edits update the map immediately. |
| [Rules](../app/src/main/java/app/notinone/Rules.java) | Normalizes keywords and decides whether to dismiss. The editor and listener call the same method. |
| [NotificationFilter](../app/src/main/java/app/notinone/NotificationFilter.java) | Receives Android callbacks, checks eligibility, extracts text and cancels only the matching notification key. |

The listener and UI share the application instance and run their callbacks
on the main thread. Keep file access and package-manager calls out of the
per-notification path. Preserve the early returns for unconfigured apps,
non-clearable posts, group summaries and unreadable content.

## Verification

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

These are the same tasks as [CI](../.github/workflows/android.yml). They
do not require a connected device or the release key.

- [RulesTest](../app/src/test/java/app/notinone/RulesTest.java) covers precedence, case folding, literal phrases and blank entries.
- [NotificationFilterTest](../app/src/test/java/app/notinone/NotificationFilterTest.java) simulates posting to the tray, changing rules, pausing, restarting, and filtering chat and expanded notifications.
- [ScreenTest](../app/src/test/java/app/notinone/ScreenTest.java) covers the app picker, access settings, draft rotation, preview, saving and deletion on simulated Android runtimes.

For a real-device check, configure one test app with **Allow** `delivery`
and **Disallow** `coupon`. Send three separate, dismissible notifications
from that app: `Delivery today` should stay, `Delivery coupon` should
disappear, and `New arrivals` should disappear. The same messages from an
unconfigured app should stay. Pause filtering, repeat, then revoke access
and check the dashboard state. Use fictional content in reports and screenshots.

## Signed releases on Windows

Run [Build-Release.ps1](../Build-Release.ps1) from the project root in
PowerShell 7. The script builds, signs and verifies the requested format.

| Command | Signed output | Purpose |
| --- | --- | --- |
| `.\Build-Release.ps1` | `app/build/outputs/apk/release/NotiNone.apk` | Installable Android package |
| `.\Build-Release.ps1 -Bundle` | `app/build/outputs/bundle/release/NotiNone.aab` | Google Play upload, not a directly installable file |

The first build creates `release.p12` and `signing.dpapi` under
`%LOCALAPPDATA%\NotiNone`. Windows protects the password for the current
user. Copying those two files to another account is **not** a portable key
backup. Keep the original signing environment available and plan a secure
key backup before distributing builds. Never commit or share signing files.

For an update, increase `versionCode` and set `versionName` in
[app/build.gradle](../app/build.gradle). Use the original signing identity
for direct APK updates, or the registered upload key for Play. A debug
build and a differently signed release cannot update one another in place;
uninstalling removes saved rules.

For a private Play test, create an **Internal testing** release in
[Play Console](https://support.google.com/googleplay/android-developer/answer/9845334),
add the tester's Play Store account, upload the signed AAB and roll out the
test. Send the opt-in link, not the bundle. Testers don't need access to
the source repository.
