# WATTIFY

**WATTIFY** is a local-first Android charging monitor built with Kotlin, Jetpack Compose, Material 3, Room, and DataStore. It reads battery properties exposed by Android and never fills missing readings with sample values.

## At a glance

| | |
|---|---|
| Platform | Android 8.0+ (API 26) |
| UI | Jetpack Compose + Material 3 |
| Local storage | Room + DataStore |
| Network permission | None |
| Languages | English, with core Hindi and Punjabi labels |

## What it does

- Live dashboard for battery percentage, voltage, current, temperature, charging status, source, and estimated battery-side power.
- Live charts for power, voltage, current, temperature, and battery percentage, with 5- and 30-minute windows.
- On-device charging-session history, captured samples, summaries, filters, and delete/clear actions.
- CSV history export, PDF session summaries, and shareable summary text.
- System, light, dark, and AMOLED themes, plus optional local charging and battery-threshold notifications.
- Diagnostics that explain when Android or the device does not expose a supported battery reading.

## Accuracy and limitations

Power is estimated only while charging and only when current and voltage pass sanity checks:

```text
battery-side W = voltage (mV) × current (mA) ÷ 1,000,000
```

This is a battery-side estimate, not a measurement of adapter output. Android's standard battery APIs do not reliably expose proprietary fast-charge protocols, exact charger wattage, battery health, cycle count, or design capacity across devices; WATTIFY does not infer those values. Time-to-full appears only after the app observes a real upward battery-percentage trend.

Session capture runs in the app's monitoring process. WATTIFY does not use an always-on foreground service, so Android may pause monitoring or notifications after the app is backgrounded or its process is stopped. Device behavior varies by manufacturer. No emulator or physical-device runtime test was available for this build; see [QA results](QA-RESULTS.md) for the checks that were completed.

## Downloads

- [Debug APK](WATTIFY-debug.apk) — signed with Android's standard debug key; intended for testing.
- [Unsigned release APK](WATTIFY-release-unsigned.apk) — **not signed for distribution**. Configure your own release keystore and sign it before distributing; see [build and install](BUILD_AND_INSTALL.md).
- [Android Studio project ZIP](WATTIFY-Android-Studio-Project.zip)

## Build and test

Open the [`wattify/` project folder](wattify/) in Android Studio, or run from the repository root:

```bash
cd wattify
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
```

Requirements, install steps, and release-signing instructions are in [BUILD_AND_INSTALL.md](BUILD_AND_INSTALL.md). The test scope and device checklist are in [TESTING.md](TESTING.md).

## Project structure

```text
.
├── wattify/                         # Android Studio project source
├── WATTIFY-Android-Studio-Project.zip
├── WATTIFY-debug.apk
├── WATTIFY-release-unsigned.apk
├── BUILD_AND_INSTALL.md
├── PRIVACY_POLICY.md
├── TESTING.md
├── QA-RESULTS.md
└── SHA256SUMS.txt
```

## Privacy

Charging history and preferences are stored on-device. The app has no network permission, account, advertising, or analytics SDK. The [privacy policy template](PRIVACY_POLICY.md) is included for review before any store publication.
