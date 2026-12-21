<p align="center">
  <img src="docs/images/notinone.svg" width="80" alt="">
</p>

<h1 align="center">NotiNone</h1>

<p align="center">
  <strong>Keep delivery updates. Dismiss coupons from the same app.</strong><br>
  Per-app notification filtering for Android 8.0 and later.
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> &nbsp; / &nbsp;
  <a href="#how-rules-work">Rules</a> &nbsp; / &nbsp;
  <a href="#privacy-and-background-use">Privacy</a> &nbsp; / &nbsp;
  <a href="#troubleshooting">Troubleshooting</a> &nbsp; / &nbsp;
  <a href="#build-from-source">Build</a>
</p>

When an app puts order updates and promotions in the same Android notification
channel, muting the channel silences both. NotiNone lets you choose which
notifications to keep by matching words or phrases in their text. Each app has
its own rules. Apps you haven't configured are left alone.

![NotiNone setup, keyword editor with a delivery example, and dashboard with four example apps](docs/images/overview.png)

## Quick start

If you have a Google Play test invitation, open its link with the invited
account and install NotiNone. Otherwise, [build from source](#build-from-source).

1. **Keep notifications enabled** for the source app in Android. NotiNone can only filter notifications that Android delivers.
2. Open NotiNone, tap **Open settings**, and grant **Notification access**. Return to the dashboard and look for **Connected**.
3. Tap **Add app** and search by app name or package name. Enter a few keywords under **Allow**, **Disallow**, or both. Separate entries with commas or tap **+** after each phrase.
4. Type an example into **Try your rules**. Check the verdict, then tap **Save rules**. Saving includes text still in the keyword fields.

Tap an app on the dashboard to edit its rules. Tap a keyword to remove it, or
use the trash icon to delete the entire rule set. The dashboard switch pauses
all filtering without deleting anything.

> [!IMPORTANT]
> Android posts notifications **before** NotiNone can dismiss them. You may
> still hear a sound, feel a vibration, or briefly see a banner. If silence is
> essential, use Android's own channel settings or Do Not Disturb.

## How rules work

| Your goal | Allow | Disallow | Result |
| --- | --- | --- | --- |
| Keep only train updates | `platform, delayed, cancelled` | Leave empty | Keep notifications matching **any** listed term. |
| Hide mailing lists | Leave empty | `newsletter, weekly digest` | Keep everything except matches. |
| Keep purchases, skip offers | `order, delivery` | `sale, coupon` | Require an Allow match and no Disallow match. |

**Disallow wins**, even when the match is in a different field. With the
purchase rules above:

| Notification | Verdict | Why |
| --- | --- | --- |
| Your **delivery** is on its way | Kept | Matches Allow. |
| Use this **coupon** on your next **order** | Dismissed | Matches both lists. |
| We've updated our catalogue | Dismissed | Doesn't match Allow. |

Matching ignores case and treats punctuation literally. A keyword can occur
inside another word: `sale` also matches `wholesale`. A phrase must occur
within one field; `out for delivery` won't match if the title ends in `out for`
and the body starts with `delivery`. Empty entries and duplicates are ignored.

NotiNone checks the title, body, expanded text, subtext, summary text, inbox
lines and conversation title when available. For chat message arrays, it uses
the newest message and sender rather than replaying the whole history. A
notification is dismissed as a unit, not one line at a time.

**Left untouched:** ongoing or non-clearable notifications, group summaries,
and posts with no readable fields. Cancelling a group summary could remove
individual notifications that passed their own rules. Saving rules doesn't
clear existing notifications; the next post or update triggers evaluation.

## Privacy and background use

Android's **Notification access** is broad. It can expose private messages
from apps beyond the ones you select. NotiNone checks the posting package
before extracting text for matching. The app picker also uses the package
names of active notification senders so that apps without launcher icons can
appear.

- **On device:** the app stores selected package names, keywords and the pause setting in private preferences. It keeps no notification history and doesn't save the preview text.
- **No network permission:** there are no accounts, ads, analytics SDKs or remote filtering services. See the [manifest](app/src/main/AndroidManifest.xml) and [backup exclusions](app/src/main/res/xml/data_extraction.xml).
- **Event-driven:** Android calls the [notification listener](app/src/main/java/app/notinone/NotificationFilter.java) when a notification is posted or updated. Rules are held in memory. There is no polling loop, scheduled scan, or always-visible foreground service.

Pausing stops dismissals; it **does not revoke access**. To disconnect,
tap the question mark and select **Notification access**, then turn off
NotiNone in Android Settings. Clear the app's storage to erase all saved rules.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Play Protect blocks installation | Google [restricts some direct APK installs](https://developers.google.com/android/play-protect/warning-dev-guidance) for apps with notification access. Keep Play Protect enabled. For private distribution, use [Google Play internal testing](https://support.google.com/googleplay/android-developer/answer/9845334). |
| The dashboard says **Waiting for Android** | Android granted access but hasn't connected the listener. If it persists, turn NotiNone's notification access off and back on. Work-profile policies may restrict access. |
| An app is missing from the picker | Search by package name. For an app without a launcher icon, reopen the picker while it has an active notification and NotiNone is connected. |
| Too much is dismissed | Start with **Disallow** only. Adding even one Allow entry makes a match mandatory for readable, eligible posts. Try a more specific phrase. |
| A notification stays visible | Check the dashboard switch, the selected package, and whether the post is ongoing, a group summary, or missing readable text. The preview can test words, but not these Android flags. |

## Build from source

Open the repository root in Android Studio, select the **app** configuration
and run it on an Android 8.0+ device or emulator. For a command-line build,
use JDK 21, Android SDK Platform 36.1 and Build Tools 36.1.0.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

On macOS or Linux use `./gradlew` instead of `.\gradlew.bat`. The debug APK
is written to `app/build/outputs/apk/debug/app-debug.apk`.

See the [development guide](docs/development.md) for the code map, test
scenarios, signing and private distribution. The [Android workflow](.github/workflows/android.yml)
builds and checks the debug variant without release credentials.
