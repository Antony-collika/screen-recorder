# Screen Recorder

Kotlin + Jetpack Compose Android screen recorder MVP.

## Implemented

- Android 8+ project setup.
- English settings UI.
- Resolution, bitrate, FPS, orientation, audio-source and area controls.
- System folder picker through `OpenDocumentTree`.
- MediaProjection permission request.
- Foreground recording service.
- MP4/H.264 recording using `MediaRecorder`.
- Notification with Pause/Play and Stop actions.
- Correct cleanup/finalization of the recording when stopped.

## Current limitations

The current implementation records the full display at the physical display size. The selected resolution, FPS, bitrate, orientation and audio options are not yet all connected to the encoder. Custom-area cropping, draggable overlay controls, touch dots, runtime microphone/notification permissions, settings persistence and lock-screen policy still require a device-tested implementation. These are intentionally not represented as completed functionality.

The project should be opened and built in Android Studio, then tested on a physical Android device. Screen capture and MediaRecorder behavior varies substantially by manufacturer and Android version.
