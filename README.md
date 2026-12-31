# PowerPOS mobile — Kotlin rewrite

A native Android, offline-first point-of-sale app rewritten in **Kotlin + Jetpack Compose**, with product **add-on items** modelled on [PowerPOS-online](../PowerPOS-online)'s product-options feature.

This is the working Kotlin replacement for [PowerPOS-mobile](https://github.com/powerplayx/PowerPOS-mobile). The original Java app and its data are left untouched on the Honor X7 test device; this app installs beside it as `com.powerpos.mobile.kotlin`.

**Version:** 2.0.0 (versionCode 20000)  
**APK:** [PowerPOS-kotlin-2.0.0-debug.apk](dist/PowerPOS-kotlin-2.0.0-debug.apk)  
**SHA-256:** `570BE06E18B0E26310173213819AB19C9AFCE266C8129CF74EE1FB3ACB39C0F2`

**License:** [PolyForm Noncommercial 1.0.0](LICENSE) — free for personal and other noncommercial use; commercial use requires a separate license.

The APK is built and signed with the local debug key. Replace it with a private release keystore before store distribution.

## Screenshots

Captured on the **Honor X7** (Honor Pad X7, model `JMS-L09`, Android 15), one of the two designated test devices. The other is the **Xiaomi Mi 10T Pro** (`mi10tpro`); see [AGENTS.md](AGENTS.md) for the testing rules.

| Register and fixed cart | Add-on chooser | Receipt with add-ons |
|---|---|---|
| ![Register with product grid and current order](docs/screenshots/register.png) | ![Add-on chooser for Pad Thai](docs/screenshots/add-ons.png) | ![Receipt showing Extra peanuts and totals](docs/screenshots/receipt.png) |

| Product and add-on editor | Checkout | Held bills |
|---|---|---|
| ![Add-on rows in the product editor](docs/screenshots/product-add-ons.png) | ![Take payment sheet](docs/screenshots/checkout.png) | ![Pending bill with add-on snapshot](docs/screenshots/pending.png) |

## Demo accounts

| Username | Password | Role |
|---|---|---|
| `admin` | `admin123` | Administrator |
| `manager` | `manager123` | Manager |
| `cashier` | `cashier123` | Cashier |

The first launch creates the local SQLite database, the 27-product demo menu with photos, and 16 demo add-ons across eight products. No network connection is needed after installation.

## What it does

- **Sign in and roles** — PBKDF2-style stretched SHA-256 password hashes in the same `pbkdf2$iterations$salt$hash` format as the Java app. Administrators run the shop; Managers can edit products, add-ons and categories and apply discounts; Cashiers get the register, held bills, sales, reports and a read-only catalogue. Shop settings are Administrator-only in this build.
- **Responsive layouts** — on short landscape screens such as the Honor X7 (533 dp tall) the register uses the full-width grid plus a bottom cart bar and scrollable cart sheet; the fixed side cart is used only when both width and height have room. Login switches to a side-by-side brand/card layout, and dialogs reserve room for the system navigation bar so action buttons stay visible.
- **Register** — responsive product grid with photos, category chips, search, manual barcode lookup, stock badges and a clear add-on count on every applicable product.
- **Add-ons** — products with options open a “Choose add-ons” sheet. Tick any combination; the unit price updates immediately. Options stack on the selected Price 1/2/3 tier. Free options show as “Free”.
- **Cart** — add-ons appear under each line with their extra price. A product with a different add-on combination is a separate line; re-adding the same combination increases that line. Tap **Add-ons** on a line to edit it, or tap the quantity to type an exact amount.
- **Pricing** — subtotal, manager discount, service charge, VAT at every stage, Price 1/2/3 tiers with fallback to Price 1, and cash received/change. Discounts are calculated before service charge and VAT.
- **Hold and resume** — hold a bill with a short note. Add-on snapshots are stored in the held bill. Resuming validates every product and selected add-on and restores the live add-on price.
- **Checkout** — cash, card, QR / PromptPay, bank transfer and other. PromptPay QR payloads are generated locally (EMVCo TLV + CRC-16) with ZXing; no Play Services or network is used. The repository validates products, option ids, stock and prices again before writing the sale.
- **Stock** — checkout decrements stock, records a stock movement and keeps stock aggregation correct when the same product appears on several add-on variants in one sale.
- **Receipts** — 80 mm thermal and A4 paper choices, preview, copy, share, and Android print / PDF. Receipts include the selected add-on names and prices. The paper choice is remembered.
- **Sales** — today’s revenue, bill count and average bill, recent receipts with an **Add-ons** marker, receipt reopen, and CSV export.
- **Reports** — today / last 7 days / this month; revenue, items, average bill, items with add-ons and add-on item revenue; takings breakdown; daily bars, payment mix, top products and low-stock list.
- **Products and add-ons** — search, create and edit products, prices, stock, category, photo picker, and an add-on row editor with up to 20 options per product.
- **Categories** — add, rename, recolour or delete. Deleting a category moves its products to Uncategorised; it does not delete products or sales history.
- **Pending bills** — inspect the note, item lines and selected add-ons; resume or delete a held bill.
- **Shop settings** — shop identity, receipt header/footer, currency, VAT, service charge, daily quota, negative-stock permission, PromptPay details, dark theme.
- **Offline storage** — SQLite database in app-private storage; product photos copied into `filesDir/products/`. The app requests no network permission.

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
| Receipts and reports show add-on labels | `OptionSnapshot.label`, `ReceiptFormatter`, `getReport(...).itemsWithAddOns` |

Seeded examples: **Thai Iced Tea** (Extra shot +฿15, Oat milk +฿20, Less sweet free), **Pad Thai** (Extra peanuts +฿10, Extra shrimp +฿40, No egg free), **Green Curry** (Extra spicy free, Add rice +฿15), **Thai Basil Chicken** (Fried egg +฿15, Extra spicy free), **Fresh Lime Soda**, **Pineapple Fried Rice**, **Grilled Pork Neck** and **Mango Cheesecake**.

## Project layout

```text
app/src/main/java/com/powerpos/mobile/
  MainActivity.kt                 Compose entry activity
  PowerPosApp.kt                  Application, repository owner, last-crash file
  data/PosRepository.kt           SQLite schema v6, seed, auth, products, options,
                                  holds, resume, checkout, reports, CSV
  domain/
    Models.kt                     Product, ProductOption, OptionSnapshot, CartLine, ...
    Money.kt                      Rounding, formatting, order totals
    CartEngine.kt                 Combination keys, merging, option rules
    ImageParser.kt                PHP/Java-compatible photo filename parser
    PromptPay.kt                  EMVCo PromptPay payload and CRC-16
    Receipt.kt                    Receipt paper choice and text formatter
  ui/PosViewModel.kt              StateFlow app state, coroutine repository calls
  ui/AppRoot.kt                   Navigation drawer, top bar, snackbars, crash notice
  ui/components/                  Add-on sheet, cart, checkout, receipt/PDF, dialogs
  ui/screens/                     Login, Register, Pending, Products, ProductEditor,
                                  CategoryManager, Sales, Reports, Settings
  ui/theme/Theme.kt               Light/dark Material 3 theme and Sarabun typography
app/src/test/java/...             22 JUnit/Robolectric tests
docs/ADDONS.md                    Add-on design notes
docs/screenshots/                 Captured tablet screenshots
dist/PowerPOS-kotlin-2.0.0-debug.apk
```

The main source set is 28 Kotlin files (~8,640 lines); there are no Java source files and no WebView.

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

Designated test devices are the **Honor X7** and the **Xiaomi Mi 10T Pro** (`mi10tpro`), as recorded in [AGENTS.md](AGENTS.md). The recorded device pass below was performed on the Honor X7.

`testDebugUnitTest` runs 22 tests:

- `AddOnDomainTest` — option selection keys, deduplication, tier pricing, same/different combination merging, option editing and quantity merge, removed-option rejection, validation limits, tax/discount ordering.
- `UtilitiesTest` — money rounding/formatting, photo filename parser, PromptPay CRC/payload, roles.
- `ReceiptFormatterTest` — add-on names/prices and totals in receipts, paper preference fallback.
- `RepositoryIntegrationTest` — real SQLite via Robolectric: demo seed and login, add-on snapshots through hold/resume, deactivation of removed options, stale-option checkout rejection, live price refresh, stock aggregation, sale snapshots, receipts, reports, CSV, product/option CRUD and category reassignment.

The final 2.0.0 build was installed and exercised on the **Honor X7** (Honor Pad X7, `JMS-L09`, Android 15) in its short landscape viewport: side-by-side login, seeded photo catalogue, scrollable add-on chooser, bottom cart bar and scrollable cart sheet, hold with note, pending list, resume, checkout with visible footer, receipt, Android print preview, product editor add-on rows, category manager and drawer sign-out. The responsive fixes for this device are covered by that device pass; no crashes were logged.

## Data

- Database: `powerpos.db`, schema version **6**.
- New tables/columns versus the Java mobile app (version 5): `product_options`, and `sale_items.options_json`.
- Product photos: `filesDir/products/`.
- Held bills: `pending_bills.items_json`, whose items now also carry `options: [{id,name,price}]`.
- The schema has a v5 → v6 upgrade path, but this build uses a new application ID (`com.powerpos.mobile.kotlin`), so it does not read the original app’s private database. The original app and its data stay installed.

## Scope and known differences

This is a functional core rewrite with a complete add-on path, not a line-for-line port of every auxiliary screen in the Java app. Deliberately not included yet:

- camera barcode scanning — the register supports typing a barcode and searching the catalogue;
- bulk JPG/folder import with filename-based product creation;
- the MariaDB/PostgreSQL **Upgrade** sync, `settings.sync`, server photo upload and store ZIP export;
- the order-removal log, separate-order mode, pre-bill printing, customer email and GitHub update check;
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

The demo menu archive, launcher artwork and Sarabun font files come from the PowerPOS-mobile project. Sarabun is distributed under the SIL Open Font License; `app/src/main/assets/OFL-Sarabun.txt` is included. Add-on semantics are derived from PowerPOS-online.
