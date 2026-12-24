# GPS CONTROL CENTER PRO ULTIMATE v2

A native Android GPS diagnostics and geofence utility built with Kotlin and Android platform APIs.

## Features
- GPS monitor: provider state, coordinates, speed, altitude and timestamp.
- GNSS satellite visibility and satellites used in fix (device/API dependent).
- Horizontal accuracy indicator and sample age.
- Local location history (up to 500 samples).
- Geofence distance using the Haversine formula.
- Three-state geofence result: inside, outside, or uncertain near the boundary.
- Configurable center latitude/longitude, radius, and sampling interval.
- CSV and JSON export using Android's document picker.
- Android location settings and app permission shortcuts.
- Local-only storage; no account, backend, or network permission.

## Compatibility
- Minimum Android: 8.0 (API 26)
- Target Android: 14 (API 34)
- Compile SDK: 35
- Package: `com.gpscontrol.pro`
- JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3, Kotlin 2.0.21.

## Build on GitHub
1. Create a repository.
2. Upload the **contents** of this folder to the repository root.
3. Open **Actions**.
4. Run **Build GPS Control Center Pro Ultimate**, or push to `main`/`master`.
5. When the workflow succeeds, open the run and download artifact `GPS-Control-Center-Pro-Ultimate-v2-APK`.
6. Install the debug APK on an Android device and grant location permission.

## Local build
Requires JDK 17, Android SDK Platform 35 and Gradle 8.9:
```bash
gradle :app:assembleDebug
```

## Important boundaries
- GPS sampling runs only while this app is in the foreground; it stops when the app pauses.
- Geofence evaluation is a local advisory calculation, not an official attendance decision.
- Haversine calculates surface distance between two coordinates; it does not authenticate a person or prove attendance.
- GPS accuracy is an estimate and can vary by device, environment and firmware.
- The app cannot force the GPS radio on, override Android location, or control another app's GPS.
- No background tracking, anti-spoofing guarantee, SI-SENSI integration, or attendance-system bypass is provided.
- Debug APK is for testing. Real-device QA and a properly signed release build are required before distribution.
