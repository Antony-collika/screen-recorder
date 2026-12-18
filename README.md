# Screen Recorder

Kotlin + Jetpack Compose Android screen recorder MVP.

## MVP scope

The implemented MVP records the full display to an MP4 file using H.264. It supports:

- Android 8+;
- 480p, 720p and 1080p output targets;
- selectable bitrate and frame rate;
- optional microphone audio;
- user-selected folder through the Android system folder picker;
- Android MediaProjection consent;
- foreground recording notification;
- pause, resume and stop controls;
- persisted folder access;
- cleanup when recording stops or projection is revoked.

The recommended acceptance test is `No sound` + `Full screen` first, followed by microphone testing.

## Not in this MVP

Device audio capture, custom-area cropping, floating controls, touch indicators, navigation-button visualization, orientation locking/metadata, lock-screen policy, and a recording timer are not implemented. The UI does not offer unsupported audio or area modes.

The project must be built and tested on a physical device. MediaProjection and MediaRecorder behavior varies by Android version and manufacturer. A successful compile does not replace the device acceptance test.

## Build

Use Android Studio or the CI workflow. The debug APK is a test artifact and should not be treated as a production-signed release.

## Acceptance test

1. Install the fresh APK and allow notifications when requested.
2. Select `No sound`, `Full screen`, 720p, 8 Mbps and 30 fps.
3. Choose a writable folder.
4. Tap `RECORD` and accept Android's screen-capture dialog.
5. Confirm the `Screen Recorder` notification appears.
6. Record for 5–10 seconds and press Stop.
7. Confirm the MP4 exists and plays.
8. Repeat with Microphone after granting microphone permission.
9. Test Pause/Resume and Stop while paused.

If startup fails, the service writes a `Recording failed: ...` notification and logs the full exception with tag `RecordingService`.

## Security notes

The app has no network permission and does not upload recordings. The recording service is not exported. Screen and microphone capture occur only after Android's permission flows and the user's explicit Record action.

This is an MVP, not a Play Store release: release signing, privacy policy, broader device compatibility testing and production hardening remain separate work.
