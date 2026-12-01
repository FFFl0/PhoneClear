# PhoneClear

An Android app that cleans up and speeds up old phones. It works on **Android 5.0+**, and the APK is under 1 MB.

## Features

| Section | What it does |
|---|---|
| **One-tap optimization** | Frees RAM and removes safe junk: cache, thumbnails, temp files, empty folders |
| **Junk cleanup** | Scans storage and shows everything found by category before deleting. Includes `.thumbnails`, `.tmp/.log`, leftover APK installers, empty folders, and app caches in `Android/data` (Android ≤ 10). On Android ≤ 7 it also clears the system cache of all apps |
| **Boost** | Stops background processes of user apps. The launcher, keyboard and the open app are not touched |
| **Apps** | Apps not opened in 30+ days, the largest apps, and apps with the most cache. Uninstalls in one tap or opens the app's settings to clear its cache |
| **Large files** | Files over 10/50/100/500 MB, deleted with confirmation |
| **Tips** | Settings that really help: animations, preinstalled apps, battery saver, and more |

## Honest limitations

Without root, Android 8+ does not let one app clear another app's cache, and Android 11+ does not allow access to `Android/data`.
PhoneClear never shows made-up numbers: it reports only what was actually freed. For other apps' caches it opens the system settings for that app.

## Permissions

- **Access to all files**: needed to find junk (requested on first scan).
- **Usage access**: needed to show which apps you haven't used and how big they are.
- `KILL_BACKGROUND_PROCESSES`, `QUERY_ALL_PACKAGES`, `REQUEST_DELETE_PACKAGES`.

> `MANAGE_EXTERNAL_STORAGE` and `QUERY_ALL_PACKAGES` need a justification when publishing to Google Play. They work without restrictions when the APK is installed directly.

## Build

```bash
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release.apk
```
The release build is signed with the debug key so it can be installed right away. Use your own key for publishing.

Stack: Kotlin, Jetpack Compose (Material 3), minSdk 21, targetSdk 35.
