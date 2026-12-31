# PowerPOS Kotlin — testing rule

## Always test on the Honor X7

This project must be tested on the **Honor X7** (Honor Pad X7, model `JMS-L09`) only.

- After every update or rebuild, install the new build and test it on the Honor X7 before reporting it complete.
- Check `adb devices -l` before testing. Identify the device by model `JMS-L09` (reported as Honor Pad X7) and confirm connectivity with `adb shell getprop ro.product.model`. If it is not listed, stop and ask for the Honor X7 to be connected; do not substitute another phone, tablet emulator, or the mi5tablet.
- When more than one device is attached, pass the Honor X7 serial explicitly to every `adb` command with `-s <serial>`.
- Install updates in place without wiping existing app data. Prefer an in-place update and avoid uninstalling the app.
- After installing, launch the app on the Honor X7 and verify the changed screens and flows before reporting the work complete.
- Capture README screenshots and test notes from the Honor X7 unless a document explicitly labels an image as coming from an older device.
