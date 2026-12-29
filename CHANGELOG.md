# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project uses [Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-29

### Added

- Trusted contacts: add, edit and delete contacts, picked from the phone's contact list or typed in
- Start a walk with an arrival time from 5 to 120 minutes, an optional note, and a notification while the walk runs
- Live walk screen with a countdown ring, coordinates, GPS accuracy, speed and distance, and an "I'm safe" button
- A start text to trusted contacts with your name, the note, the expected arrival time and a map link
- Optional automatic location updates every 5, 10 or 15 minutes (off by default)
- "Are you safe?" check-in with a 30, 60 or 90 second countdown, a 10-minute extension, and an alert to contacts if there is no answer
- SOS: press and hold for 2 seconds to text your location to trusted contacts, with a confirmation screen and a dialler button
- Walk history kept on the phone, with start time, duration, distance and outcome
- Settings: your name, update interval, check-in countdown, a Permissions page and an About page with the disclaimer
- "Dial 112" button that opens the dialler (the user still presses call)
- Crash screen that shows the stack trace when the app crashes
- 48 unit tests for the walk rules and text wording

### Known limitations

- Not yet tested on a wide range of devices or Android versions
- Walks are not restored after the phone restarts
- Texts need mobile signal and standard SMS charges may apply
- Safe Walk does not contact the police or any emergency service
