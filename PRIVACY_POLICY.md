# WATTIFY Privacy Policy (Template)

**Effective date:** [Set before publication]

WATTIFY is an offline-first Android battery and charging monitor. This template describes the current app build and must be reviewed and updated by the publisher before release, especially if the app's permissions, libraries, or data handling change.

## Information handled on this device

WATTIFY reads battery properties made available by Android, such as charge level, voltage, current, temperature, charging status, power source, battery technology, and charge counter when supported. While its monitoring process is active, it stores charging-session times, start/end percentage, measured sample values, and session summaries in a local Room database. Theme, alert, haptic, and onboarding preferences are stored locally with Android DataStore.

## Collection and sharing

The current build has no internet permission, account registration, advertising SDK, analytics SDK, or app-operated upload service. Battery readings, session history, and preferences are not sent by WATTIFY to a developer-operated server. If you choose to export or share a CSV, PDF, or session summary, Android opens the destination or sharing app you select; that destination's own privacy practices then apply.

## Permissions

WATTIFY requests Android notification permission on supported Android versions only if you enable charging alerts. Sensor readings use Android's battery APIs and do not require location, camera, contacts, or storage permissions. File export uses Android's system document picker.

## Retention and deletion

Records remain in the app's private local storage until you delete individual sessions, clear all history, clear WATTIFY's app data, or uninstall the app. The manifest disables Android app-data backup for this build. Exported files are saved wherever you selected them and are not removed when app history is cleared.

## Children's privacy and changes

WATTIFY does not knowingly collect or transmit personal information from children. If app behavior or applicable legal requirements change, the publisher should update this policy and the effective date before distributing that version.

## Contact

Publisher contact: [Add the publisher's support email or website before publication]
