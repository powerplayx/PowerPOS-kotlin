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
- RawBT printer settings are device-local. For any pass that includes receipt printing, check the auto-cut profile on each designated device and print a receipt from PowerPOS on each.
- For a build that changes shop identity, logo handling or receipts, verify the demo logo, logo upload/remove and the receipt preview on each designated device.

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
- Installing a new helper package with ADB was still rejected with `INSTALL_FAILED_USER_RESTRICTED`; `adb install -r` worked for updating the already-installed PowerPOS package. To drive the Mi without installing an APK, run `/system/bin/uiautomator runtest <jar> -c <class> -e runner <class>` with a custom runner that extends `UiAutomatorTestRunner`, overrides `run(...)`, and connects through `UiAutomationShellWrapper`. The stock runner fails on Android 12 with `ClassNotFoundException: android.test.RepetitiveTest`.
- When the Mi screen is off, injecting `KEYCODE_WAKEUP` did not wake it. Temporarily simulating a charger with `adb shell dumpsys battery set ac 1` woke the screen; restore the device with `adb shell dumpsys battery reset` afterwards.
- Do not report a Mi 10T Pro pass complete until the build is installed, launched and tested on it. For future builds, repeat the install and accessibility-driven pass, or insert a SIM and enable the developer switches before relying on ADB.

## Receipt auto-cut (RawBT)

- PowerPOS sends the receipt to Android's print framework as PDF. RawBT converts it to ESC/POS and emits the cut; there is no PowerPOS-side cut command or app preference to change.
- RawBT 7.1.2 setup for the Xprinter 80 mm profile: **MORE SETTINGS** → **Paper cut** = `fullCut1 - GS;V;0`, **Count of lines scrolling** = 2; **Document template** → **Paper cut** ticked; **Advanced settings** → **Cut paper between pages → when printing pdf or print job** unticked. The per-page option duplicates the template footer cut and produces two cuts for a one-page receipt.
- Check these settings on every device; RawBT does not sync its printer profiles. After reinstalling RawBT or recreating the profile, print a receipt from PowerPOS to Xprinter 80mm and confirm the spooler job reaches `STATE_COMPLETED` (state 5).
- The Xprinter occasionally drops the first connection after idle with a five-second socket timeout. Retry the print; the retry normally completes.

## Shop logo

- The shop logo path lives in `shops.image_path`; files live in `filesDir/shop/` and are app-private. Uploads are normalized to PNG, capped at 1200 px per side, with a 12 MB input limit. Replacing or removing a logo deletes the old app-private file, saves the new PNG as the mirror `Download/PowerPOS/shoplogo.png`, or removes that mirrored copy.
- `initialize()` seeds the demo shop with `demo_shop_logo.png` only when `app_meta.demo_shop_logo_seeded` is absent, the shop still has code `POWERPOS` / name `PowerPOS Demo Shop`, and no logo is set. The flag stays set after removal, so a removed logo is not re-seeded. To retest the seed, clear the app database and `filesDir/shop`.
- The logo appears on sign-in, the navigation drawer, the Shop settings preview, the receipt preview and in the printed HTML5 receipt. Plain-text receipt copy and share intentionally contain no image.
- On the Mi the photo picker exposes items by generated descriptions such as `Photo taken on ...`; use the accessibility runner described above and select by its downloaded image or visible thumbnail. After upload tests, restore the original/demo logo, delete the pushed test images and original-logo backup files from `Pictures`, and keep the `Download/PowerPOS` mirror populated.

## Image backup folder

- Working product photos stay in `filesDir/products/` and the working shop logo stays in `filesDir/shop/`; these private files remain the source of truth. Every photo is also mirrored to shared storage `Download/PowerPOS` so the folder can be zipped as a backup.
- Product photos keep their private filenames in `Download/PowerPOS/<same name>`; the shop logo is always `Download/PowerPOS/shoplogo.png` regardless of its private UUID filename. The seed demo logo is mirrored too.
- `ImageBackup.kt` contains the sync manager and stores. API 29+ uses MediaStore Downloads (`MediaStoreImageBackupStore`) with no broad storage permission; API 28 and older use the public Downloads directory and `WRITE_EXTERNAL_STORAGE` (`LegacyImageBackupStore`, requested from `MainActivity` on first manual sync or available at startup).
- `PosRepository` mirrors on `saveShop` (logo set/replaced/removed), `ensureDemoShopLogo`, `saveProductImage`, `importPhoto`, and removes mirrors when `deleteUnreferencedProductImage`, `deleteProducts` or `deleteCategory` delete the private file. `PosViewModel` runs `syncImagesToBackup()` in the background after initial data load and exposes `backupImages(onDone)` for **Shop settings → IMAGE BACKUP → Back up images now**; `syncMissing()` copies only missing names and does not overwrite existing shared copies. The Settings card shows `Download/PowerPOS` and the result messages (`All images are already in Download/PowerPOS.` or `Images backed up to Download/PowerPOS · N new file(s).`).
- `ImageBackupTest` covers naming, MIME types, missing-file sync, replacement and deletion; `ImageBackupRepositoryTest` uses real SQLite/Robolectric to cover repository mirroring and cleanup. Update `AppStringsTest` for the Thai image-backup labels and messages.
- Device passes must verify on each designated device that `Download/PowerPOS` contains `shoplogo.png` plus one file per private product image with matching filenames and SHA-256, and that the logo upload/replace/remove/restore and receipt preview all work while the shared copy follows each change. Touch points cover startup sync, the manual button (all-present message, then restore a deleted shared copy and check `1 new file.`), background counts still climbing on large catalogues, and available-storage failure. Leave `Download/PowerPOS` populated after the pass: it is the feature's output, unlike pushed test images and temporary logo backups, which must be removed from `Pictures`; restore each device's original logo.

## Product barcode/QR scanner

- `BarcodeScannerActivity` hosts the full-window scanner in `ui/screens/BarcodeScannerScreen.kt`. It uses the back camera through CameraX and decodes luminance frames locally with ZXing in `BarcodeDecoder`; no Play Services or network is involved. Supported formats are QR, Data Matrix, Code 128/39/93, Codabar, EAN-13/8, UPC-A/E and ITF.
- The register's scan button launches the scanner. A successful result uses `EXTRA_CODE` and resolves an active product with `ProductCode.find` (trimmed and case-insensitive), then adds it or opens its add-ons. `RESULT_MANUAL` opens the existing manual barcode dialog. QR payloads are matched as plain product-code text, not URLs.
- The product editor's Barcode field launches the same scanner. A scanned value only replaces the field when `ProductCode.isValid` accepts it (1–64 letters, numbers, dots or dashes); otherwise the existing validation message is shown.
- Camera permission is requested when the scanner opens. If it is denied or no camera can start, manual entry remains available. The flashlight control is shown only when the camera has a flash unit (the Honor X7 has none; the Pad 5 and Mi 10T Pro do).
- Device passes must cover the permission prompt, live preview, manual fallback, product editor capture, and both 1D and QR results. In the current test setup the Mi's rear camera faces the PC monitor, so a large generated QR and Code 128 can be shown full-screen there for a deterministic scan-to-cart test. Remove temporary fixture products and carts afterwards. UiAutomator may return a null root transiently while the camera activity is active; retry the helper invocation.

## Category deletion

- Categories support add, rename, recolour and delete in `CategoryManagerDialog`. Deleting a category is a hard cascade: every product assigned to it (active or inactive), their product-option rows, the product rows, the category row, and the products' stored photos under `filesDir/products/` are removed. Photos still referenced by a product outside the category are kept.
- Completed sales (`sale_items`), receipts, reports, held-bill snapshots, stock movements and order events are not deleted. Held bills that reference removed products will fail to resume as unavailable, matching single-product deletion.
- The confirmation and success messages must continue to state that the category's products and stored photos are permanently deleted and that sales history is kept. There is no category-level image field; "category photos" means the product photos assigned to its products.
- Device passes should add a temporary category, add or import a product with a photo, edit the category, delete it, and verify the active product/category counts return to baseline, no product row (including inactive) remains, and the photo file count drops by the deleted products' unshared images. Remove temporary fixture folders, categories and photos afterwards. On the Mi the image picker is a reliable way to attach the fixture photo to a product created in the editor.
- The temporary Mi UiAutomator runner can emit `FATAL EXCEPTION: UiAutomation` / `Bad file descriptor` in its own process while driving the UI. Check the PID/process name: this is the helper, not PowerPOS; retry the action.

## Price tiers

- The three stored price tiers are numeric: `price_tier` 1 = **Walk-in**, 2 = **Member**, 3 = **VIP**. Keep those values and the fallback logic unchanged (Member and VIP fall back to Walk-in when set to 0). Only the user-facing labels changed from Price 1/2/3.
- Use `PriceTier.label(tier)` in `com.powerpos.mobile.domain.PriceTier` for all displayed tier names, including the product editor fields and validation messages, the register and cart chips, add-on guidance, held-bill pills, product price summaries, receipt metadata, stock movement notes, and the drawer and settings account lines.
- Thai labels are Walk-in (unchanged), Member → สมาชิก and VIP → VIP. The dynamic role, product-summary, add-on and default-tier messages translate the tier through `tier()` in `ThaiTranslations`.
- The add/import filename format (`price1_price2_price3`) and database columns keep their numeric names. Folder-import validation errors use the customer labels: Walk-in, Member and VIP.
- Device passes should open the product editor and confirm the three fields, check the register/cart tier chips and catalogue summary, and open a receipt to confirm its `Price:` value shows Walk-in, Member or VIP. Refresh the `add-ons.png`, `pending.png` and `receipt.png` screenshots when their visible tier labels change.

## Kitchen printer

- Shop settings store `kitchen_printer_enabled`, `kitchen_printer_hosts` (comma/semicolon separated; empty entries ignored, duplicates preserved), `kitchen_printer_port` (default 9100), `kitchen_printer_label` (default `Kitchen`) and `kitchen_printer_code_page` (default 20). Schema version 7 adds these columns and keeps older databases upgradeable in place.
- The manual **Send to kitchen** button appears in the open order only when kitchen printing is enabled. It sends the current cart items (description, quantity, unit and add-on names) plus the active order note; it must not complete the sale, clear the cart, change stock or write a sale. The inline `Kitchen ticket sent · N printer(s).` result must stay visible under the button inside the cart sheet; the global snackbar is hidden behind the modal sheet.
- The kitchen payload is **text-only ESC/POS over raw TCP**, encoded as TIS-620 on the configured Thai code page (20 = Thai character code 42 on most 80 mm printers). Do not add raster/bit-image/logo commands to this path. The customer receipt remains the HTML5/Android print path; do not send the kitchen ticket through RawBT or the print spooler.
- `KitchenTicketFormatter` wraps lines to 32 columns while keeping Thai combining marks with their base character. The payload initializes the printer, selects the code page, prints the label/order header, shop name, `Ref K-YYMMDD-HHMMSS`, time, note, items/options/units, a footer, five feed lines and a partial cut. The Test print includes Thai text.
- `KitchenPrinter.send` writes the exact bytes to every configured host over TCP. It retries a failed **connect** once after 600 ms, before writing any bytes; do not retry after bytes have been written, or a delivered ticket could be duplicated. Report each failed host without discarding successful hosts.
- Device passes must configure a reachable network printer, run **Test print**, send a cart with an add-on and verify the inline success message, then verify sales, pending bills and product stock are unchanged. Clear the cart and restore the shop's kitchen settings (disabled, blank hosts, default port/label/code page) afterwards. The physical Xprinter on the shop LAN can drop the first connection; the final build should recover automatically. Remove temporary Mi automation tooling and restore its simulated battery state after the pass.

## Receipt PromptPay QR

- When the shop has a valid PromptPay ID and the sale total is positive, `ReceiptHtml.document` embeds a self-contained inline SVG PromptPay QR generated locally from `PromptPay.buildPayload(shop.promptPayId, record.total)`; the caption is `PromptPay` with the configured account name when present. Invalid/blank PromptPay IDs and zero totals omit the QR block entirely.
- The receipt preview in `ReceiptDialog` shows the same PromptPay payload in both modes: the HTML preview embeds it in the HTML document, and the plain-text preview draws it with `QrCode`; copy/share remains plain text. The QR is generated on the device and must not call a network or image service.
- Device passes should set a temporary PromptPay phone/name in Shop settings, open a saved receipt, confirm the QR and account name in the preview, then choose **Print / PDF** and confirm the Android print dialog preview shows the HTML5 receipt with the shop logo, QR, account name and footer on one 80 mm page. Restore blank PromptPay fields afterwards.

## Email receipt PDF

- The receipt dialog's **Email PDF** action renders a native PDF with `ReceiptPdfWriter` (`android.graphics.pdf.PdfDocument`) from the same receipt data as `ReceiptHtml`: shop header/logo, items and add-ons, totals, PromptPay QR when configured, note and footer. It uses the bundled Sarabun fonts and mirrors the receipt fields and conditional rows. The 80 mm layout is a 227 pt-wide page with dynamic height (up to 14,400 pt, then pages); A4 is 595×842 pt with pagination. The selected **Paper** chip controls the emailed layout.
- Do not try to drive the WebView print adapter to a file for email. `PrintDocumentAdapter.LayoutResultCallback`/`WriteResultCallback` constructors are package-private, so the HTML print path stays with `PrintManager`; emailed PDFs use the native renderer.
- Emailed PDFs are written to `cacheDir/receipts/PowerPOS-<sanitized receiptNo>.pdf` and exposed with `FileProvider` (`${applicationId}.fileprovider`) through the `cache-path receipts` entry in `res/xml/update_paths.xml`. Regenerate for each email and treat the cache as disposable, not as a backup.
- `EmailRecipients.parse` splits recipients on `;`, `,` and new lines, trims whitespace, de-duplicates case-insensitively and validates addresses; invalid addresses must block PDF generation. `ReceiptEmail` builds the subject, short body and attachment filename. `ReceiptDialog` owns the IME-aware recipient dialog, progress state and error messages; `AppStringsTest` covers the Thai labels and dynamic invalid-address message. Tests: `EmailRecipientsTest` and `ReceiptEmailTest`.
- The email intent is `ACTION_SEND` with type `application/pdf`, `EXTRA_EMAIL` as a `String[]`, `EXTRA_SUBJECT`, `EXTRA_TEXT`, `EXTRA_STREAM` (the FileProvider URI), `ClipData` and `FLAG_GRANT_READ_URI_PERMISSION`. The app resolves the default `mailto:` handler with `PackageManager` — the manifest `<queries>` entry for `SENDTO`/`mailto` is required on Android 11+ — and opens that package directly with `setPackage`, falling back to the share sheet if no default mail app or direct launch fails. PowerPOS has no SMTP settings and stores no recipients or email credentials; the installed email app sends the message. Do not rely on `ACTION_SENDTO` with `mailto:` alone for attachments.
- Device passes must enter at least three recipients using both `;` and `,`, then confirm the default email app (Gmail on the Honor X7 and Pad 5; Thunderbird on the Mi 10T Pro on 2027-01-01) shows the correct recipient count/chips, subject, body with the total, and the `PowerPOS-<receiptNo>.pdf` attachment. Use dummy `example.com` recipients and never press Send.
- Pull the generated PDF from `cache/receipts` with `run-as`, confirm it starts with `%PDF`, check page count and MediaBox, extract the text, and render the page to verify the logo, header, items, add-ons, totals, baht amounts, footer and any PromptPay QR. Test both 80 mm and A4, the no-PromptPay and temporary-PromptPay cases (clear the shop fields afterwards), an invalid address (no PDF created), and the Thai dialog/error before restoring English. Clean up every test draft: Gmail drafts sync across the Honor and Pad, so deleting one on one device removes it for the account; discard Thunderbird drafts on the Mi. Remove temporary helper files and reset its simulated battery afterwards.

## HTML receipt preview

- `ReceiptDialog` opens with **HTML preview** on by default. The preview is rendered by `ReceiptHtmlPreview` from `ReceiptHtml.document` — the same self-contained HTML5 document used by the print path — so the logo, header, items, add-ons, totals, PromptPay QR, note and footer match the printout. Choosing another **Paper** chip regenerates the document in that layout.
- The in-app preview WebView must stay locked down: JavaScript, DOM storage, file/content access and network loads disabled, with `FORCE_DARK_OFF` on Android 10+. The logo is a data URI and the PromptPay QR is inline SVG, so no network or file access is needed. `AndroidView` reloads when the HTML changes and destroys the WebView on release. Keep the white receipt background independent of the app's dark theme.
- The **HTML preview** `FilterChip` toggles between the HTML document and the existing plain-text Compose preview (which keeps its separate logo and `QrCode`). Persist the boolean choice in the `powerpos` SharedPreferences key `receipt_preview_html`, default `true`. This changes no database schema. The paper/preview controls use `FlowRow` so the chip stays visible on narrow portrait screens instead of scrolling off-screen.
- In HTML mode the preview fills the remaining dialog height and scrolls inside the WebView; the **Share**, **Copy text**, **Email PDF** and **Print / PDF** actions stay outside that scroll area. In plain-text mode the existing text preview scrolls in its own column with the shop logo and QR. Do not put a WebView inside a vertically scrolling Compose column.
- Tests: `ReceiptHtmlTest` already covers the document; `AppStringsTest` covers the Thai `HTML preview` label. The WebView preview itself needs device verification. Device passes must open a saved receipt on each designated device and confirm the HTML preview is shown by default with the logo/header, scroll it to the footer, switch Paper between 80 mm and A4, toggle to the plain-text preview and back, and confirm the choice survives closing/reopening a receipt. Check the PromptPay QR in HTML mode with temporary fields and clear them afterwards; check the Thai `ตัวอย่าง HTML` label and restore English. Remove temporary Mi helper files and reset the battery afterwards.
