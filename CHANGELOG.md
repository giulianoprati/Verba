# Changelog

All notable changes to Verba (formerly Sbobina) are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow `versionName` (build number in parentheses).

## [Unreleased]

## [1.7.0] (build 11) — 2026-12-18

### Added
- Share bottom sheet: sharing audio to Sbobina now opens a sheet over the sending app (e.g. WhatsApp). Transcription starts automatically, and the result can be copied, shared or opened in the app.
- Soft double-tap haptic heartbeat while transcribing, with a setting to turn it off.
- *Cancel* action on the processing notification.
- Player in the entry detail: play/pause, seek bar and five speeds (0.75x, 1x, 1.25x, 1.5x, 2x, pitch unchanged; the choice is remembered). If the system refuses a speed for a low-sample-rate recording, the player keeps playing at the last speed that works. Held to the ear it plays through the earpiece and the screen turns off; with headphones, Bluetooth or USB audio connected it never switches to the earpiece, pauses on incoming calls and stops when you leave the detail. Adds the `WAKE_LOCK` permission.
- Audio of new transcriptions is kept in the app's private storage so it can be replayed. Optional *Delete audio after 30 days* setting (off by default, asks for confirmation; the text is never deleted). Older entries have no audio.

### Changed
- The app is now called **Verba**, with the subtitle "Audio message to text" ("Trascrizione messaggi audio" in Italian), shown under the title on the home screen. The GitHub repository is now `giulianoprati/Verba` and the release asset is `Verba.apk`; the in-app updater uses both. The package id is unchanged. **Copies of Sbobina already installed cannot update themselves to this release** (they only trust the old repository name): install the new APK once by hand.
- The history is now the home screen: at rest the app opens straight on the list of past transcriptions, grouped by day (Today, Yesterday, then the date), with search. The model and version pickers moved into ⋮ → Settings. The list is still reachable from the work screens through the history icon. Going back from an entry opened on the home returns to the home; launching from the app icon clears an outcome left by the share sheet (a finished result, or a cancelled or failed one) so it does not hide the list, and going back from an entry opened from the result notification returns to the list.
- Closing the app or the sheet no longer cancels a transcription in progress.
- Shares no longer open the full-screen app.
- Interface redesigned in Material 3 Expressive: new theme, top bars, cards, wavy progress indicators and predictive back.
- New player: large play/pause button, 10-second skip back and forward, and a speed menu.
- Settings (vibration, audio expiry) are now in ⋮ → Settings instead of on the main screen.
- The build now uses a pre-release Compose Material 3 (1.5.0-alpha18) until stable 1.5.0 can be adopted with AGP 9.1 and compileSdk 37.
- The audio is no longer discarded after transcription: the earlier promise that audio is never kept is replaced by the private, deletable storage described in the README. It is still never uploaded, never backed up and never shared. Deleting an entry or the whole history deletes its audio; leftover working files and audio without an entry are removed at app start.

## [1.6.0] (build 10) — 2026-11-23

### Added
- In-app updates: once every 24 hours the app checks GitHub for a newer release and, on request, downloads (verified with SHA-256) and installs it over the current version. Adds the `REQUEST_INSTALL_PACKAGES` permission.

## [1.5.2] (build 9) — 2026-11-19

### Fixed
- With a very long transcription, the Copy and Share buttons were pushed off screen and unreachable (history detail opened from the notification, and the result screen). They now always stay visible. Reported in issue #1.

## [1.5.1] (build 8) — 2026-11-17

### Security
- The history is now explicitly excluded from device-to-device transfer to a new phone (`dataExtractionRules`), not only from cloud backup.
- Leftover temporary audio copies in the cache are deleted at app start.
- The lock-screen version of the "ready" notification no longer shows the file name.
- Shared audio must be a `content://` URI; `file://` and the app's own crash-log provider are refused.
- Audio files declaring a sample rate or channel count of zero are rejected; null check added in the native model loader.
- Build integrity: Gradle wrapper checksum, dependency verification metadata, whisper.cpp provenance record and check script, signing-certificate fingerprint in the README.

## [1.5.0] (build 7) — 2026-11-17

### Added
- **English and Italian user interface.** The app follows the device language (Italian on Italian devices, English on every other one); on Android 13+ the language can also be changed per app from the system settings. All text — screens, dialogs, notifications, errors, the rotating waiting messages, the crash-report prompt — now comes from string resources.
- Numbers, dates and the processing statistics are formatted for the device locale.
- Public repository: README rewritten in English, MIT license, contributing guide and this changelog.

### Changed
- On devices that are not set to Italian, Whisper now **detects the spoken language** instead of assuming Italian. Italian devices keep transcribing as Italian.
- Model names are *Precise* / *Fast* in English (*Preciso* / *Veloce* in Italian).
- The processing statistics of a new history entry are stored as numbers and formatted when shown, so they follow the language; entries saved by earlier versions keep their original (Italian) text.
- The crash-report file itself stays in Italian: it is a technical log for the developers.

## [1.4.0] (build 6) — 2026-11-16

### Added
- Light-hearted messages under the progress bar while a transcription runs, rotating every 8 seconds.
- **Statistics** screen, reachable from the new "⋮" menu on the main screen: number of transcriptions, audio length, words transcribed and estimated typing time saved (assuming a typing speed of 40 words/min), all computed from the history.

## [1.3.1] (build 5) — 2026-11-16

### Fixed
- **Native crash on Pixel 6/7 and other Tensor G1/G2 devices** (`SIGILL` right after the model loaded). whisper.cpp/ggml is now built for `armv8.2-a+fp16+dotprod` instead of `armv8.6` + `i8mm`, which those CPUs do not support.
- The model options disappeared after the first choice and could not be reopened. They now show on a fresh install until a model is chosen, or when tapping "Modello: …" in the footer.

## [1.3.0] (build 4) — 2026-11-16

### Added
- **Model picker**: *Preciso* (`large-v3-turbo` q5_0, ≈ 574 MB) or *Veloce* (`small` q5_1, ≈ 190 MB). The choice is remembered; existing installs keep the model they already have, new installs get a default based on the device RAM.
- Non-blocking **low-memory warning** when free memory looks too short for the chosen model plus the audio length.
- **Crash reporting on next launch**: uncaught exceptions and a trace of the running transcription are recorded; after an abnormal exit the app offers to share a `.log` (including Android's exit reason) through a `FileProvider`. No audio names or transcribed text are logged.

## [1.2.0] (build 3) — 2026-11-16

### Added
- **History**: every completed transcription is saved automatically (file name, duration, share and transcription date/time, text, statistics), listed newest first, with accent- and case-insensitive search, detail view with Copy / Share / Delete, and "Delete all history" with confirmation. Audio is never stored.
- Date and time at which the file was shared to the app, shown next to its name and duration.
- "Transcription ready" notification when the app is in the background (file name and duration only, private on the lock screen); tapping it opens the result.
- New launcher icon (microphone → text), including a monochrome variant for Android 13+ themed icons.

### Changed
- The downloaded model is verified with SHA-256; a corrupted model found at startup is deleted and the user is asked to download it again.
- *Cancel* now also interrupts audio decoding, not only transcription.
- Model download URL is pinned to a specific Hugging Face commit so it keeps matching the checksums.
- History file is written atomically (temp file + rename, with fsync) and tolerates corruption.

### Fixed
- Several race conditions around cancelling (native handle lifetime, cancel during model load, state transitions), and a shared file being lost on screen rotation.

## [1.1.0] (build 2) — 2026-11-16

### Added
- Transcription phases (decoding, loading, transcribing) with progress, **streaming text** while decoding, and a **Cancel** button.
- Share/copy of the result, transcription statistics, audio duration display, dark theme, app icon and version display.

### Fixed
- Out-of-memory crash on long audio (audio is now decoded in a streaming fashion).
- Foreground service lifecycle, `singleTask` launch mode, filtering of "no speech" segments, edge-to-edge layout.

## [1.0.0] (build 1) — 2026-11-16

### Added
- First release: share an audio file (e.g. a WhatsApp voice note) to Sbobina and transcribe it **offline** in Italian with whisper.cpp v1.9.5 and the Whisper `large-v3-turbo` quantized model.
- Resumable one-time model download, audio decoding to 16 kHz mono PCM, and a foreground service so the work continues in the background.
