# PowerPOS Kotlin — testing rules

## Designated test devices

Test PowerPOS Kotlin on all three designated devices:

- **Honor X7** — Honor Pad X7, model `JMS-L09`, Android 15.
- **Xiaomi Mi 10T Pro** — referred to as `mi10tpro`, model `M2007J3SG` (codename `apollo`), Android 12 / API 31.
- **Xiaomi Pad 5** — referred to as `mi5tablet`, model `21051182G` (codename `nabu`), Android 13 / API 33.

Do not substitute an emulator or any other device.

## For every update or rebuild

- After every app update or rebuild, install the new build and test it on all three designated devices before reporting it complete.
- Check `adb devices -l` before testing. Confirm each device's identity with `adb shell getprop ro.product.model`. If any designated device is missing, stop and ask for it to be connected or paired, and report clearly which device still needs testing.
- When more than one device is attached, pass the specific device serial (USB) or `host:port` (wireless) explicitly to every `adb` command with `-s <serial>`.
- Install updates in place without wiping existing app data. Prefer an in-place update and avoid uninstalling the app unless the user explicitly asks.
- After installing, launch the app and verify the changed screens and flows on the device(s) before reporting the work complete.
- Capture README screenshots and test notes from a designated test device, and identify which device the capture came from.

## Wireless ADB pairing (Mi 10T Pro)

- Wireless debugging pairing codes and ports are short-lived. Ask for a fresh IP:port and six-digit code whenever pairing is needed, and keep the device's "Pair device with pairing code" dialog open until pairing finishes.
- Never commit pairing codes, ADB keys, tokens, or private device addresses to the repository.
- Pair with `adb pair <host:port> <code>`. The pairing endpoint is separate from the normal wireless debugging connection endpoint; after pairing, connect with the IP and port shown on the device's main Wireless debugging screen, then confirm with `adb devices -l`. If the pairing port refuses connections, ask the user to reopen the pairing dialog and provide the new endpoint and code; do not reuse an old code.

## Known Mi 10T Pro ADB restrictions (2027-01-01)

- Wireless pairing and `adb connect` work, and the device reports `M2007J3SG` / `apollo` / Android 12.
- On this unit MIUI can reject ADB APK installs with `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user` and rejects `adb shell input` with `SecurityException: Injecting to another application requires INJECT_EVENTS permission`.
- "Install via USB" and "USB debugging (Security settings)" are off on this unit; MIUI's own verification for either fails with "Insert your SIM card" because no SIM card is inserted.
- On 2027-01-01 the 2.1.0–2.3.0 builds were installed through MIUI File Manager → Package installer, following the on-device install and Play Protect prompts, and the UI was driven with UiAutomator accessibility actions (`ACTION_CLICK` / `ACTION_SET_TEXT`) because shell input injection was blocked.
- Later on 2027-01-01, after enabling "Install unknown apps" for PowerPOS through Android Settings and accepting MIUI's security warning, `adb install -r` succeeded for the 2.4.1 build. Shell input injection remained blocked. Try enabling unknown apps first; if MIUI again returns `INSTALL_FAILED_USER_RESTRICTED`, fall back to the on-device installer.
- MIUI's "Open with" resolver may expose the Package installer as a GridView tile that accessibility cannot activate; prefer `adb install -r` after enabling unknown apps, or the File Manager → Package installer path.
- Do not report a Mi 10T Pro pass complete until the build is installed, launched and tested on it. For future builds, repeat the install and accessibility-driven pass, or insert a SIM and enable the developer switches before relying on ADB.
