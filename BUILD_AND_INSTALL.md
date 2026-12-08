# Build and install WATTIFY

## Requirements

- Android Studio with Android SDK Platform 36 and Build Tools 36.0.0.
- JDK 17 or newer (Android Gradle Plugin 8.13.2; Gradle wrapper 8.13).
- Android 8.0 / API 26 or newer for installation.

Open the `wattify/` folder in Android Studio and allow Gradle sync. Android Studio creates the machine-specific `local.properties`; it is intentionally excluded from version control. To use the command line, set `JAVA_HOME` to a JDK and ensure the Android SDK is installed/configured.

## Build and tests

From the project root:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
```

On Windows, use `gradlew.bat` in PowerShell or Command Prompt. The debug APK is at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The release output without a signing key is:

```text
app/build/outputs/apk/release/app-release-unsigned.apk
```

The debug build is signed with Android's standard debug key and uses application ID `com.wattify.app.debug`. Install it with Android Studio's Run action or:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The production application ID is `com.wattify.app`.

## Sign a release from the command line

Create a private upload/release keystore locally and keep a secure backup. Do not commit the `.jks` file or passwords. This command prompts for the keystore details rather than putting passwords in shell history:

```bash
keytool -genkeypair -v -keystore wattify-release.jks -alias wattify -keyalg RSA -keysize 3072 -validity 10000
```

For this Gradle build, provide the path, alias, and passwords as environment variables in the same local shell, then build:

```bash
export WATTIFY_KEYSTORE_PATH="$PWD/wattify-release.jks"
export WATTIFY_KEY_ALIAS="wattify"
read -r -s -p "Keystore password: " WATTIFY_STORE_PASSWORD; echo; export WATTIFY_STORE_PASSWORD
read -r -s -p "Key password: " WATTIFY_KEY_PASSWORD; echo; export WATTIFY_KEY_PASSWORD
./gradlew assembleRelease
```

If the key password is the same as the store password, enter it at both prompts. When all four variables are present, Gradle signs the release build; otherwise it deliberately leaves the release unsigned. Keep this same keystore for every future update or Android will reject the update as signed by a different key.

Alternatively, use Android Studio's **Build → Generate Signed Bundle / APK… → APK**, create/select a keystore, and follow its signing wizard.

## Release checklist

Before distributing a signed build, review the privacy policy, test on the intended Android versions and manufacturers, verify notification permission behavior, and keep the signing key backed up. This project has no release signing key embedded.
