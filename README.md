# App Privacy (Android)

Pick apps like WhatsApp, and they are blurred whenever they are open.

- Blur is applied **per app**: you choose which apps, everything else is left alone.
- Touches pass through the blur, so the app still works underneath.
- **Hold the eye button** on the right edge of the screen to peek. Let go and the blur comes back.
- Android 12+ gives a real blur. Older versions use a dark cover.
- A pause switch turns everything off without losing your list.

## Get the APK without installing anything (GitHub)
1. Create a new **private** repository on GitHub and upload everything in this folder, including the hidden `.github` folder.
2. Open the **Actions** tab, choose **Build APK**, and press **Run workflow**.
3. After about 5 minutes, open **Releases** on the repository's main page and download `AppPrivacy.apk`.
4. Install it on the phone. Allow "install unknown apps" when asked.

## Build it yourself
```bash
./build.sh        # needs Flutter + Android SDK
```

## First run
Open the app. A setup card lists what it needs, with an **Allow** button for each:
1. **Usage access**: lets it see which app is in front. It does not read what is on screen.
2. **Display over other apps**: lets it draw the blur.
3. **Notifications** (optional, Android 13+): shows a small "App Privacy is on" notice while it runs.

Then switch on the apps you want blurred.

## Why there is no Accessibility service
An earlier version used an Accessibility service. Android's Google Play Protect blocks apps installed from a browser, messaging app or file manager when they declare Accessibility, SMS or notification-listener permissions, with the message *"This app can request access to sensitive data"*. This version uses Usage access and Display over other apps instead, and declares none of those four.

## Permissions this app declares
| Permission | Why |
|---|---|
| PACKAGE_USAGE_STATS (Usage access) | Find out which app is in front |
| SYSTEM_ALERT_WINDOW (Display over other apps) | Draw the blur layer |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE | Keep the watcher running |
| POST_NOTIFICATIONS | Show the "on" notice (optional) |
| RECEIVE_BOOT_COMPLETED | Restart after the phone reboots |

It does **not** declare contacts, SMS, call log, location, camera, microphone, storage or QUERY_ALL_PACKAGES, and the release build has no internet permission.

## If the install is still blocked
Try these in order, and only for this APK, which you built yourself:
1. Install it from a computer with `adb install AppPrivacy.apk`. Play Protect's block targets installs started from a browser, messaging app or file manager.
2. Or switch off "Scan apps with Play Protect" (Play Store, profile picture, Play Protect, Settings) just for the install, then switch it back on.

## Limits
- **Android only.** iOS does not let one app draw over another.
- It blurs a whole app, not single chats inside it.
- The blur layer appears about half a second after you open the app.
- Some phone makers switch off window blur. Then you get the dark cover instead.
- The eye button covers a small part of the right edge while a protected app is open.
- Release builds from the GitHub workflow are signed with a temporary key that changes on every build. To install a newer build, uninstall the old one first.
- It was written without being run on a device. Expect a round of fixes on the first build.
