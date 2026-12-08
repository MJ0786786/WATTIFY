# WATTIFY testing

## Automated checks

Run:

```bash
./gradlew testDebugUnitTest
```

The current JVM test suite verifies:

- 4,850 mV × 3,120 mA produces a 15.132 W battery-side estimate.
- No power estimate is returned while not charging or when either sensor reading is absent.
- Implausible voltage/current readings are rejected.

A clean `testDebugUnitTest assembleDebug assembleRelease` build completed successfully with the current source. The test report is generated at `app/build/reports/tests/testDebugUnitTest/index.html`.

## Manual device QA before release

Use at least one API 26+ device, then repeat on additional manufacturers where possible:

1. Open WATTIFY while unplugged; confirm percentage, status, voltage/current/temperature support labels and no invented watts.
2. Connect USB, AC, and wireless sources if available; check status/source changes and observe battery-side power only when both current and voltage are supported.
3. Confirm current direction while discharging and charging; compare the app's sensors with Android/device diagnostics without assuming adapter output.
4. Leave the app open for several minutes; confirm live chart samples reflect real readings, and the time-to-full remains unavailable until a measured percentage trend exists.
5. Charge and disconnect; verify a persisted session, correct duration, summary, actual sample chart, CSV export, PDF export, and share text.
6. Close and reopen during a session; verify unfinished-session recovery. Repeat after force-stop and manufacturer battery restrictions to document their behavior.
7. Deny notifications, then enable them in Settings; verify graceful behavior. On API 33+, confirm the runtime notification prompt appears only when alerts are enabled.
8. Try unsupported/empty properties, low battery, 80% and full charge alerts, high temperature reporting, dark/light/AMOLED themes, large fonts, and system animation/accessibility settings.
9. Test CSV/PDF export cancellation, storage-provider errors, deletion of one session, and clearing all history.

No emulator or physical device was attached in the build environment, so these runtime checks remain to be performed by the release tester. Ordinary API testing also cannot confirm proprietary fast-charge protocol reporting.
