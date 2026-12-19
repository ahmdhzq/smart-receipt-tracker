# Smart Receipt Tracker (StrukPintar)

An Android expense tracker that reads receipt photos with **on-device OCR**. Snap a receipt, review what was
recognised, and save it. Everything stays on the phone: no account, no server, no API key.

![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-XML%20Views%20%2B%20Material%203-0B6E4F)
![OCR](https://img.shields.io/badge/OCR-Google%20ML%20Kit%20(on--device)-4285F4?logo=google&logoColor=white)
![Tests](https://img.shields.io/badge/tests-96%20unit%20%2B%2010%20Espresso-0B6E4F)

> 🇮🇩 Dokumentasi lengkap berbahasa Indonesia (termasuk tabel pemenuhan syarat UTS): [README.id.md](README.id.md)

<p align="center">
  <img src="docs/screenshots/01-home.png" width="230" alt="Home screen with monthly total, insights and transaction list">
  &nbsp;
  <img src="docs/screenshots/03-detail.png" width="230" alt="Transaction detail with line items that match the receipt total">
  &nbsp;
  <img src="docs/screenshots/05-report.png" width="230" alt="Monthly report with per-category totals">
</p>

<sub>Screenshots are taken on an Android emulator (Pixel 8 profile, Android 17) with **sample data**, not real receipts.
The UI is in Indonesian, with Rupiah formatting (`Rp 12.500`).</sub>

## Features

| | |
|---|---|
| 📷 **Receipt scanning** | Take a photo or pick one from the gallery. **Google ML Kit** reads the text, and the app extracts the store, total, date and **each line item** (name, quantity, price). |
| ✍️ **Review before saving** | Every field is editable and validated. Fields the OCR could not read are flagged. If the line items do not add up to the total, the app warns you and offers a one-tap fix. |
| ⚡ **Quick add** | Type `kopi 25rb kemarin` on the Home screen and the form opens pre-filled (store, amount, date, guessed category). |
| 📊 **Insights** | The Home card compares this month with the same period last month and shows the largest category. |
| 🗓️ **Month navigation** | Browse previous months. List, totals, report and export all follow the selected month. |
| 🧾 **Transaction detail** | Open a saved transaction to see its line items and whether they match the total. Edit it from there. Swipe a row on Home to delete it, with *Undo*. |
| 📁 **CSV export** | One row per line item, ready for a spreadsheet. UTF-8 with BOM, RFC 4180 quoting, formula-injection guard. |
| 🔒 **Private by design** | Local Room database. OCR runs on the device. No login, no network calls. |

### More screens

<p align="center">
  <img src="docs/screenshots/02-quick-add.png" width="230" alt="Quick add field with a typed sentence">
  &nbsp;
  <img src="docs/screenshots/04-review.png" width="230" alt="Review form pre-filled from the quick add sentence">
  &nbsp;
  <img src="docs/screenshots/06-scan.png" width="230" alt="Scan screen with camera and gallery buttons">
</p>

<p align="center"><sub>Quick add → pre-filled review form → scan screen</sub></p>

## How it works

```
 photo ─► OcrEngine (ML Kit) ─► RowGrouper ─► ReceiptParser + ItemParser ─► CategoryGuesser ─► Review form ─► Room
                │                                      ▲
                └─ weak read? ─► ImageEnhancer ────────┘   (contrast boost, re-read, keep the better result)
```

1. **OCR:** [Google ML Kit](https://developers.google.com/ml-kit) Text Recognition (bundled model, works offline) returns text blocks with bounding boxes.
2. **Row grouping:** `RowGrouper` rebuilds table rows (name on the left, price on the right) from box positions.
3. **Parsing:** `ReceiptParser` picks the total by keyword priority (`grand total` > `total` > `jumlah`) and ignores
   `subtotal`, `tunai`, `kembali`, `ppn`, etc. `ItemParser` extracts line items and skips noise such as phone numbers.
4. **Digit repair:** `DigitRepair` fixes look-alike characters only where the shape is clearly an amount or a date
   (`75.4OO` → `75.400`, `O5/12/2O26` → `05/12/2026`). Ordinary words and sizes such as `SOS` or `1.5l` are left alone.
5. **Second look:** if the first read finds no total or no items, the photo is converted to grayscale with a
   histogram stretch and read again. The result with the higher quality score is kept, so good photos never get worse.
6. **Category:** `CategoryGuesser` uses keyword rules. The user can always change it.

> **What is and is not "AI" here.** OCR is the only machine-learning component (ML Kit, on-device). Quick add is a
> rule-based parser, because ML Kit Entity Extraction does not support Indonesian. Insights are plain arithmetic.
> Category guessing is keyword matching.

## Tech stack

| Area | Choice |
|---|---|
| Language / UI | Kotlin 2.2, XML Views + ViewBinding, Material 3 (light theme, edge-to-edge) |
| Architecture | Multiple Activities, `ViewModel` + `StateFlow`, Kotlin Coroutines, Repository over Room |
| Persistence | Room 2.8 (schema v2, `expenses` + `expense_items` with cascade delete, migration v1 → v2) |
| OCR | **Google ML Kit** Text Recognition 16 (`com.google.mlkit:text-recognition`, bundled model, on-device) |
| Intents | Explicit (with extras) between screens; implicit for camera, image picker, share text, share CSV, view photo |
| Testing | JUnit 4 (96 tests), Espresso (10 tests) |
| Build | AGP 9.4, Gradle 9.6, KSP, JDK 21, `minSdk 26`, `targetSdk 37` |
| Font | Plus Jakarta Sans (OFL), bundled |

## Project structure

```
app/src/main/java/com/example/strukpintar/
├── parser/   ReceiptParser, ItemParser, RowGrouper, DigitRepair, CategoryGuesser,
│             QuickAddParser, SpendingInsights          # pure Kotlin, no Android imports, fully unit-tested
├── ocr/      OcrEngine (ML Kit as a suspend function), ImageEnhancer, Contrast
├── data/     Room entities, DAO, database, repository
├── ui/       Activities (Main, Scan, Review, Detail, Report), ViewModels, adapters
└── util/     Rupiah, DateUtils, CsvExporter, ReportFormatter
```

The parsing logic is kept free of Android dependencies on purpose, so it runs as fast JVM unit tests.

## Getting started

**Requirements:** Android Studio (recent, with JDK 21), an emulator or phone running Android 8.0+.

```bash
git clone https://github.com/ahmdhzq/smart-receipt-tracker.git
cd smart-receipt-tracker

./gradlew assembleDebug            # build the debug APK
./gradlew installDebug             # install on the connected device or emulator
```

Or open the folder in Android Studio, wait for Gradle sync, and press **Run**.

> **Maven Central mirror.** `settings.gradle.kts` lists Google's Maven Central mirror
> (`maven-central.storage-download.googleapis.com`) before `mavenCentral()`, because some networks return HTTP 403
> for Maven Central. If your network is fine, you can delete that one `maven(...)` line.

OCR logs use the tag `StrukPintar/OCR` (Logcat filter).

## Testing

```bash
./gradlew testDebugUnitTest                # 96 JVM unit tests
./gradlew lintDebug                        # Android lint
./gradlew connectedDebugAndroidTest        # 10 Espresso tests (needs an emulator or device)
```

| Suite | What it covers |
|---|---|
| Unit (96) | Receipt samples and number formats, line-item parsing (including a real receipt that once broke it), row grouping, category guessing, digit repair and its negative cases, contrast maths, quick-add sentences, insights, CSV export, month ranges, Rupiah formatting |
| Espresso (10) | Add and save, form validation, items and mismatch warning → detail → edit → delete + Undo, month navigation, export dialog, **end-to-end CSV export** (file content checked line by line), quick add, insights |

Last full run (19 Dec 2026): build OK, 96/96 unit tests passed, lint 0 errors (10 warnings, mostly version bumps),
10/10 Espresso tests passed on an emulator.

> ⚠️ **Run Espresso on an emulator, not on a phone with data you care about.** The tests clear the database.
> Also turn device animations off first, or tests can fail unpredictably:
> `adb shell settings put global window_animation_scale 0` (and `transition_animation_scale`, `animator_duration_scale`).

## Known limitations

- **OCR accuracy has not been measured systematically.** Only two real receipts were tried by hand. The digit-repair
  and contrast-boost steps are covered by unit tests with synthetic data, but their effect on real, faded thermal
  receipts is **not yet proven**.
- The camera and gallery → OCR path is tested manually, not with Espresso. The Report screen has no dedicated Espresso test.
- Category guessing is keyword-based. Unknown stores land in *Lainnya* and can be changed by hand.
- The latest build has been verified on an emulator only.

## Roadmap ideas

- ML Kit Document Scanner for automatic edge detection and perspective correction.
- Per-field OCR confidence shown on the review form.
- Learn from the user's corrections (store → category).
- Duplicate-receipt warning.

## Credits

**Team**

| | Role |
|---|---|
| [ahmdhzq](https://github.com/ahmdhzq) | Developer and project owner |
| [JForJEN](https://github.com/JForJEN) | Co-designer (concept and design, no code) |
| [RenieraE](https://github.com/RenieraE) | Co-designer (concept and design, no code) |

Built as a midterm project for *Mobile Programming* (IF703), Universitas Siber Asia.

**Third-party technology**

- **Text recognition is Google's.** The OCR engine is [Google ML Kit](https://developers.google.com/ml-kit)
  Text Recognition, used as a bundled on-device library. This project wraps it (`OcrEngine`) and builds the receipt
  parsing on top of its output; it does not include its own OCR model. ML Kit is provided by Google under its own
  terms. This project is not affiliated with or endorsed by Google.
- Android Jetpack (Room, ViewModel, Lifecycle, RecyclerView) and Material Components, from Google / AndroidX.
- Plus Jakarta Sans typeface, licensed under the SIL Open Font License.
