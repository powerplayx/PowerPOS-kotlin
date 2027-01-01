# PowerPOS mobile — Kotlin rewrite

A native Android, offline-first point-of-sale app rewritten in **Kotlin + Jetpack Compose**, with product **add-on items** modelled on [PowerPOS-online](../PowerPOS-online)'s product-options feature.

This is the working Kotlin replacement for [PowerPOS-mobile](https://github.com/powerplayx/PowerPOS-mobile). The original Java app and its data are left untouched on the Honor X7 test device; this app installs beside it as `com.powerpos.mobile.kotlin`.

**Version:** 2.21.0 (versionCode 22100)<br>
**APK:** [PowerPOS-kotlin-2.21.0-debug.apk](dist/PowerPOS-kotlin-2.21.0-debug.apk)<br>
**SHA-256:** `6FE8EAE96471D144F7EDB962DB071C111E79EA7E878373D4ED9FAF187F9A4B47`

**GitHub release:** [PowerPOS Kotlin 2.21.0](https://github.com/powerplayx/PowerPOS-kotlin/releases/tag/v2.21.0)

**License:** [PolyForm Noncommercial 1.0.0](LICENSE) — free for personal and other noncommercial use; commercial use requires a separate license.

The APK is built and signed with the local debug key. Replace it with a private release keystore before store distribution. The in-app updater only installs APKs signed with the same key and carrying a higher versionCode.

## Screenshots

Captured on the **Honor X7** (Honor Pad X7, model `JMS-L09`, Android 15), one of the three designated test devices, except the product scanner, kitchen order and PromptPay receipt-preview screenshots, which were captured on the **Xiaomi Pad 5** (`mi5tablet`, model `21051182G`, Android 13). The brochure page spread is rendered from the A4 PDF exported on the Honor X7. The third device is the **Xiaomi Mi 10T Pro** (`mi10tpro`, model `M2007J3SG`, Android 12); see [AGENTS.md](AGENTS.md) for the testing rules.

| Register and fixed cart | Add-on chooser | Receipt with add-ons |
|---|---|---|
| ![Register with product grid and current order](docs/screenshots/register.png) | ![Add-on chooser for Pad Thai](docs/screenshots/add-ons.png) | ![Receipt preview with the demo shop logo and selected add-ons](docs/screenshots/receipt.png) |

| Product and add-on editor | Checkout | Held bills |
|---|---|---|
| ![Add-on rows in the product editor](docs/screenshots/product-add-ons.png) | ![Take payment sheet](docs/screenshots/checkout.png) | ![Pending bill with add-on snapshot](docs/screenshots/pending.png) |

| Updates settings |
|---|
| ![Shop settings Updates card showing the installed version and latest check](docs/screenshots/updates.png) |

| Product scanner (Xiaomi Pad 5) |
|---|
| ![Camera scanner showing the scan frame, flashlight control and manual-entry button over a product barcode](docs/screenshots/scanner.jpg) |

| Categories and cascade deletion (Honor X7) |
|---|
| ![Category deletion confirmation explaining that the category's products and stored photos will be permanently deleted](docs/screenshots/categories.png) |

| Price tiers in the product editor (Honor X7) |
|---|
| ![Product editor showing the Walk-in, Member and VIP price fields](docs/screenshots/price-tiers.png) |

| Kitchen printer settings (Honor X7) | Send to kitchen (Xiaomi Pad 5) |
|---|---|
| ![Shop settings Kitchen printer card with enable switch, printer host, port, Thai code page and label](docs/screenshots/kitchen-printer.png) | ![Current order with quantity 2 Pad Thai and Extra peanuts, Send to kitchen button and Kitchen ticket sent message](docs/screenshots/kitchen-order.png) |

| PromptPay QR in the receipt preview (Xiaomi Pad 5) | HTML5 receipt in Android's print dialog (Honor X7) |
|---|---|
| ![Receipt preview with the shop logo, totals, PromptPay QR code and account name](docs/screenshots/receipt-qr.png) | ![Android print preview of the HTML5 receipt with shop logo and PromptPay QR on one 80 mm page](docs/screenshots/receipt-print.png) |

| Image backup settings (Honor X7) |
|---|
| ![Shop settings IMAGE BACKUP card showing Download/PowerPOS with a category folder per product photo, shop logo and settings at the root, and the Back up images now button](docs/screenshots/image-backup.png) |

| Email receipt recipients (Honor X7) |
|---|
| ![Email receipt dialog prefilled with powerplayx@gmail.com and powerplayx@outlook.com, PDF hint and Create PDF button](docs/screenshots/email-receipt.png) |

| HTML receipt (Honor X7) |
|---|
| ![Receipt dialog showing the HTML5 receipt with the shop logo, Share, Copy receipt, Email PDF and Print / PDF actions](docs/screenshots/html-receipt.png) |

| Export brochure (Honor X7) | Brochure cover and product pages (A4 PDF exported on Honor X7) |
|---|---|
| ![Products header with the Export brochure button next to Import folder, Categories and New product](docs/screenshots/brochure-export.png) | ![A4 brochure cover and a category-grouped product page with photos, Walk-in, Member and VIP prices](docs/screenshots/brochure.png) |

| Brochure cover with self-order QR (Honor X7) |
|---|
| ![A4 brochure cover with a sample self-order URL configured, showing the SELF-ORDER Scan to order QR panel above the category index](docs/screenshots/brochure-self-order-qr.png) |

| HTML report with calendar dates (Honor X7) | Calendar date picker (Honor X7) |
|---|---|
| ![Reports screen with calendar-picked From date and To date buttons and a category ring chart](docs/screenshots/reports.png) | ![Compact month calendar dialog selecting the From date, with year and month navigation buttons and Done and Cancel actions](docs/screenshots/reports-calendar.png) |

## Demo accounts

| Username | Password | Role |
|---|---|---|
| `admin` | `admin123` | Administrator |
| `manager` | `manager123` | Manager |
| `cashier` | `cashier123` | Cashier |

The first launch creates the local SQLite database, the 27-product demo menu with photos, and 16 demo add-ons across eight products. The shop works offline; network access is used for GitHub release checks and update downloads, and for the optional kitchen printer TCP connection.

## What it does

- **Sign in and roles** — PBKDF2-style stretched SHA-256 password hashes in the same `pbkdf2$iterations$salt$hash` format as the Java app. Administrators run the shop; Managers can edit products, add-ons and categories and apply discounts; Cashiers get the register, held bills, sales, reports and a read-only catalogue. Shop settings are Administrator-only in this build.
- **Responsive layouts** — on short landscape screens such as the Honor X7 (533 dp tall) the register uses the full-width grid plus a bottom cart bar and scrollable cart sheet; the fixed side cart is used only when both width and height have room. Login switches to a side-by-side brand/card layout, and dialogs reserve room for the system navigation bar so action buttons stay visible.
- **English / Thai interface** — switch instantly with the **TH / EN** control in the top bar, the language pill on the sign-in card, or **Shop settings → LANGUAGE**. Buttons, labels, dialogs, counts and snackbar messages switch without restarting the app, and the preference is stored on the device. Product, category and shop text stays as entered, and the HTML receipt body remains in English.
- **Register** — responsive product grid with photos, category chips, search, camera barcode/QR scanning, manual barcode lookup, stock badges and a clear add-on count on every applicable product.
- **Barcode and QR scanner** — The register's scan button opens a full-screen back-camera scanner and adds the matching active product, or opens its add-ons. The product editor has the same scan button inside its Barcode field. Decoding is local (CameraX frames and ZXing; no Play Services or network) for QR, Data Matrix, Code 128/39/93, Codabar, EAN-13/8, UPC-A/E and ITF. Scanned text is trimmed and matched case-insensitively against product barcodes; QR payloads are treated as product-code text. A result with no product returns to the register with the code in a message. A flashlight control appears when the camera has one, and **Enter code manually** stays available when camera permission is denied or the camera cannot start.
- **Add-ons** — products with options open a “Choose add-ons” sheet. Tick any combination; the unit price updates immediately. Options stack on the selected **Walk-in**, **Member** or **VIP** price. Free options show as “Free”.
- **Cart** — add-ons appear under each line with their extra price. A product with a different add-on combination is a separate line; re-adding the same combination increases that line. Tap **Add-ons** on a line to edit it, or tap the quantity to type an exact amount.
- **Kitchen printer** — Administrators can enable a network kitchen printer in **Shop settings** with one or more IP addresses or hostnames, a TCP port (default 9100), a ticket label and a Thai code page (default 20). The open order shows **Send to kitchen**, which sends the current items, add-ons, units and order note as a **text-only ESC/POS** ticket over raw TCP. Printing does not complete the sale, change stock or clear the cart, and multiple hosts receive separate copies. A dropped first connection is retried once before any bytes are written. No logo, prices or raster images are sent to the kitchen printer.
- **Pricing** — subtotal, manager discount, service charge, VAT at every stage, **Walk-in**, **Member** and **VIP** price tiers, and cash received/change. **Member** and **VIP** fall back to **Walk-in** when set to 0. Discounts are calculated before service charge and VAT. The numeric tier values and database columns stay unchanged; only the labels were renamed.
- **Hold and resume** — hold a bill with a short note. Add-on snapshots are stored in the held bill. Resuming validates every product and selected add-on and restores the live add-on price.
- **Checkout** — cash, card, QR / PromptPay, bank transfer and other. PromptPay QR payloads are generated locally (EMVCo TLV + CRC-16) with ZXing; no Play Services or network is used. The repository validates products, option ids, stock and prices again before writing the sale.
- **Stock** — checkout decrements stock, records a stock movement and keeps stock aggregation correct when the same product appears on several add-on variants in one sale.
- **Receipts** — 80 mm thermal and A4 paper choices, HTML preview, rich HTML copy, HTML share, Android print / PDF and **Email PDF**. The receipt is a single self-contained HTML5 document (structured HTML and print CSS rendered off-screen by a WebView into Android's print framework); the preview, copy, share and printout all use that same HTML. Receipts include the selected add-on names and prices. The paper choice is remembered. When a shop logo is set, the preview, HTML share, rich copy, printed receipt and emailed PDF show it. When a PromptPay ID is set, the preview, HTML share, rich copy, printout and emailed PDF also include an offline-generated **PromptPay payment QR** for the sale total. Automatic end-of-print cutting is handled by the RawBT printer profile; see [Receipt printing and auto-cut](#receipt-printing-and-auto-cut).
- **Email receipt PDF** — **Email PDF** in the receipt dialog renders the receipt as a real PDF in the selected 80 mm or A4 layout (shop logo, header, items, add-ons, totals, PromptPay QR, note and footer), then opens the device's default email app with the recipients, subject, body and PDF attached. The To field starts prefilled with `powerplayx@gmail.com; powerplayx@outlook.com`; both remain editable and more recipients can be added separated by `;` or `,`. Addresses are trimmed, de-duplicated case-insensitively and validated before a PDF is created. The email app sends the message — PowerPOS stores no recipients or SMTP credentials and makes no email network request; the sender is the account configured in that app. If no default `mailto:` email app exists, Android's share sheet is used.
- **HTML receipt** — the receipt dialog always shows the self-contained HTML5 receipt used for printing (shop logo, header, items, add-ons, totals, PromptPay QR, note and footer) in a locked-down WebView with JavaScript, storage and network loading disabled. Switching **Paper** redraws it in 80 mm or A4. **Share** attaches a working `PowerPOS-<receipt-no>.html` file, **Copy receipt** puts the rich HTML receipt on the clipboard, and **Print / PDF** sends the same HTML to Android's print framework. The old plain-text receipt and preview toggle have been removed; the legacy `receipt_preview_html` preference is ignored. **Email PDF** still creates its PDF with the native renderer.
- **Shop logo** — Administrators can upload a wide rectangular PNG or JPG (up to 12 MB) in **Shop settings** and remove it later. Images are validated, capped at 1200 px per side and stored as app-private PNGs. The logo appears on the sign-in screen, in the navigation drawer, in the receipt preview and in the printed receipt. The demo shop ships with a wide **PowerPOS Demo Shop** banner; the seed runs once per shop, so removing it stays removed. A shared-storage copy is kept at `Download/PowerPOS/shoplogo.png`.
- **Image backup folder** — every product photo and the shop logo are mirrored to shared storage **Download/PowerPOS** so the folder can be zipped as a backup. Product photos are saved inside a folder for their current category (`Download/PowerPOS/<Category>/`) using the same import-style name as folder import — `barcode_description_qty_unit_price1_price2_price3.jpg` — built from the product's current barcode, description, stock quantity, unit and three prices. Category names are made filesystem-safe (path separators and control characters replaced, hidden/trailing dots removed, whitespace collapsed); blank or missing categories use `Uncategorised`, and `shoplogo.png` and `shopsetting.json` stay at the backup root. Photos are stored as real JPEG files (non-JPEG working photos are converted), and the name changes whenever the product details, prices, stock or a sale change that data; a category rename or product reassignment moves the photo and removes the old copy. Products with no importable barcode use a stable `AUTO-<product id>` code; underscores and filename-unsafe characters in text become spaces, units stay in the optional fourth field, and names are capped at 220 UTF-8 bytes so MediaStore and ZIP tools keep them exact. Startup, **Shop settings → IMAGE BACKUP → Back up images now**, product saves/imports, stock changes, checkout, category saves/renames and product/category deletion reconcile the folder; obsolete image copies, including pre-2.19.0 flat root copies, are removed, and empty category folders are pruned best-effort. Working images stay in private app storage. Android 10 and newer write through MediaStore without broad storage permission; Android 9 and older request storage access once.
- **Shop settings backup** — `Download/PowerPOS/shopsetting.json` is pretty-printed UTF-8 JSON with `schema_version` 1. It holds the current shop code, name, address, phone and email; receipt header/footer and currency symbol; allow-negative-stock and separate-order flags; VAT and service-charge percentages; daily bill quota; PromptPay ID and account name; the optional `self_order_url`; a `logo_file` reference (`shoplogo.png` or empty); and a `kitchen_printer` object with `enabled`, `hosts` array, `port`, `label` and `code_page`. It is rewritten whenever **Shop settings** are saved and during startup/manual backup. The file is a backup snapshot — restoring settings from it is not implemented yet — and contains no product/stock rows, app preferences or passwords/SMTP credentials.
- **Sales** — today’s revenue, bill count and average bill, recent receipts with an **Add-ons** marker, receipt reopen, and CSV export.
- **Reports** — a self-contained HTML report with calendar-picked **From date** and **To date** buttons (`YYYY-MM-DD`) plus **Today**, **Last 7 days** and **This month** shortcuts. Tapping either date opens a compact month calendar with previous/next month and year controls, a highlighted selection, and Cancel/Done actions; **Show report** reloads the report. Invalid or reversed date ranges are rejected inline before querying. The report shows summary cards, a **Favorite categories ring chart** of the top categories by quantity sold (five named slices plus Other), a **Favorite items bar chart** of the top ten products by quantity sold, takings breakdown, sales by day, payment mix and low stock. All charts use local sales data for the inclusive date range and require no network or chart library. The report document uses English labels like the HTML receipt; the date controls, calendar labels and shortcuts follow the app's English/Thai interface.
- **Products and add-ons** — search, create and edit products, prices, stock, category, photo picker, camera barcode capture, and an add-on row editor with up to 20 options per product.
- **Product brochure** — **Export brochure** on the Products screen builds the active catalogue as an A4 portrait PDF. A branded cover shows the shop logo, name, address, contact details and category index with page numbers. When a valid **Self-order URL** is configured in **Shop settings**, the cover also includes a scannable **SELF-ORDER — Scan to order** QR panel that opens that link; leave the URL blank to omit the panel. The following pages group two-column product cards by category, with a photo or initial fallback, product name, unit and **Walk-in** price. **Member** and **VIP** prices appear when configured. Categories follow their configured order and products keep catalogue order; uncategorised products are collected last. The file is written locally and handed to Android's share sheet as `PowerPOS-Product-Menu.pdf` for printing, saving or sending. No storage permission or network request is used by the app, and exporting never changes products, stock or sales.
- **Import from folder** — Administrators and Managers choose a folder with Android’s folder picker. Each immediate subfolder becomes or maps to a category, and its JPGs are parsed from `barcode_description_qty_[unit_]price1_price2_price3.jpg`. A missing barcode gets a stable `CNN-AUTO-…` barcode, and extra underscores before the three prices are repaired into the unit, matching PowerPOS-online. Review per-folder counts and filename issues, choose destination categories, optionally update stock for existing products, then see a created / updated / issue report. Photos are copied into app-private storage; root-level images and folders without JPGs are ignored.
- **Categories** — add or rename categories, choose a tab colour, or delete them. Deleting a category permanently removes every product assigned to it (active or inactive), the products' add-ons and their stored photos. Sale receipts, reports, held-bill records and stock movement history are kept. A photo still shared with another product is kept.
- **Pending bills** — inspect the note, item lines and selected add-ons; resume or delete a held bill.
- **GitHub auto-update** — checks the latest published GitHub Release at launch (this can be switched off under Shop settings → UPDATES) and on demand with **Check now**. It shows the newer version and release notes, downloads the release APK over HTTPS with progress, validates that it belongs to this app and has a newer versionCode, then opens Android’s package installer. Android requires the user to confirm the update and allow “Install unknown apps” for PowerPOS; updates are not silent.
- **Shop settings** — shop identity and logo, receipt header/footer, currency, VAT, service charge, daily quota, negative-stock permission, PromptPay details, the optional self-order brochure QR link, kitchen printer connection and label, image backup folder, dark theme.
- **Offline storage** — SQLite database in app-private storage; product photos copied into `filesDir/products/` and mirrored to per-category folders under `Download/PowerPOS` for zip backup, with shop settings mirrored to `Download/PowerPOS/shopsetting.json`. Network permission is used by the updater and by the optional kitchen printer TCP connection. PromptPay QR generation, the brochure self-order QR, receipt rendering, emailed PDF generation and the product-menu brochure remain local; the email app performs delivery, the chosen share target handles a shared brochure, the phone browser opens a scanned self-order link, and the kitchen printer is contacted directly over TCP.

## Receipt printing and auto-cut

PowerPOS sends the HTML5 customer receipt to Android's print framework, which produces a PDF for RawBT. RawBT's Xprinter 80 mm print service converts that PDF to ESC/POS raster data and emits the cut at the end of the job; PowerPOS does not send ESC/POS bytes for a customer receipt. The separate kitchen-printer path does send text-only ESC/POS directly over TCP; see [Kitchen printing](#kitchen-printing-text-only-escpos-over-tcp).

With RawBT 7.1.2 and the Xprinter 80 mm profile:

1. RawBT → **Settings** → **Xprinter 80mm** → **MORE SETTINGS** (the ESC general profile): set **Paper cut** to **`fullCut1 - GS;V;0`**. Keep **Count of lines scrolling** at **2** for a two-line feed before the cut, or choose the feed the receipt needs.
2. RawBT → **Settings** → **Document template**: keep **Paper cut** ticked. This adds the feed and cut at the end of the job.
3. RawBT → **Settings** → **Advanced settings**: leave **Cut paper between pages → when printing pdf or print job** unticked. If it is ticked together with the template cut, RawBT emits both a per-page cut and an end-of-job cut, so a one-page receipt is cut twice.
4. In PowerPOS open the receipt, choose **Print / PDF**, select **Xprinter 80mm**, and print.

These are device-local RawBT settings, not PowerPOS preferences. Reapply them after reinstalling RawBT or recreating the printer profile.

## Kitchen printing (text-only ESC/POS over TCP)

Administrators configure **KITCHEN PRINTER** in **Shop settings**. The card has an enable switch, one or more printer IP addresses or hostnames separated by commas or semicolons, a raw TCP port (default `9100`), a ticket label (default `Kitchen`) and a Thai code page (default `20`). Empty host entries are ignored and repeated hosts are kept, so entering the same printer twice prints two copies. **Test print** uses the fields currently on screen without saving them; it prints a small ticket that includes Thai test text. **Send to kitchen** appears in the open order when kitchen printing is enabled, and the result is shown inline under the button—the cart stays open and its items are not changed.

The kitchen ticket is generated locally and written directly to each host's TCP port. It contains the ticket label, shop name, a `K-YYMMDD-HHMMSS` reference, time, the active order/table note, and each item's quantity, description, add-ons and unit. It does not include prices, totals, logos or images. The payload uses ESC/POS text commands only: printer initialize, character-code selection, bold and double-size header, line feed, five-line feed and a partial cut. Text is encoded as TIS-620; English and Thai therefore work on one ticket. Code page `20` is Thai character code 42 on most 80 mm printers—if Thai characters print incorrectly, set the code page from the printer manual (some models use 20–26 or 96). There is no raster (`GS v 0`), bit-image or logo command in the kitchen payload.

Sending the ticket does not complete a sale, change stock, write a sale record or alter the cart. If a connection attempt fails, PowerPOS retries the connect once after 600 ms **before any bytes are written**; a connection that was established and then fails while writing is not retried, so a delivered ticket is not duplicated. Unreachable hosts are named in the inline result, and any hosts that succeeded still print. The printer must be powered on and reachable from the Android device over the configured TCP port.

## GitHub releases and in-app updates

The updater reads `https://api.github.com/repos/powerplayx/PowerPOS-kotlin/releases/latest` and compares the release tag (for example `v2.3.0`) with the installed `versionName` numerically. A release must satisfy these conditions to be offered and installed:

1. It is the latest published, non-draft, non-prerelease GitHub Release.
2. Its tag is newer than the installed versionName, using numeric components (`v2.3.0` becomes `2.3.0`).
3. Its assets include an APK, preferably named `PowerPOS-*.apk`.
4. That APK has this app's package name (`com.powerpos.mobile.kotlin`) and a strictly higher versionCode than the installed build.
5. Android accepts it as an in-place update: the signing certificate must match the installed app.

The APK is downloaded to the app cache (`cacheDir/updates`) through the app's FileProvider and handed to the system package installer. The app checks download size, package name and versionCode before showing the installer; it does not silently install or bypass Android’s confirmation. The **Updates** card in Shop settings shows the installed version, the automatic-check switch, a manual **Check now** button, and a link to reopen a dismissed update. Download progress is shown in the update dialog, and install permission is requested through Android’s “Install unknown apps” screen when needed.

For maintainers: bump `versionName`/`versionCode` in `app/build.gradle.kts`, build the APK, create a GitHub Release tagged `vX.Y.Z`, and attach the APK that is signed with the same key as earlier releases. Changing the signing key breaks in-place update installation; users must reinstall manually once after a key change.

## Add-on items, matching PowerPOS-online

The add-on behaviour follows PowerPOS-online’s `app/options.php`, `api/checkout.php` and `api/pending-bills.php`. See [Add-on design](docs/ADDONS.md) for schema and code paths.

| PowerPOS-online rule | Kotlin implementation |
|---|---|
| Options belong to a product and have name, price and sort order | `product_options` table + `ProductOption` |
| Up to 20 options per product | `CartEngine.MAX_OPTIONS_PER_PRODUCT`; enforced in the editor, `OptionRules.normalize` and `saveProductOptions` |
| Option names are required, unique per product (case-insensitive), max 80 characters | `OptionRules.normalize`; the editor and repository surface the message |
| Extra price is non-negative and rounded to 2 decimals | `OptionRules.normalize`, `Money.round2` |
| Selected prices are added together and then to the product’s tier price | `CartLine.unitPrice(tier)` = `round2(product.priceForTier(tier) + sum(option.price))` |
| Any number of options can be selected | Checkbox add-on sheet |
| Same product + same option ids merge; different combinations are separate order lines | `CartEngine.add`, key `productId:optionIds` with ids deduplicated and sorted |
| Chosen options are snapshotted on held bills and sale lines | `pending_bills.items_json[].options`, `sale_items.options_json`; `JSONArray` objects `{id,name,price}` |
| Removed options are deactivated, not deleted | `applyOptions` sets `active=0`; `getAllOptions` can still see them |
| Held bill resume rejects a removed product or add-on | `PosRepository.resumePending` verifies against active products/options and leaves the bill untouched on failure |
| Checkout re-reads live option names/prices and rejects removed ids | `PosRepository.checkout` → `currentSelection` |
| Receipts and reports show add-on labels | `OptionSnapshot.label`, `ReceiptHtml`, `getReport(...).itemsWithAddOns` |

Seeded examples: **Thai Iced Tea** (Extra shot +฿15, Oat milk +฿20, Less sweet free), **Pad Thai** (Extra peanuts +฿10, Extra shrimp +฿40, No egg free), **Green Curry** (Extra spicy free, Add rice +฿15), **Thai Basil Chicken** (Fried egg +฿15, Extra spicy free), **Fresh Lime Soda**, **Pineapple Fried Rice**, **Grilled Pork Neck** and **Mango Cheesecake**.

## Project layout

```text
app/src/main/java/com/powerpos/mobile/
  MainActivity.kt                 Compose entry activity
  BarcodeScannerActivity.kt       Full-window camera scanner; returns a code or manual-entry result
  PowerPosApp.kt                  Application, repository owner, last-crash file
  data/PosRepository.kt           SQLite schema v7, seed, demo logo, auth, products,
                                  options, holds, resume, checkout, reports with
                                  category/favorite aggregates, CSV
  data/ShopLogo.kt               Logo storage, validation, normalization and receipt data URIs
  data/ImageBackup.kt            Category-folder JPEG mirror, relative-path stores, manifest and sync manager
  data/ShopSettingsBackup.kt     Pretty shopsetting.json snapshot of current shop settings
  data/FolderTreeReader.kt        Storage Access Framework folder-tree reader
  domain/
    Models.kt                     Product, ProductOption, OptionSnapshot, CartLine, ...
    Money.kt                      Rounding, formatting, order totals
    CartEngine.kt                 Combination keys, merging, option rules
    BarcodeDecoder.kt             Local ZXing decoder for camera luminance frames
    Brochure.kt                   Active-catalogue grouping and section order for the product menu
    ProductCode.kt                Stored barcode rule and case-insensitive product lookup
    ImageParser.kt                PHP/Java-compatible photo filename parser
    ProductBackupName.kt          Current product info to import-style backup filename
    BackupFolderName.kt           Current category name to safe shared-backup folder name
    FolderImport.kt               Folder filename repair, scan, report models
    PromptPay.kt                  EMVCo PromptPay payload and CRC-16
    QrSvg.kt                      Inline SVG QR code for the HTML5 receipt
    SelfOrderLink.kt              Customer self-order link validation and brochure QR content
    KitchenTicket.kt              Text-only ESC/POS kitchen ticket builder and wrapping
    KitchenPrinter.kt             Raw TCP sender, host parsing and one connect retry
    Receipt.kt                    Receipt paper choices
    ReceiptHtml.kt                HTML5 receipt document, PromptPay QR, print CSS and HTML share filename
    ReportDates.kt                Report date validation and calendar grid helpers
    ReportHtml.kt                 Self-contained HTML report, ring and bar charts
    EmailRecipients.kt            ;/, recipient-field parsing, de-duplication and validation
    ReceiptEmail.kt               Email subject, body and PDF attachment filename
  ui/PosViewModel.kt              StateFlow app state, coroutine repository calls
  ui/AppRoot.kt                   Navigation drawer, top bar, snackbars, crash notice
  ui/components/                  Add-on sheet, cart (Send to kitchen), checkout,
                                  receipt dialog with HTML preview, HTML5 receipt printer, dialogs
  ui/components/ReceiptPdfWriter.kt  Native PdfDocument renderer for emailed receipts
  ui/components/BrochurePdfWriter.kt  Native A4 cover with optional self-order QR and product-card renderer
  ui/components/ReceiptHtmlPreview.kt  Locked-down WebView HTML receipt preview
  ui/components/ReportHtmlPreview.kt   Locked-down WebView HTML report preview
  ui/screens/                     Login, Register, BarcodeScanner, Pending, Products,
                                  ProductEditor, CategoryManager, FolderImport, Sales,
                                  Reports, Settings
  ui/i18n/AppLanguage.kt           Persisted EN/TH language and AppStrings
  ui/i18n/LocalizedText.kt         Compose Text wrapper that applies translations
  ui/i18n/ThaiTranslations.kt      Thai dictionary and dynamic-message rules
  ui/theme/Theme.kt               Light/dark Material 3 theme and Sarabun typography
  update/UpdateManager.kt         GitHub release check, version compare, APK download/verification
  ui/components/UpdateDialog.kt   Update prompt, progress and installer handoff
app/src/main/res/xml/update_paths.xml   FileProvider cache paths for the update APK, receipt PDFs and brochures
app/src/main/assets/              Seed archive, Sarabun fonts and the wide demo shop logo
app/src/test/java/...             145 JUnit/Robolectric tests
docs/ADDONS.md                    Add-on design notes
docs/screenshots/                 Captured tablet screenshots
dist/PowerPOS-kotlin-2.21.0-debug.apk
```

The main source set is 60 Kotlin files (~16,900 lines) with no Java source files. Its WebView uses are the off-screen renderer for the HTML5 receipt printout and the locked-down in-app HTML receipt and report previews; the app UI is Compose, and emailed receipts and product-menu brochures are drawn natively with Android's `PdfDocument`.

## Build

Requirements: JDK 17, Android SDK Platform 35 with build-tools, Gradle 8.11.1 (the wrapper is included).

```powershell
$env:JAVA_HOME = 'C:\Path\To\jdk17'
./gradlew.bat testDebugUnitTest assembleDebug
```

On this workstation the toolchain lives under `C:\Works\_toolchains` and the offline Gradle cache under `C:\Works\_toolchains\gradle-home`; the same build can be run with:

```powershell
$env:JAVA_HOME = 'C:\Works\_toolchains\jdk17'
$env:GRADLE_USER_HOME = 'C:\Works\_toolchains\gradle-home'
& 'C:\Works\_toolchains\gradle\bin\gradle.bat' --offline :app:testDebugUnitTest :app:assembleDebug
```

`local.properties` points at the local SDK and is excluded by `.gitignore`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Tests

Designated test devices are the **Honor X7**, the **Xiaomi Mi 10T Pro** (`mi10tpro`), and the **Xiaomi Pad 5** (`mi5tablet`), as recorded in [AGENTS.md](AGENTS.md). The device passes recorded below cover all three designated devices.

`testDebugUnitTest` runs 145 tests:

- `AddOnDomainTest` — option selection keys, deduplication, tier pricing, same/different combination merging, option editing and quantity merge, removed-option rejection, validation limits, tax/discount ordering.
- `FolderImportTest` — PowerPOS-online-compatible filename parsing, stable auto barcodes, extra-underscore unit repair, invalid filenames, immediate-subfolder grouping and scan counts.
- `BarcodeDecoderTest` — QR, Data Matrix, Code 128/39/93, EAN-13/8, UPC-A/E and ITF decoding, including quarter-turned camera frames.
- `ProductCodeTest` — stored barcode validity, trimmed case-insensitive lookup and message summarization.
- `PriceTierTest` — numeric tier values map to the Walk-in, Member and VIP labels, and unknown tiers fall back to Walk-in.
- `KitchenTicketTest` — text-only ESC/POS payload, Thai TIS-620 text, item/option/unit layout, column wrapping that keeps Thai combining marks attached, partial cut, configurable code page and no raster/image commands.
- `KitchenPrinterTest` — comma/semicolon host parsing with duplicate preservation, invalid host rejection, exact raw TCP payload delivery, refused-connection reporting and the single pre-write connect retry.
- `QrSvgTest` — self-contained SVG output, ZXing decoding of the generated matrix, including the PromptPay payload generated for a sale amount and a self-order URL with its query token.
- `SelfOrderLinkTest` — blank/default handling, full `http`/`https` links including LAN IPs and query tokens, trimming, scheme/host/user-info/whitespace rejection, the 512-character limit, loopback rejection, and QR-content omission for invalid values.
- `KitchenPrinterRepositoryTest` — real SQLite/Robolectric kitchen-printer defaults, persistence and normalization, plus invalid host, port, code page and label rejection.
- `ProductBackupNameTest` — exact `barcode_description_qty_unit_price1_price2_price3.jpg` output from current product data, empty-unit and fractional values, filename-character sanitization, stable `AUTO-<id>` barcodes, and long Thai names capped for import/filesystem limits and re-parsed with `ImageParser`.
- `BackupFolderNameTest` — readable category names including Thai, underscores and ampersands, filesystem/control-character sanitization, whitespace collapse, hidden/trailing-dot trimming, `Uncategorised` fallback, and protection of the reserved root `shoplogo.png` / `shopsetting.json` names.
- `BrochureTest` — active-product grouping by category sort order and product order, empty categories skipped, inactive products excluded, uncategorised products last and merged into an existing Uncategorised section, and empty/inactive catalogues producing no sections.
- `ImageBackupTest` — shared-storage reconciliation into category folders with import-style names, separate same-named files in different categories, category moves, JPEG MIME/bytes, `shopsetting.json` application/json writing at the root, manifest-based skipping across reopen, changed-source replacement, old-name, legacy flat-root and stale nested-image removal, logo refresh/delete, preserved non-image files, and unavailable-storage behavior.
- `ImageBackupRepositoryTest` — real SQLite/Robolectric backup paths for the seeded menu and logo, category-folder sync and stale-mirror cleanup, product description/price/stock/checkout renames, folder-import names, category rename and product reassignment folder moves, PNG-to-JPEG backup conversion, logo upload/removal, startup/settings-save `shopsetting.json` creation and logo-file reference, and product/category-cascade cleanup.
- `ShopSettingsBackupTest` — pretty `shopsetting.json` schema/version, every shop setting field including escaped Thai text, self-order URL, kitchen-printer hosts array/port/label/code page, logo-file presence/absence, and exclusion of internal image paths.
- `SelfOrderLinkRepositoryTest` — real SQLite/Robolectric persistence of the trimmed self-order URL, reopening, clearing back to blank, and rejection of invalid or loopback links without changing the saved shop.
- `CategoryRepositoryTest` — real SQLite/Robolectric category add/edit/delete, removal of active and inactive products, add-ons and app-private photos, retention of a shared photo, and preservation of sale history after its product is deleted.
- `UtilitiesTest` — money rounding/formatting, photo filename parser, PromptPay CRC/payload, roles.
- `ReceiptHtmlTest` — HTML5 document structure, 80 mm/A4 classes, optional shop-logo embedding, PromptPay QR presence/omission and account-name escaping, receipt and add-on data, tier labels, escaping (including `<script>` and newlines), optional rows omitted, and sanitized `.html` attachment filenames.
- `ReportDatesTest` — strict `YYYY-MM-DD` parsing, inclusive valid ranges, leap day, malformed and impossible dates, reversed date order rejection, calendar parts/ISO round trips, Monday-first weekday offsets, month lengths, year-crossing month navigation, and local today resolution.
- `ReportHtmlTest` — self-contained HTML output without scripts or external links, summary cards, top-five-plus-Other category ring, favorite item bars and fallback data, escaping of shop/category/product text, and empty-range messages without invalid numeric output.
- `EmailRecipientsTest` — comma/semicolon/newline-separated recipients, trimming, case-insensitive de-duplication, invalid-address reporting and common malformed or overlong addresses.
- `ReceiptEmailTest` — email subject and body text, attachment filename sanitization and fallback names, and the two default receipt recipients parsing cleanly.
- `RepositoryIntegrationTest` — real SQLite via Robolectric: demo seed and login, one-time demo logo seeding, logo upload/normalization/replacement/removal, logo path scoping, add-on snapshots through hold/resume, deactivation of removed options, stale-option checkout rejection, live price refresh, stock aggregation, sale snapshots, receipts, reports including category and favorite-item aggregates, CSV, product/option CRUD and category reassignment.
- `FolderImportRepositoryTest` — real SQLite and app-private photos via Robolectric: new and mapped categories, product creation, barcode/description matching, filename and image validation, update-stock on/off, stock movements, image replacement cleanup and negative-stock rules.
- `AppStringsTest` — English pass-through, Thai navigation/action labels including the shop-logo, scanner, price-tier, kitchen-printer, image-backup, email-receipt, HTML-receipt, report-date, calendar-navigation, self-order URL and rich-copy labels, dynamic counts, kitchen-print messages with host names, image-backup and email-receipt messages including invalid-address errors, self-order URL validation messages, category-deletion warnings, unchanged user-entered names, preserved surrounding whitespace, and language-key fallback.
- `UpdateManagerTest` — release version comparison, APK asset selection, release parsing, malformed/insecure payload rejection and download-size formatting.

The 2.1.0 in-app update path was exercised on the **Honor X7** (Honor Pad X7, `JMS-L09`, Android 15) from an installed 2.0.99 build: automatic discovery of the GitHub release, update dialog, HTTPS download, package/version verification, the Android “Install unknown apps” permission screen, return to the app, package-installer confirmation, and a successful in-place upgrade to 2.1.0 (versionCode 20100). The same Honor X7 pass covered its short landscape register, login, add-ons, cart, hold/resume, checkout, receipt, print preview, product editor, category manager, settings and drawer sign-out. No crashes were logged.

On 2027-01-01 the installed 2.1.0 build was exercised on all three designated devices. Each pass covered launch/login, product search, Pad Thai add-ons, cart/VAT, cash checkout, receipt, Android printing through RawBT to the Xprinter 80 mm printer, and the manual GitHub update check ("You're on the latest version (2.1.0)"). No app crashes were logged. The Honor X7 pass also re-checked hold/resume; hold/resume, the product editor and the category manager were not re-run on the other two devices in this pass.

On 2027-01-01 the 2.2.0 build was installed in place on all three designated devices without clearing app data, and its HTML5 receipt printout was exercised on each. On the Honor X7, Xiaomi Pad 5 and Xiaomi Mi 10T Pro a saved sale receipt was opened and **Print / PDF** was selected; Android's print dialog showed the rendered HTML5 receipt for Xprinter 80mm / 80mm Roll at page 1 of 1. The jobs reached RawBT's Xprinter 80mm print service without RawBT connection errors, and on the Mi 10T Pro the print spooler reported the job completed with progress 1.0. No app crashes were logged. The pass printed the 80 mm roll layout; A4 uses the same HTML5 document with its A4 CSS and was covered by unit tests. One earlier Honor X7 attempt hit a transient 5-second RawBT socket timeout to the printer; the retry succeeded.

On 2027-01-01 the 2.3.0 build was installed in place on all three designated devices without clearing app data, and the folder-import flow was exercised on each. Each device selected `PowerPOS-import-test` from Downloads in Android’s folder picker; the scan showed 2 category folders, 4 JPGs and 3 ready (one auto barcode and one repaired filename), with a root-level JPG and an empty folder ignored. Importing created 3 products and 2 new categories, reported 1 issue for `broken.jpg`, and the new Import Test Drinks and Import Test Snacks categories with their Iced Tea, Auto Tea and Mango products appeared in the catalogue. The three test products and two test categories were then removed through the app, returning the demo catalogue to 27 products. No app crashes were logged.

On 2027-01-01 the 2.4.1 build’s English/Thai interface was verified on all three designated devices. Each was updated in place without clearing app data and checked for the TH/EN top-bar control, the language pill on the sign-in card (side-by-side on the Honor X7 and stacked on the Mi 10T Pro), and the Shop settings language chips; the UI switched immediately and the choice survived a force-stop/restart. Thai was checked on the register, login, products, categories, product editor, folder-import dialog, add-ons sheet, cart, checkout, sales, reports and settings; the devices were then returned to English. No app crashes were logged. Product, category and shop text stays as entered, and the printed receipt body remains in English.

On the Xiaomi Mi 10T Pro the in-app updater found v2.4.1 and downloaded and verified the APK; after enabling “Install unknown apps” for PowerPOS (including MIUI’s security warning), the final build was installed in place with `adb install -r`. Shell input injection remained blocked, so the Mi UI was driven with an accessibility helper.

On 2027-01-01 RawBT 7.1.2's Xprinter 80 mm profile was configured on all three devices for automatic end-of-job cutting. On the Honor X7, RawBT's outbound bytes for a one-page PowerPOS receipt were captured to a temporary local endpoint: with the per-page setting off, the job ended with one two-line feed (`ESC d 1 LF`) and one full cut (`GS V 0`); with it on, the same profile sent two cut sequences. The temporary capture profile was removed. The real Xprinter profile then accepted receipt prints from the Honor X7, Xiaomi Pad 5 and Mi 10T Pro, and Android's print spooler recorded each final job as completed. An earlier Honor attempt and the first Mi attempt hit the printer's transient five-second connect timeout; both completed on retry. No PowerPOS build changed and no PowerPOS crashes were logged.

On 2027-01-01 the 2.5.0 build was installed in place on all three designated devices without clearing app data. On first launch the existing demo shops received the seeded wide `PowerPOS Demo Shop` banner. The logo was checked in the sign-in screen, navigation drawer, Shop settings and receipt preview on each device. A wide 1000×300 test PNG was uploaded through the system image picker, previewed, saved, and confirmed in SQLite and `filesDir/shop`; the previous logo file was replaced. The saved logo survived force-stop/restart. Removing the logo on the Honor X7 persisted across restart and was not re-seeded; the demo banner was then restored on all three devices through the same upload flow. Receipts printed with the logo stayed at one page and completed on the Xprinter after retrying the known first-connect timeout on the Honor X7 and Xiaomi Pad 5; the Mi 10T Pro completed on its first attempt. A Save-as-PDF export of the Honor X7 logo receipt produced a one-page PDF containing one 1200×360 image. No PowerPOS crashes were logged.

On 2027-01-01 the 2.6.0 build was installed in place on all three designated devices without clearing app data. The scanner's camera permission prompt, live preview and manual-entry fallback were checked on each. On the Honor X7, live camera scans decoded real labels (`07161278` and `3660005457956`) and returned to the register; the unknown-code message appeared, and manual entry added a temporary test item. The product editor's scan button opened the scanner and returned without changing an existing barcode when cancelled. On the Xiaomi Pad 5, the product editor captured live barcode `8857127442020` into the Barcode field and, after saving, a register scan of the same label added a temporary **Scanner Pad Water** item (฿45.00) to the cart; the flashlight control switched to its on state and manual entry opened. On the Xiaomi Mi 10T Pro, the accessibility-driven pass opened the scanner and granted camera permission; a large QR shown on the PC monitor in front of the camera added the existing **กล่องล้อเลื่อน 100 ลิตร เกรด A ใส ฝาชมพู** (`8859828700140`, ฿345.00) to the cart, and a Code 128 of the same code incremented that line to quantity 2 (฿690.00 subtotal). Manual fallback added the same product, and the flashlight control switched to its on state. The temporary test products were removed from the active catalogue and the carts were cleared. No PowerPOS crashes were logged.

On 2027-01-01 the 2.7.0 build was installed in place on all three designated devices without clearing app data. On each device a temporary **Seasonal** category was added, filled with a product photo, renamed to **Seasonal Sale**, and deleted through the Categories screen after the new destructive confirmation. On the Honor X7 and Xiaomi Pad 5 the product was imported from a one-image folder into the new category; on the Mi 10T Pro it was created in the product editor with a photo. On every device the active catalogue moved 503 → 504 → 503 products, categories 27 → 28 → 27, and stored product-image files 503 → 504 → 503. SQLite queries after deletion found no category row and no product row (active or inactive) for the fixture, and the photo file was absent. The confirmation stated that the product and stored photos would be permanently deleted while sales history is kept; sale-history retention, add-on cleanup and shared-photo protection are covered by `CategoryRepositoryTest`. The temporary fixture folder and photo were removed from the devices. No PowerPOS crashes were logged.

On 2027-01-01 the 2.8.0 build was installed in place on all three designated devices without clearing app data. On each device, the product editor showed the **Walk-in**, **Member** and **VIP** price fields and the fallback note, the product catalogue showed **Walk-in** prices, the register cart exposed **Walk-in / Member / VIP** tier chips, the drawer showed `Administrator · Walk-in`, and an existing sale receipt showed `Price:   Walk-in`. On the Honor X7 the Pad Thai add-on sheet read “…and to the Walk-in price.” and a temporary held bill for Table 4 showed the **Walk-in** pill in Pending bills before it was deleted. The temporary cart and held bill were removed; sales stayed at 3 (Honor X7), 2 (Xiaomi Pad 5) and 1 (Xiaomi Mi 10T Pro), with no held bills left. No PowerPOS crashes were logged.

On 2027-01-01 the 2.9.0 build was installed in place on all three designated devices without clearing app data; the existing databases upgraded to schema v7 with the kitchen printer disabled by default. A temporary configuration for an 80 mm network ESC/POS printer and a temporary PromptPay ID/account name were saved on each device. On the Honor X7 and Xiaomi Pad 5 the kitchen **Test print** and **Send to kitchen** were used; on the Mi 10T Pro both were used through the accessibility helper. Each cart contained two Pad Thai with Extra peanuts and stayed open after sending, with the inline `Kitchen ticket sent · 1 printer.` message. Kitchen printing did not change the catalogue or sales: the Pad Thai stock stayed at 33/34/35, active products stayed at 503, sales stayed at 3/2/1 and held bills stayed at 0 on Honor X7/Pad 5/Mi 10T Pro. A saved receipt on each device showed the PromptPay QR and account name in the preview, and **Print / PDF** opened Android's print dialog with the one-page HTML5 receipt containing the shop logo, QR, account name and footer. The pre-final pass observed the network printer drop the first connection on the Pad 5 and Mi 10T Pro; the final build retries a failed connect once before writing any bytes. The temporary kitchen printer and PromptPay details were removed afterwards: all three shops are back to kitchen printing disabled, blank hosts and blank PromptPay fields. No PowerPOS crashes were logged.

On 2027-01-01 the 2.10.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. On first launch each device copied its working images into shared storage, reaching 504 files in `Download/PowerPOS` on the Honor X7, Xiaomi Pad 5 and Mi 10T Pro: `shoplogo.png` plus 503 product photos whose filenames matched `filesDir/products/` and whose SHA-256 matched the private originals. On each device the shop logo was uploaded, replaced, removed and restored through the Settings image picker; the shared `shoplogo.png` followed every change (updated, deleted on removal, then matched the restored original), and the saved sale receipt preview showed the logo again. The temporary test logos and the original-logo backup files were removed from the devices' `Pictures` folders afterwards, while `Download/PowerPOS` was left populated as the feature's intended output. On the Honor X7 the **Back up images now** button first reported `All images are already in Download/PowerPOS.`, and after one shared product copy was deleted it restored it and reported `Images backed up to Download/PowerPOS · 1 new file.` The temporary Mi accessibility runner was removed. Sales, pending bills, active products, active categories and Pad Thai stock were unchanged at 3/2/1 sales, 0 held bills, 503 products, 27 categories and 33/34/35 stock on Honor X7/Pad 5/Mi 10T Pro. No PowerPOS crashes were logged.

On 2027-01-01 the 2.11.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. On each device a saved receipt was opened and **Email PDF** was used with three recipients entered as `one@example.com;two@example.com,three@example.com`. The PDF was created locally and the email compose screen opened directly in the device's default mail app — Gmail on the Honor X7 and Xiaomi Pad 5, and Thunderbird on the Mi 10T Pro — with all three recipients (Honor and Pad chips; Mi showed `one@example.com, +2`), the receipt subject and body, and the attached `PowerPOS-<receiptNo>.pdf`. The cached PDFs were pulled and checked: the 80 mm output was one 227-point-wide page on each device (Honor X7 69,596 bytes, Pad 5 147,737 bytes, Mi 10T Pro 147,693 bytes) and the Honor X7 A4 output was one 595×842-point page; extracted text matched the receipt content and rendered pages showed the shop logo, header, items, add-ons, totals, Thai baht amounts and footer. A temporary PromptPay ID and account name on the Honor X7 produced the PromptPay QR, caption and account name in the emailed 80 mm PDF; those fields were then cleared. The Honor X7 invalid-address check displayed the translated Thai error, and the Mi 10T Pro rejected `not-an-email` without creating a new PDF. The Thai dialog title, To label, hint, buttons and error were checked on the Honor X7, then the interface was returned to English. Temporary Gmail drafts on the Honor/Pad account and the Thunderbird draft on the Mi were discarded, the Mi accessibility runner was removed and its simulated charger state was reset. Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27 and Pad Thai stock at 33/34/35. No PowerPOS crashes were logged.

On 2027-01-01 the 2.12.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. Opening a saved receipt showed the new HTML preview by default on the Honor X7, Xiaomi Pad 5 and Xiaomi Mi 10T Pro: the same HTML5 receipt used for printing, with the shop logo, address, receipt details, items and add-ons, totals and footer. The preview scrolled down to the footer inside the dialog on each device, and switching **Paper** redrew it in A4 and back to 80 mm on the Honor X7. The preview controls wrapped onto a second row on the Mi 10T Pro's portrait screen and stayed on one row on the Honor X7 and Pad 5. Toggling **HTML preview** off showed the plain-text preview with its separate shop logo, and toggling it on returned to the HTML view; the choice survived closing and reopening a receipt on the Honor X7. A temporary PromptPay ID and account name on the Honor X7 appeared as the QR, `PromptPay` caption and account name in the HTML preview; the fields were cleared again afterwards. The Mi accessibility runner was removed and its simulated charger state reset. Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27 and Pad Thai stock at 33/34/35. No PowerPOS crashes were logged.

On 2027-01-01 the 2.13.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. On first launch the existing Download/PowerPOS mirror was reconciled: on each device the folder held 504 files, `shoplogo.png` plus 503 product photos, and every product filename exactly matched the current `barcode_description_qty_unit_price1_price2_price3.jpg` name computed from that device's product rows. All 503 shared product files on each device were JPEG (`ffd8ff`) and the old private-name mirror files were gone. The Settings **IMAGE BACKUP** card was checked on the Honor X7. Deleting the Pad Thai backup and tapping **Back up images now** restored it with `Images backed up to Download/PowerPOS · 1 new file.`; tapping again reported `All images are already in Download/PowerPOS.` Changing Pad Thai's Walk-in price from 89.00 to 90.00 in the product editor on the Honor X7 renamed its shared file to the `..._33_plate_90.00_95.00_105.00.jpg` name; restoring 89.00 removed the temporary file and restored the original `..._89.00_95.00_105.00.jpg` name. The product data was back to its starting values. Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27 and Pad Thai stock at 33/34/35. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

On 2027-01-01 the 2.14.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. Startup added `Download/PowerPOS/shopsetting.json` on each device, bringing the folder to 505 files: `shoplogo.png`, 503 product JPEGs and the settings file. On the Honor X7, Xiaomi Pad 5 and Xiaomi Mi 10T Pro the 686-byte pretty-printed UTF-8 JSON had `schema_version` 1 and every stored value matched the current `shops` row: shop code/name/address/phone/email, receipt header/footer, currency symbol, negative-stock and separate-order flags, VAT, service charge, daily bill quota, blank PromptPay fields, `logo_file` referencing `shoplogo.png`, and the disabled kitchen printer with an empty hosts array, port 9100, label Kitchen and code page 20. On the Honor X7, saving the shop name as `PowerPOS Demo Shop TEST` in **Shop settings** rewrote `shopsetting.json` immediately with the new name; restoring `PowerPOS Demo Shop` rewrote it back while the folder stayed at 505 files. The product photo backup names were unchanged. Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27 and Pad Thai stock at 33/34/35. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

On 2027-01-01 the 2.15.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. The **Products & add-ons** header showed **Export brochure** on each device, and tapping it changed the button to **Preparing…** while the PDF was generated. The English label was checked on all three devices; switching to Thai on the Honor X7 showed **ส่งออกโบรชัวร์** and the interface was returned to English. The button stayed on the first row on the Honor X7 and Xiaomi Pad 5 and wrapped onto a second row on the Mi 10T Pro's portrait screen. On all three devices Android's share sheet showed `PowerPOS-Product-Menu.pdf` (with the localized **Export brochure** title). The cached PDFs were pulled with `run-as` and checked: each was 39 A4 pages with a 595×842-point MediaBox, a shop-logo cover with the 503-product/27-category count and a 27-section index with page numbers, followed by 38 content pages containing 503 product cards. Every active product name and current **Walk-in** price was present, with 443 **Member** and 19 **VIP** prices, matching the database. Rendered pages from the Honor X7 file showed the cover, category headings, photos, long Thai names, units and tier prices; no product name was ellipsized. The generated files were 11,659,535 bytes (Honor X7), 11,717,481 bytes (Xiaomi Pad 5) and 11,717,519 bytes (Xiaomi Mi 10T Pro). Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27, active add-ons at 16, Pad Thai stock at 33/34/35 and `Download/PowerPOS` at 505 files; no product or category data was changed by exporting. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

On 2027-01-01 the 2.16.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. A saved receipt opened as HTML only on the Honor X7, Xiaomi Pad 5 and Xiaomi Mi 10T Pro: the old **HTML preview** toggle and plain-text preview were gone, and the dialog showed the HTML receipt with **Paper**, **Share**, **Copy receipt**, **Email PDF** and **Print / PDF**. On each device **Share** wrote `cache/receipts/PowerPOS-<receipt-no>.html` and opened a share sheet listing that file; the pulled Honor X7, Pad 5 and Mi 10T Pro files were 95,172 bytes each, started with `<!DOCTYPE html>`, contained the shop logo, receipt number, **Walk-in** price, total and closing `</html>`. **Copy receipt** showed `Receipt copied.` on each device. On the Honor X7, **Print / PDF** still opened the HTML receipt in Android's print dialog. The legacy `receipt_preview_html` preference is no longer read. Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27, active add-ons at 16, Pad Thai stock at 33/34/35 and `Download/PowerPOS` at 505 files. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

On 2027-01-01 the 2.17.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. Opening **Email PDF** from a saved receipt showed the To field prefilled with `powerplayx@gmail.com; powerplayx@outlook.com` on the Honor X7, Xiaomi Pad 5 and Xiaomi Mi 10T Pro. On the Honor X7, **Create PDF** opened Gmail with `powerplayx@gmail.com` as the From account, both addresses in To, the receipt subject, the body with the total and `PowerPOS-POWERPOS-270101-0003.pdf` attached; the temporary draft was deleted afterwards. The Pad 5 and Mi 10T Pro showed the same two prefilled addresses. Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27, active add-ons at 16, Pad Thai stock at 33/34/35 and `Download/PowerPOS` at 505 files. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

On 2027-01-01 the 2.18.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. The Reports screen opened with editable From/To date fields and Today / Last 7 days / This month shortcuts. The report body rendered as a self-contained HTML document in a locked-down WebView, with the category ring chart and favorite-item bar chart above the summary cards. On the Honor X7, changing the fields to `2027-01-02` and `2027-01-01` and pressing **Show report** displayed `From date must be on or before To date.` without replacing the report. A valid custom range `2026-12-30 → 2026-12-31` updated the date fields and HTML report and showed the empty states for category, item, day and payment data. **Last 7 days** restored the shortcut range and sales; on the Mi 10T Pro the same custom date entry produced the empty states and **Today** restored the sales report. The Pad 5 rendered the HTML report and controls. The report document labels are English like the HTML receipt; the date labels and shortcuts follow the app's English/Thai interface. Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27, active add-ons at 16, Pad Thai stock at 33/34/35 and `Download/PowerPOS` at 505 files. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

On 2027-01-01 the 2.19.0 build was installed in place on all three designated devices without clearing app data; the databases stayed at schema v7. The pre-update backup on each device had 505 flat files at the root. Startup reconciled it into 27 immediate category folders containing all 503 product JPEGs, with only `shoplogo.png` and `shopsetting.json` left at the root (505 files total). Every backup path and folder matched the device's live active products and current categories, all 503 shared product files started with JPEG magic `FF D8 FF`, and the pulled `shopsetting.json` matched every field of the live shop row. On the Honor X7, Pad 5 and Mi 10T Pro, deleting the Pad Thai photo from its `Noodles` folder and pressing **Back up images now** restored it with `Images backed up to Download/PowerPOS · 1 new file.`; the next press showed `All images are already in Download/PowerPOS.`. On the Honor X7, renaming `Noodles` to `Noodles Folder` moved the photo to the new folder and removed the old empty folder, and renaming it back restored the original folder while removing the test folder. Sales stayed at 3/2/1, pending bills at 0, active products at 503, active categories at 27, active add-ons at 16, Pad Thai stock at 33/34/35, the backup at 27 folders plus the two root files and 505 files total, and the schema at v7. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

On 2027-01-01, after the 2.19.0 pass, simulated sales history was seeded into all three device databases and intentionally left there for report testing. The history covers **2026-01-01 through 2026-12-31** (365 days): the Honor X7 has 2,951 simulated bills / 6,685 lines, the Pad 5 2,895 / 6,574, and the Mi 10T Pro 2,961 / 6,739. Revenue in that range is ฿1,336,992.48, ฿1,276,950.20 and ฿1,307,486.05 respectively; average bills are ฿453.06, ฿441.09 and ฿441.57. Bills use varied products and categories, quantities, price tiers, add-ons, discounts, cash/card/QR/transfer/other payments and cashiers. The 2026 receipts are sequential per day and their `sale_counters` rows are set. The original 2027 sales remain unchanged in content and now follow the simulated rows by ID, so **Recent receipts** still shows 2027 first (total sales including the original 3, 2 and 1 are 2,954, 2,897 and 2,962). Stock, stock movements, pending bills, categories, products, add-ons, settings, backup files and schema v7 are unchanged; the simulated bills intentionally have no stock movements. The full-year HTML report rendered on the Honor X7 with revenue ฿1,336,992.48.

On 2027-01-01 the 2.20.0 build was installed in place on all three designated devices; databases stayed at schema v7 and retained the simulated 2026 history plus the original 2027 bills, totaling 2,954 / 2,897 / 2,962 bills, with stock, pending bills, backups and the original 2027 receipts unchanged. Reports replaced its typed date fields with **From date** and **To date** buttons opening a compact calendar with previous/next month and year controls, weekday columns, selection highlight and Cancel/Done. On the Honor X7, the From picker selected `2026-12-01` and the To picker selected `2026-12-31`; **Show report** then rendered the December 2026 report. Cancel left the current date unchanged. Entering `2026-12-31` as From and `2026-12-01` as To and pressing **Show report** displayed `From date must be on or before To date.` without replacing the December report, and **Last 7 days** restored `2026-12-26 → 2027-01-01`. Switching the Honor to Thai showed Thai date buttons, the `ธ.ค. 2026` month label, Thai weekday and navigation labels, and ยกเลิก / เสร็จสิ้น actions; the interface was returned to English. The Pad 5 and Mi 10T Pro each selected the same December dates through both pickers and rendered the December 2026 report. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

On 2027-01-01 the 2.21.0 build was installed in place on all three designated devices; the existing databases upgraded from schema v7 to v8 and retained the simulated 2026 history plus the original 2027 bills (2,954 / 2,897 / 2,962 sales), products, stock, pending bills and image backups. **Shop settings** gained a **Self-order URL** field with explanatory help and inline validation. On the Honor X7, saving a sample link persisted it to `shops.self_order_url` and `shopsetting.json`; a `localhost` link displayed `Use a LAN or public address; localhost links only work on this device.` under the field, left **Save settings** usable, and did not overwrite the previous saved link. Exporting with the sample link produced a 39-page A4 brochure with a single cover QR decoding to the exact configured URL, all 503 active product cards exactly once, all 27 categories in the cover index, and `Page 39 of 39`. Clearing the URL saved a blank value and the next export had zero QR codes and no SELF-ORDER panel. The Pad 5 and Mi 10T Pro each saved the same sample link, exported a brochure whose cover QR decoded exactly, and then cleared the field; the Mi's Thai settings labels and help were checked. The sample link was test-only and was removed from all three devices, so the brochures currently omit the QR until a real self-order link is entered. The Mi accessibility runner was removed and its simulated charger state reset. No PowerPOS crashes were logged.

The **Xiaomi Mi 10T Pro** (`M2007J3SG`, Android 12) had PowerPOS Kotlin 2.1.0 installed on 2027-01-01 through the on-device package installer because MIUI blocked ADB APK installs and shell input injection on this unit; the 2.2.0 and 2.3.0 updates were installed the same way, with Play Protect’s app scan. The 2.4.1 update was installed with `adb install -r` after enabling “Install unknown apps” for PowerPOS; the 2.5.0, 2.6.0, 2.7.0, 2.8.0, 2.9.0, 2.10.0, 2.11.0, 2.12.0, 2.13.0, 2.14.0, 2.15.0, 2.16.0, 2.17.0, 2.18.0, 2.19.0, 2.20.0 and 2.21.0 updates were installed in place with the same method. See [AGENTS.md](AGENTS.md).

The **Xiaomi Pad 5** (`mi5tablet`, model `21051182G`, Android 13) was updated in place from 2.0.0 to 2.1.0, 2.2.0, 2.3.0, 2.4.1, 2.5.0, 2.6.0, 2.7.0, 2.8.0, 2.9.0, 2.10.0, 2.11.0, 2.12.0, 2.13.0, 2.14.0, 2.15.0, 2.16.0, 2.17.0, 2.18.0, 2.19.0, 2.20.0 and 2.21.0 on 2027-01-01.

## Data

- Database: `powerpos.db`, schema version **8**.
- New tables/columns versus the Java mobile app (version 5): `product_options`, `sale_items.options_json`, the kitchen printer settings on `shops` (`kitchen_printer_enabled`, `kitchen_printer_hosts`, `kitchen_printer_port`, `kitchen_printer_label`, `kitchen_printer_code_page`) and `shops.self_order_url`.
- Product photos: `filesDir/products/` (working copies); mirrored to `Download/PowerPOS/<Category>/` as JPEG under the current import-style name `barcode_description_qty_unit_price1_price2_price3.jpg`. The folder is the sanitized current category name, with `Uncategorised` for a missing category; the shop logo and settings stay at the backup root. A category rename or product reassignment moves the shared photo, and legacy flat root photos are removed.
- Image-backup manifest: `filesDir/image-backup-manifest.tsv` records each shared relative path's source path, size and modification time so unchanged photos are skipped and renames, category moves and stale copies are detected. It is a disposable app-private cache, not user data; deleting it makes the next sync rewrite the shared copies.
- Shop settings backup: `Download/PowerPOS/shopsetting.json` (`schema_version` 1) holds the current shop profile/receipt/currency/tax/service-charge/quota/PromptPay/kitchen-printer settings, self-order URL, logo reference and flags. It is refreshed on every **Shop settings** save, at startup and on manual backup, and is not yet imported back. No additional database schema change.
- Shop logo: `filesDir/shop/`, with its path in `shops.image_path`; the demo banner is seeded once for the demo shop; mirrored to `Download/PowerPOS/shoplogo.png`.
- Email receipts: generated on demand as `cacheDir/receipts/PowerPOS-<receipt no>.pdf` and shared through the app's FileProvider. Recipients, email bodies and SMTP credentials are not stored; the device's email app sends the message. No database schema change.
- HTML receipt shares: generated on demand as `cacheDir/receipts/PowerPOS-<receipt no>.html` and shared through the FileProvider as `text/html`. The cache is disposable. Copy uses the rich HTML clipboard (`ClipData.newHtmlText`) with a short summary fallback. The legacy `receipt_preview_html` preference is no longer used. No database schema change.
- Product brochure: generated on demand as `cacheDir/brochures/PowerPOS-Product-Menu.pdf` and shared through the app's FileProvider. When the shop has a valid self-order URL, the cover contains a locally generated QR for that exact link; a blank URL omits the QR panel. The cache is disposable; no database schema change or user data is written during export.
- Held bills: `pending_bills.items_json`, whose items now also carry `options: [{id,name,price}]`.
- The schema has a v5 → v6 → v7 upgrade path, but this build uses a new application ID (`com.powerpos.mobile.kotlin`), so it does not read the original app’s private database. The original app and its data stay installed.

## Scope and known differences

This is a functional core rewrite with a complete add-on path, not a line-for-line port of every auxiliary screen in the Java app. Deliberately not included yet:

- the MariaDB/PostgreSQL **Upgrade** sync, `settings.sync`, server photo upload and store ZIP export;
- the order-removal log, separate-order mode, pre-bill printing, and storing a customer email address on a sale or sending mail from the app itself (the receipt dialog can hand a PDF to the device's email app);
- silent unattended updates — the app downloads and verifies the APK, but Android requires the user to confirm installation (and may show a Play Protect prompt);
- full A4 invoice styling — A4 prints the same receipt content in a larger readable layout rather than the Java app’s multi-page invoice design.

Other intentional changes:

- Shop settings can only be saved by an Administrator.
- Cashiers can open the catalogue but cannot create, edit, delete products/add-ons/categories or apply discounts.
- The demo seed adds sample add-ons to eight menu items.

## License

PowerPOS Kotlin is licensed under the [PolyForm Noncommercial License 1.0.0](LICENSE).

- **Free for personal use and other noncommercial purposes.** You may use, modify and distribute the software for noncommercial purposes under the terms of the license.
- **Commercial use requires a separate license.** Using the software in or for a business, selling it or modified versions, or offering paid services based on it is not permitted under the free license. To request commercial licensing, contact [@powerplayx](https://github.com/powerplayx) or open an issue in this repository.
- **Keep the notices.** Redistributed copies must include the license terms and the copyright notice in [LICENSE](LICENSE).

The Sarabun font remains under the SIL Open Font License (`app/src/main/assets/OFL-Sarabun.txt`); other third-party material keeps its own terms.

## Credits

The demo menu archive, launcher artwork and Sarabun font files come from the PowerPOS-mobile project. Sarabun is distributed under the SIL Open Font License; `app/src/main/assets/OFL-Sarabun.txt` is included. Add-on semantics are derived from PowerPOS-online. Camera preview and frame analysis use AndroidX CameraX, and barcode/QR decoding uses the ZXing core library, both under Apache License 2.0.
