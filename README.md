# PDF Viewer & Editor

Native Android app (Kotlin + Jetpack Compose) for viewing, managing and editing PDF files stored locally on the device.

No Firebase, no login/accounts, no ads, no subscriptions.

## Features

**Manage**
- Import a PDF through the system file picker (the file is checked to really be a PDF)
- Open a PDF from another app ("Open with" → PDF Viewer & Editor)
- File list with name, size and date, plus search by file name
- Rename, share and delete (with confirmation)

**View**
- Page-by-page rendering, tuned for large files: only the pages near the screen are kept in memory

**Edit** (every edit saves a **new** PDF; the original is never changed)
- **Organize pages**: select pages, rotate them left/right, delete or restore them, then save
- **Split**: extract a page range into a new PDF
- **Merge**: combine several PDFs in any order
- **Crop**: drag a crop area on any page, for one page or for all pages
- **Add text**: type text (multi-line, English or Bengali) on any page, pick the size and colour, drag it into place
- **Scan to PDF**: take photos of pages with the camera and turn them into a PDF

## Build

There is no Android Studio requirement: every push to any branch is built by GitHub Actions (`.github/workflows/build.yml`), which runs the unit tests and uploads a debug APK as the `app-debug-apk` artifact on the workflow run page.

To build locally instead:

- JDK 17, Android SDK with platform 34
- Gradle 8.9 (the repository has no Gradle wrapper JAR yet, so run `gradle`, not `./gradlew`)

```
gradle testDebugUnitTest   # JVM unit tests
gradle assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

Project versions: AGP 8.7.2, Kotlin 2.0.21, Compose BOM 2024.10.01, minSdk 24 (Android 7.0), targetSdk 34.

## Architecture

```
app/src/main/java/com/akik/pdfviewer/
├── PdfViewerApplication.kt      # Application class: PDFBox init, owns AppContainer
├── MainActivity.kt              # Hosts the Compose NavHost, receives "Open with" intents
├── di/                          # Manual dependency injection (AppContainer, ViewModelFactory)
├── domain/
│   ├── model/                   # PdfFile, CropRectTopLeft
│   └── repository/              # PdfRepository, PdfOperationsRepository interfaces
├── data/
│   ├── local/                   # PdfStorage (file I/O), LocalPdfRepository,
│   │                            # LocalPdfOperationsRepository, ScanStorage
│   └── pdf/
│       ├── PdfPageRenderer.kt   # On-demand page rendering (android.graphics.pdf.PdfRenderer)
│       └── ops/                 # PDFBox engines: merge, split, crop, text, page edit, scan
├── navigation/                  # Destinations + NavGraph
├── ui/
│   ├── common/                  # Shared composables (dialogs, page navigator)
│   ├── filelist/  viewer/  organize/  split/  merge/  crop/  edittext/  scan/
│   └── theme/
└── util/
```

**Layering:** UI (Compose screens + ViewModels) → domain interfaces → data implementations. Screens never touch `java.io.File` directly.

**Storage:** all PDFs live in the app-private `pdfs/` folder, which is the single source of truth (no database). No storage permissions are needed: import uses the Storage Access Framework and sharing uses a `FileProvider`. The camera permission is only requested when the user starts Scan to PDF.

**Rendering:** `PdfPageRenderer` renders one page at a time on a background thread, with a memory-bounded bitmap cache (at most 1/8 of the heap, max 48 MB). The viewer keeps at most 8 rendered pages and re-renders pages that scroll back into view.

**Editing:** Android's `PdfRenderer` is read-only, so all writing uses PDFBox-Android (`com.tom-roush:pdfbox-android`). Each engine in `data/pdf/ops/` runs off the main thread and returns `Result<T>`.

**Page coordinates:** Crop and Add text work in *display space* (points from the top-left of the page as shown on screen). `PdfPageGeometry` converts that to PDF user space, taking into account the page's visible box origin and its `/Rotate` value, so rotated pages and pages with an offset box are edited where the user actually touched.

## Bengali text

`PdfTextEditEngine` embeds **Noto Sans Bengali** (bundled in `app/src/main/assets/fonts/`, SIL Open Font License, see `ATTRIBUTION.md`) for all typed text, so Bengali and English both work.

Known limitation: PDFBox does not run an OpenType shaping engine, so some complex Bengali conjuncts may not join exactly as they would in a word processor. Characters the font does not contain (e.g. emoji) are reported with a clear error instead of crashing.

## Tests

Plain-JVM unit tests (no emulator needed) in `app/src/test/`:

- `PdfStorageTest`: file naming, sanitising, collision handling, PDF signature check
- `PdfOperationNamingTest`: output file names for every operation
- `PdfPageRangeParserTest`: Split page-range validation
- `PdfPageGeometryTest`: display ↔ PDF coordinate conversion for 0/90/180/270° pages
- `PdfTextLayoutTest`: multi-line text splitting

`app/src/androidTest/` has an on-device test that draws Bengali and Latin text into a PDF.

## Notes

- Minification is off for now; enable `isMinifyEnabled` for release builds before publishing.
- Work happens on feature branches; `main` is only updated by merging a finished branch.
