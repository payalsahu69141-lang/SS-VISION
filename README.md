# SS.VISION

Android-first, permission-based synthetic vision software.

## Current milestone: SV-02 — Real-time camera vision

The app includes a user-started CameraX preview and an on-device ML Kit object-detection stream.

### Implemented
- Explicit Android runtime camera permission.
- CameraX back-camera preview.
- Live frame analysis using KEEP_ONLY_LATEST backpressure.
- On-device ML Kit object detection and basic label classification.
- Visible Start camera and Stop camera controls.
- No frame upload or persistent image storage.

### Planned modules
- **Screen input:** Android MediaProjection consent flow; never silent capture.
- **Frame pipeline:** timestamps, source metadata, bounded processing and metrics.
- **Perception adapters:** replaceable interfaces for custom object detection and scene understanding.
- **Visual memory:** opt-in, user-controlled storage with clear retention controls.
- **Voice bridge:** connect visual events to an assistant through an explicit API.

## Build and test
1. Open this repository in Android Studio.
2. Install Android SDK 35 and JDK 17 through Android Studio.
3. Sync Gradle and run the app on a physical Android device.
4. Tap Start camera and grant camera permission.
5. Point the camera at ordinary objects; detected labels and confidence scores should appear below the preview.
6. Tap Stop camera to stop frame analysis and release the camera.

A physical device is recommended. Build and device tests must still be run before this milestone is considered verified.

## Privacy
Camera capture starts only after the user taps Start camera and grants Android permission. The app shows a visible preview and Stop camera control. Frames are processed locally by the bundled ML Kit detector; this implementation does not upload or save frames.
