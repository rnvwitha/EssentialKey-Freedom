# EssentialKey Freedom · KeyShift

Give the Essential Key on your Nothing Phone (3a) a shortcut for each gesture. Double tap to pause a song, hold to open notifications, or pick an app from your launcher.

**Experimental preview** · Android 11 or newer · No root · Works while unlocked

[Download the signed APK](https://github.com/rnvwitha/EssentialKey-Freedom/releases/download/v0.2.1/KeyShift-0.2.1.apk) · [Release notes and checksum](https://github.com/rnvwitha/EssentialKey-Freedom/releases/tag/v0.2.1) · [Report a device result](https://github.com/rnvwitha/EssentialKey-Freedom/issues/new?template=device-report.md)

> **Phone (3a) testing is ongoing.** Nothing OS decides which key events reach Android accessibility services. Essential Space or Recorder may still run alongside a shortcut. KeyShift leaves those system apps installed and enabled.

## Upgrading from 0.1

Install the preview over the old APK. Version 0.2.1 addresses the “Shortcut unavailable” error when opening installed apps from the accessibility service. Your saved app selections carry over. Tap an assigned gesture and choose **Run current action**, then test the same gesture with the phone unlocked.

## Try it on your phone

1. Install the APK and open **KeyShift**. Review the accessibility notice.
2. Tap **Open accessibility settings** and enable KeyShift if you trust it. Return to the app.
3. Tap **Test Essential Key**. Within ten seconds, press and release only the Essential Key. If another app opens, return to KeyShift.
4. Confirm with **Use detected key** only if you pressed the correct button. KeyShift shows the Android key code and the Linux scan code. Some Nothing devices [report `0 / 250`](https://github.com/KoukeNeko/EssentialKeyTools#readme).
5. Play some music and double press. To change a shortcut, tap its gesture and choose an action or a launcher app.

| Gesture | Default on a new install |
| --- | --- |
| Single press | No action, to avoid a second action alongside Nothing OS |
| Double press | Play / pause |
| Triple press | Camera |
| Hold for 550 ms | Notifications |

The gap between taps can be up to 320 ms. All four gestures can also take a screenshot. Android handles the screenshot and its storage. **No action** runs no KeyShift command. To release the button completely, tap **Stop remapping**. To stop receiving events, disable KeyShift in Android Accessibility.

## If a gesture does nothing

- **No eligible signal received** means Android did not deliver a supported event during the test. Check that the phone is unlocked and the service is active. Android can give key filtering to another accessibility service. Some firmware reserves the button.
- **Press detected without a release** means KeyShift could not confirm a complete tap. Test again with a short press. A failed test keeps the previous mapping.
- **A key was detected but the shortcut fails** — open the gesture and tap **Run current action**. This option appears for an assigned action while the service is connected. If the action works there, the issue may be key delivery or timing. Media controls need a media session. Android can restrict app launches or screenshots.
- **Accessibility is unavailable** — your Android build or device policy may restrict downloaded services. KeyShift cannot remap the key without this permission.

## Privacy

Android can send hardware key events to the accessibility service while it is enabled. The [service](app/src/main/java/app/keyshift/local/Keys.java) filters events locally. KeyShift saves the confirmed key identifier and selected shortcuts in app preferences. It does not keep a keystroke history, request screen content, or use the internet. The action picker queries launcher apps on the device. An app opened by a shortcut has its own permissions and privacy practices.

## Build and test

Open this folder in Android Studio, or use JDK 17 with Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` to your SDK directory. The first build downloads Gradle and test dependencies.

```sh
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is in `app/build/outputs/apk/debug/`. On Windows use `gradlew.bat`. The [Robolectric tests](app/src/test/java/app/keyshift/local/KeyShiftTest.java) simulate Android 15, including the setup screen, key learning and gesture timing. They cannot reproduce Nothing OS hardware policy.

For an unsigned build run `./gradlew assembleRelease` and sign the APK in `app/build/outputs/apk/release/` with your own private key. The preview signing key is excluded from this repository. Android requires matching signing certificates for updates. Uninstalling a differently signed build clears its settings.

[MIT license](LICENSE) · Independent project, unaffiliated with Nothing.
