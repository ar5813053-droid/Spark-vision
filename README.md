# Spark Vision

**By FeatherTech**

DIY spatial-computing environment inspired by Apple Vision Pro / visionOS.

**Current release: Phase 1 — Camera & Stereo Foundation** (`0.1.0-phase1`)

---

## Phase 1 Scope

| Feature | Status |
|---------|--------|
| Native Android app (Kotlin + Jetpack Compose) | Yes |
| Rear-camera live passthrough | Yes |
| Landscape immersive display | Yes |
| Side-by-side stereo rendering (OpenGL ES 3.0) | Yes |
| Same camera image in both eye regions | Yes |
| Separate left/right viewports | Yes |
| Gyroscope / rotation-vector head orientation | Yes |
| Virtual 3D test cube with per-eye projection | Yes |
| VR calibration controls + DataStore persistence | Yes |
| Camera interruption recovery | Yes |
| Basic FPS / status overlay | Yes |
| GitHub Actions debug APK workflow | Yes |

**Out of scope for Phase 1:** ARCore 6DoF, hand tracking, spatial windows, Spark AI, world mapping, immersive environments.

---

## Architecture

```
CameraX Preview
    -> Custom SurfaceProvider
    -> Surface (backed by SurfaceTexture)
    -> GL_TEXTURE_EXTERNAL_OES
    -> OpenGL ES 3.0 camera shader
    -> Stereo side-by-side output (left | right)

Sensors (gyro / rotation vector)
    -> OrientationTracker (quaternion + 4x4 matrix)
    -> Per-eye view matrices for virtual geometry
```

### Package layout

```
com.feathertech.sparkvision
├── MainActivity / SparkVisionApp
├── navigation/
├── ui/ (dashboard, calibration, spatial, theme, components)
├── core/
│   ├── camera/     CameraController
│   ├── renderer/   StereoRenderer, SpatialGlSurfaceView, EyeCamera, ShaderProgram
│   ├── sensors/    SensorController, OrientationTracker
│   └── settings/   CalibrationRepository (DataStore)
└── common/model/   CalibrationSettings
```

---

## Requirements

- **Target device:** POCO X3 Pro (Snapdragon 860, 8 GB) or any API 26+ device with rear camera + gyroscope
- **Min SDK:** 26
- **Compile / Target SDK:** 35
- **OpenGL ES:** 3.0
- **JDK:** 17 (for local / CI builds)

---

## Build (GitHub Actions — recommended for phone-only development)

1. Push to `main` (or run **Actions → Android Debug Build → Run workflow**).
2. Wait for the workflow to finish.
3. Download the artifact **`spark-vision-debug-apk`**.
4. Transfer the APK to the phone and install (enable "Install from unknown sources" if needed).

The workflow:

- Sets up JDK 17 + Android SDK
- Runs unit tests
- Builds `assembleDebug`
- Uploads the debug APK

No release keystore is required for the debug build.

### Local build (optional)

```bash
./gradlew testDebugUnitTest assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

---

## Physical testing (POCO X3 Pro + VR Box)

1. Install the debug APK.
2. Grant **Camera** permission on first launch.
3. Open **Calibration** and set IPD / alignment / distance to match your VR Box.
4. Tap **Start Immersive View** (forces landscape).
5. Place the phone in the VR Box.
6. Confirm:
   - Live rear-camera image appears in **both** eye halves
   - Virtual cube is visible and shifts with head rotation
   - Left/right halves are correctly divided
7. **Tap** the status overlay to recenter orientation.
8. **Long-press** the status overlay to exit immersive mode.
9. Background the app and return — camera should recover.
10. Kill and relaunch — calibration values should persist.

**Notes**

- Phase 1 duplicates the **same** monocular camera image into both eyes. This does **not** create real-world stereo depth.
- The virtual cube uses separate left/right projections to demonstrate binocular disparity.
- Software IPD does **not** change physical lens spacing.
- Target resolution is 1280×720; actual resolution depends on device CameraX selection.
- Do not treat on-device FPS as guaranteed until measured on your unit.

---

## Calibration parameters

| Parameter | Range | Meaning |
|-----------|-------|---------|
| IPD Offset | -0.15 … 0.15 | Software inter-pupillary offset |
| Horizontal Alignment | -0.2 … 0.2 | Left/right image shift |
| Vertical Alignment | -0.2 … 0.2 | Up/down image shift |
| Virtual Object Distance | 0.5 … 10 m | Cube distance |
| Image Scale | 0.7× … 1.5× | Camera image scale |

Persisted via **DataStore Preferences**.

---

## Privacy

- Requests **only** the `CAMERA` permission.
- No microphone permission.
- No background capture.
- No recording or network upload of camera frames.
- Camera is stopped in `onPause`.

---

## Known limitations (Phase 1)

- Monocular passthrough only (no true stereo camera depth).
- Rotation-only tracking (no positional 6DoF).
- No lens distortion correction for specific VR Box optics.
- No asynchronous timewarp / reprojection.
- Debug overlay is minimal; no full performance HUD.
- Adaptive icons provided; branding assets are placeholder.

---

## License

MIT — see [LICENSE](LICENSE).

Copyright (c) 2026 ar5813053-droid / FeatherTech.
