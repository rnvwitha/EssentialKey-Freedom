## KeyShift 0.2.1 for Nothing Phone (3a)

**Installed app shortcuts** now launch from the accessibility service with the Android flag required to start a new task. The 0.1 build could show “Shortcut unavailable” for every installed app even when system actions worked. KeyShift keeps your saved app selection and looks for a current launcher entry in the same package if the old one has gone away.

**Upgrading from 0.1 or 0.2.0?** Install this APK over your current copy. Tap the assigned gesture and choose **Run current action**. Try the physical button with the phone unlocked. You only need to run key setup again if there is no mapping.

This preview maps single, double and triple presses and a 550 ms hold while your phone is unlocked. Choose play/pause, camera, notifications, screenshot, a launcher app or no action. The app needs no root or internet permission.

**Device testing is ongoing.** Nothing OS can reserve the Essential Key or open Essential Space alongside your shortcut. KeyShift does not disable system apps.

### First install

1. Install **KeyShift-0.2.0.apk** from the assets below. The SHA-256 checksum is in the matching `.sha256` file.
2. Open KeyShift and review the accessibility notice. Android can send hardware key events to the service while it is enabled. The service does not read screen contents or save keystroke history.
3. Enable KeyShift in Accessibility, then tap **Test Essential Key**. Press and release the button once within ten seconds. Confirm only the key you just pressed.
4. Play music and double tap to test play/pause. Single press is unassigned by default. Tap a gesture to change it or try its assigned shortcut with **Run current action**.
5. To turn it off, tap **Stop remapping** and disable KeyShift in Accessibility.

### Changes since the first test APK

- Learning checks for both press and release. A failed test preserves your previous mapping.
- Single press defaults to no action and screenshots are opt-in. Review your gesture settings after an update.
- The package ID and signing certificate match the 0.1 test build.

[Report how it works on your phone](https://github.com/rnvwitha/EssentialKey-Freedom/issues/new?template=device-report.md). Include the model, OS build and test status. Please omit device identifiers and personal data.
