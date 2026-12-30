# Safe Walk

Safe Walk is an Android app for walking home, or to any place you would rather not walk to alone. You set how long the walk should take. If you do not check in when that time ends, or you press and hold the SOS button, the app texts your last known location to the trusted contacts you chose.

![Platform](https://img.shields.io/badge/platform-Android-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9.24-7F52FF)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![minSdk](https://img.shields.io/badge/minSdk-26-informational)
![Version](https://img.shields.io/badge/version-1.0.0-blue)
![License](https://img.shields.io/badge/license-MIT-yellow)

## Table of contents

- [Important: what Safe Walk does not do](#important-what-safe-walk-does-not-do)
- [Screenshots](#screenshots)
- [Features](#features)
- [Tech stack](#tech-stack)
- [Project structure](#project-structure)
- [Permissions](#permissions)
- [Build and run](#build-and-run)
- [Tests](#tests)
- [Download](#download)
- [Privacy](#privacy)
- [Known limits](#known-limits)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [Changelog](#changelog)
- [License](#license)

## Important: what Safe Walk does not do

- Safe Walk does **not** contact the police, an ambulance, the fire service or any other emergency service. It only sends SMS messages to the trusted contacts you add yourself.
- The "Dial 112" and "Call" buttons only open the phone dialler with the number filled in. You still press call yourself. The app never makes a call by itself.
- Nobody is alerted unless you start a walk or press SOS.
- Standard SMS charges from your mobile operator may apply to every message the app sends.
- In a real emergency, call your local emergency number. In India, dial **112**. The Dial 112 button on the home screen opens the dialler with 112 filled in.

## Screenshots

<div align="center">
<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.jpg" width="200" alt="Home screen with Start a walk, the SOS button and the Dial 112 button"></td>
    <td align="center"><img src="docs/screenshots/contacts.jpg" width="200" alt="Trusted contacts screen, with the add button"></td>
    <td align="center"><img src="docs/screenshots/history.jpg" width="200" alt="History screen showing that walks are kept on this phone only"></td>
    <td align="center"><img src="docs/screenshots/settings.jpg" width="200" alt="Settings screen with your name, auto location updates and check-in countdown"></td>
  </tr>
  <tr>
    <td align="center"><sub>Home</sub></td>
    <td align="center"><sub>Trusted contacts</sub></td>
    <td align="center"><sub>History</sub></td>
    <td align="center"><sub>Settings</sub></td>
  </tr>
</table>
</div>

## Features

- **Trusted contacts**: add, edit and delete contacts (name and phone number). You can pick someone from your phone's contact list through the system picker, or type a number. At least one contact is needed before you can start a walk.
- **Start a walk**: choose how long the walk should take, from 5 to 120 minutes. Use a preset (5, 10, 15, 20, 30, 45, 60, 90 or 120 minutes) or type your own number. Add an optional note, then start. A notification stays on while the walk runs.
- **Walk screen**: a countdown ring, your latitude and longitude, GPS accuracy, speed and distance walked. The "I'm safe" button ends the walk as safe.
- **Start message**: when a walk starts, your contacts get a text with your name, the note, the time you expect to arrive and a Google Maps link to your location.
- **Automatic location updates**: optionally, your contacts get an update every 5, 10 or 15 minutes while you walk. It is off by default.
- **Check-in**: when the time runs out, the app asks "Are you safe?" with vibration and a full-screen prompt. You choose 30, 60 or 90 seconds to answer. You can also extend the walk by 10 minutes. If you do not answer in time, every contact gets a text saying there was no check-in, with your last known location.
- **SOS**: press and hold the SOS button for 2 seconds. Your trusted contacts get a text with your location. A confirmation screen shows the result and has a "Call" button for your first contact (it only opens the dialler).
- **History**: each walk is saved on the phone with its start time, duration, distance and outcome: Safe, Alert sent or SOS sent.
- **Settings**: your name (shown to contacts in texts), the automatic update interval, the check-in countdown, a Permissions page that shows what is allowed and lets you fix anything that is off, and an About page with the disclaimer.
- **No SMS permission?** If you refuse the SMS permission, the app opens your messaging app with the text filled in, and you press send yourself. The screen says so.

## Tech stack

- Kotlin 1.9.24 and Jetpack Compose with Material 3 (Compose BOM 2024.06.00)
- Navigation Compose 2.7.7, with a ViewModel and Kotlin coroutines 1.8.1
- Room 2.6.1 with KSP for the `contacts` and `walks` tables on the phone
- SharedPreferences for settings and the state of a running walk
- Google Play services location (21.3.0) for GPS fixes
- A foreground service with the location type, AlarmManager (`setExactAndAllowWhileIdle`) for the check-in timer, and SmsManager for texts
- Pure walk logic (distance, timer, countdown, phone number and text rules) in plain Kotlin, unit tested with JUnit 4
- Android Gradle Plugin 8.5.2, Gradle 8.10.2, JDK 17
- Min SDK 26, target SDK 34, compile SDK 34, package `com.arpit.safewalk`

## Project structure

```
app/src/main/java/com/arpit/safewalk/
├── SafeWalkApp.kt        application setup
├── MainActivity.kt       single activity hosting Compose
├── core/                 walk rules, distance, countdown, phone number and text wording (no Android classes)
├── data/                 Room models and database, settings store
├── walk/                 walk service, timer alarms, check-in screen, notifications, walk state
├── ui/                   app root, theme, shared components, screens (home, contacts, walk, SOS, history, settings, info)
├── util/                 platform helpers (SMS, dialler, messaging app links)
├── vm/                   app view model
└── ui/CrashActivity.kt   crash screen (separate process)

app/src/test/java/com/arpit/safewalk/core/   unit tests
docs/screenshots/                            screenshots used in this README
```

## Permissions

The app declares these permissions in `AndroidManifest.xml`:

| Permission | Why it is needed |
| --- | --- |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Find your position during a walk, for the location in texts and the distance walked |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION` | Keep the walk running in the background, with a notification |
| `POST_NOTIFICATIONS` | Show walk status and the "Are you safe?" prompt on Android 13 and newer |
| `SEND_SMS` | Send texts to your trusted contacts. It is asked for with an explanation before the first walk |
| `USE_FULL_SCREEN_INTENT` | Show the check-in screen when the phone is locked |
| `VIBRATE`, `WAKE_LOCK` | Vibrate and wake the screen for the check-in alert |
| `SCHEDULE_EXACT_ALARM` | Optional. Makes the check-in time more precise. You can turn it off in Android settings |

The app does not request the internet permission, and it does not read your contacts. Contacts are picked through the system picker, and only the name and number you choose are saved.

## Build and run

Requirements:

- Android Studio (a recent version), or the Android SDK
- JDK 17

From the command line, in the project folder:

```
./gradlew assembleDebug        # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # runs the unit tests
```

In Android Studio, open the project folder and press Run to install the app on a device or emulator.

## Tests

The project has 48 JUnit 4 unit tests in `app/src/test/java/com/arpit/safewalk/core/SafeWalkCoreTest.kt`. They cover:

- Distance between two points, the Google Maps link format, and ignoring fixes with poor accuracy
- Countdown, duration, ETA and accuracy text
- Phone number checks and the allowed range for walk length and check-in countdown
- The walk timer: start, check-in, alert at the deadline, extending a walk, and the automatic update timing
- The wording of the start, update and alert texts, the SOS text and the history outcome names

Run them with `./gradlew testDebugUnitTest`. The tests run on the JVM and do not need a device.

## Download

Download the latest debug APK: [apk/safe-walk-v1.0.0-debug.apk](https://github.com/raja-lab500/safe-walk/raw/main/apk/safe-walk-v1.0.0-debug.apk). It is a debug build, so to sideload it, allow installs from unknown sources on your phone when Android asks.

Debug build of version 1.0.0:

- [Download the v1.0.0 debug APK from Google Drive](https://drive.google.com/file/d/1S-7vrIeYAe2SOikkE1WZlk4ghUcxmis5/view?usp=drivesdk) (for installing on an Android phone)
- [Download the source code (zip) from Google Drive](https://drive.google.com/file/d/17VDsAX7EYZXJPFxX2a-B9nreDnSwQugt/view?usp=drivesdk)

To install the APK, open the file on your phone and allow installing apps from this source when Android asks. This is a debug build. It has not yet been tested on many devices or Android versions, so test it with a trusted contact before you rely on it.

## Privacy

Walks, contacts and settings stay on the phone. They are kept in the app's local database and preferences. Safe Walk has no account and no server of its own. Your location leaves the phone only inside the SMS messages that you start or that a check-in or SOS triggers.

## Known limits

- Location accuracy depends on GPS and phone signal. Fixes less accurate than 50 metres are left out of the distance walked.
- Texts need mobile signal. If the phone has no signal when a check-in or SOS happens, the text may not go out.
- The check-in timer uses an alarm as a backup. If you turn off the exact alarm permission, the check-in can arrive a few minutes late.
- Battery-saving settings on some phones can delay notifications. Turning off battery optimisation for Safe Walk helps.
- A walk is not restored after the phone restarts.
- The app has not yet been tested on many devices or Android versions.

## Roadmap

These are ideas, not promises:

- Restore a running walk after the phone restarts
- Test on more phones and Android versions, and fix what turns up

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first, and follow the [Code of Conduct](CODE_OF_CONDUCT.md). For security problems, see [SECURITY.md](SECURITY.md).

## Changelog

See [CHANGELOG.md](CHANGELOG.md).

## License

Released under the [MIT License](LICENSE). Copyright (c) 2026 raja-lab500.
