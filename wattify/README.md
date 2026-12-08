# WATTIFY

**WATTIFY** is a local-first Android charging monitor built with Kotlin, Jetpack Compose, Material 3, Room, and DataStore. It reads battery properties exposed by Android and never fills missing readings with sample values.

## What is included

- Live dashboard for battery percentage, voltage, current, temperature, charging status, source, and battery-side power estimate.
- Real-time 1.5-second sensor refresh while the app process is active. Missing sensor values are shown as **Not supported**.
- Live charts for estimated power, voltage, current, temperature, and battery percentage, with 5- and 30-minute windows. The chart has no seeded/demo data.
- Local charging-session history in Room, captured sensor samples, session summaries, session detail, 7-day/30-day/all filters, and delete/clear actions.
- CSV history export, PDF session summary export, and shareable session summary text.
- Battery information and diagnostics that explain why Android's standard public APIs do not provide reliable battery-health, cycle-count, full-charge-capacity, or design-capacity values on many devices.
- System/light/dark/AMOLED themes, haptic feedback for settings switches, optional local charging/80%/100%/high-temperature notifications, onboarding, splash branding, and privacy/about screens.
- English resources plus core Hindi and Punjabi labels; the app follows the Android device locale and falls back to English for untranslated copy.

## Accuracy and limitations

`BatteryManager.BATTERY_PROPERTY_CURRENT_NOW` is read in microamps and converted to milliamps. The displayed current magnitude is given a negative sign when Android reports discharging. Power is calculated only while charging and only when both current and voltage pass sanity checks:

`battery-side W = voltage (mV) × current (mA) ÷ 1,000,000`

This is a **battery-side estimate**, not a measurement of adapter output. Android's ordinary battery APIs cannot identify proprietary fast-charge protocols or exact charger wattage. Estimated time-to-full appears only after a real upward battery-percentage trend has been observed; otherwise the app says there is not enough trend data. Full/design capacity and health are never inferred.

Session capture runs in the app's monitoring process. The app does not run an always-on foreground service, so Android may pause/stop monitoring and notifications after the app is backgrounded or its process is killed; do not treat it as a guaranteed background alarm. An unfinished locally saved session is recovered when the app starts again. Battery-specific behavior still varies by manufacturer and hardware.

This is a functional first release of the core monitor, not a claim that every optional item in a broad product brief is implemented. Home-screen widgets, a Quick Settings tile, indefinite background monitoring, direct charging-protocol detection, multi-unit preferences, historical voltage/current/temperature charts, and full Hindi/Punjabi translation remain out of scope. No runtime test on a physical Android device or emulator was possible in the build environment; the current QA is a clean Android build plus JVM calculation tests.

## Architecture

- **UI:** Jetpack Compose + Material 3 (`ui/`), with a custom typography/color treatment and reusable metrics, settings, detail rows, and Canvas charts.
- **State:** `WattifyViewModel` exposes a lifecycle-collected `StateFlow` and handles session aggregation and notification decisions.
- **Data:** `ChargingRepository` coordinates `BatteryReader` and Room; `WattifyDatabase` stores sessions and actual sensor samples; `PreferencesRepository` stores local settings in DataStore.
- **Minimum Android:** API 26 (Android 8.0); compile SDK 36; target SDK 35.
- **Permissions:** notification permission is the only declared user-facing runtime permission. There is no `INTERNET` permission or account requirement.

## Build and install

See [BUILD_AND_INSTALL.md](BUILD_AND_INSTALL.md) for Android Studio, command-line, APK, and release-signing steps. A debug APK and an unsigned minified release APK are produced by the build.

## Test

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
```

The unit tests cover power conversion, missing readings, charging-state gating, and implausible sensor values. See [TESTING.md](TESTING.md) for the checks performed and device QA checklist.

## Privacy

Charging history and preferences are stored on-device. The app has no network permission, account, advertising, or analytics SDK. The [privacy policy template](PRIVACY_POLICY.md) is included for review before any store publication.
