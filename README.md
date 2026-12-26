# SS.VISION

Android-first, permission-based synthetic vision software.

## Current milestone: SV-01 — Android foundation

This repository starts with a native Android application foundation. Camera and screen inputs will be implemented only through visible, user-approved Android permission flows.

### Planned modules

- **Camera input:** CameraX preview and explicit runtime permission.
- **Screen input:** Android MediaProjection consent flow; never silent capture.
- **Frame pipeline:** validation, timestamps, source metadata, bounded processing.
- **Perception adapters:** replaceable interfaces for object detection and scene understanding.
- **Visual memory:** opt-in, user-controlled storage with clear retention controls.
- **Voice bridge:** connect visual events to an assistant through an explicit API.

### Development

Open this repository in Android Studio and allow Gradle sync. The initial source is a small Kotlin Android app skeleton. Add the Android SDK and a compatible JDK through Android Studio.

### Safety and privacy

SS.VISION must not capture camera or screen content covertly. It must show the active capture state, request Android permissions at runtime, and stop capture when the user stops it. Do not upload frames unless the user has clearly enabled a feature that requires it.

### Status

SV-01 foundation is being assembled. No live camera or screen capture is claimed until its Android implementation and device tests are complete.
