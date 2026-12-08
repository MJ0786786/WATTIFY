# WATTIFY build and verification

- Clean Gradle run completed successfully: `clean testDebugUnitTest assembleDebug assembleRelease`.
- Automated unit tests: 3 passed; 0 failures, errors, or skips.
- Android Lint: 0 errors; 14 advisory warnings and 1 hint remain.
- Both APKs report application label `WATTIFY`, minimum SDK 26, target SDK 36, and package IDs `com.wattify.app.debug` (debug) and `com.wattify.app` (release).
- The release manifest declares notification permission and AndroidX's internal dynamic-receiver permission; no internet permission is declared.
- The debug APK signature verifies. The release APK is intentionally unsigned; follow `BUILD_AND_INSTALL.md` to configure a local signing key and sign it for distribution.
- No emulator or physical Android device was attached, so installation and runtime behavior could not be tested on hardware.
