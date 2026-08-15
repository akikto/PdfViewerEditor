# PDF Viewer & Editor

Native Android app (Kotlin + Jetpack Compose) for viewing and managing local PDF files, built as a foundation for further PDF editing features.

## Status: Foundation stage

This is the first development milestone. It implements only:

- Local PDF storage (an app-private `pdfs/` folder — no storage permissions required)
- Import a PDF via the system document picker
- File list screen (name, size, date)
- Open/view a PDF (page-by-page rendering, optimized for large files)
- Rename a PDF
- Share a PDF (via `FileProvider`)

No other features are implemented yet. Edit, Split, Merge, Crop, Scan to PDF, and Add Text are **planned but intentionally not started** — see [Architecture](#architecture-for-planned-features) below for how the codebase is set up to accommodate them.

## Requirements

- Android Studio (current stable) — this project was authored on AGP 8.7.2 / Kotlin 2.0.21. If Android Studio offers an Upgrade Assistant prompt for a newer AGP/Kotlin (e.g. AGP 9.x) when you open the project, it's safe to accept — the assistant migrates the build files for you.
- JDK 17 (bundled with current Android Studio)
- minSdk 24 (Android 7.0), targetSdk 34

## Getting started

1. Open the project root in Android Studio.
2. Let Gradle sync (Android Studio will regenerate the Gradle wrapper jar automatically on first sync).
3. Run the `app` configuration on a device or emulator.

## Architecture

```
app/src/main/java/com/akik/pdfviewer/
├── PdfViewerApplication.kt      # Application class, owns AppContainer
├── MainActivity.kt              # Hosts the Compose NavHost
├── di/                          # Manual dependency injection (no framework)
├── domain/
│   ├── model/                   # PdfFile
│   └── repository/              # PdfRepository interface (the extension seam)
├── data/
│   ├── local/                   # PdfStorage (file I/O), LocalPdfRepository
│   └── pdf/                     # PdfPageRenderer (on-demand page rendering)
├── navigation/                  # Destinations + NavGraph
├── ui/
│   ├── theme/
│   ├── common/                  # Shared composables (RenameDialog, EmptyState)
│   ├── filelist/                # File list screen + ViewModel
│   └── viewer/                  # PDF viewer screen + ViewModel
└── util/
```

**Layering:** UI (Compose screens/ViewModels) → domain (`PdfRepository` interface) → data (`LocalPdfRepository`, `PdfStorage`, `PdfPageRenderer`). UI code never touches `java.io.File` directly; it always goes through the repository. This is what keeps the planned features additive rather than requiring rewrites.

### Fast large-PDF rendering

`PdfPageRenderer` wraps `android.graphics.pdf.PdfRenderer` and renders **one page at a time**, on a background dispatcher, with an LRU bitmap cache. The viewer screen is a `LazyColumn`, so only pages currently visible on screen are ever decoded — a 500-page PDF opens just as fast as a 5-page one, because nothing beyond the first visible pages is rendered up front.

### Architecture for planned features

- **Edit / Crop / Add text**: These will read the source PDF via `PdfRepository.getFile()` and write results back through `PdfRepository` (a `savePdf`-style method can be added to the interface without touching UI code). `PdfPageRenderer`'s page-based rendering is reusable for an edit canvas.
- **Split / Merge**: Multi-file operations belong in `PdfRepository` as new methods (e.g. `splitPdf`, `mergePdf`) — they operate on `PdfFile`s the same way `importPdf`/`renamePdf` already do.
- **Scan to PDF**: A new data-layer class (e.g. `ScanToPdfConverter`) converts camera output into a PDF file, then hands it to `PdfRepository.importPdf`-style logic to land in the same managed folder as everything else.
- Each new feature gets its own screen + ViewModel under `ui/`, wired into `navigation/Destinations.kt` and `di/ViewModelFactory.kt`, following the same pattern as `filelist/` and `viewer/`.

### Why no database yet

The local `pdfs/` folder is the single source of truth; the repository just lists it. This keeps the foundation simple. If a future feature needs richer metadata (tags, search index, edit history) than the filesystem can express, a Room database can be introduced behind the existing `PdfRepository` interface without changing any UI code.

### Why no DI framework yet

`di/AppContainer.kt` is a small manual container. It's easy to follow at this project's current size. If the dependency graph grows substantially once the planned features land, swapping in Hilt is a contained change (only `di/` and the `Application` class would need to change).

## Testing

`app/src/test/java/com/akik/pdfviewer/data/local/PdfStorageTest.kt` covers the pure file-naming logic (extension handling, filename sanitization, collision-safe renaming) on the plain JVM — no emulator needed.

`app/src/test/java/com/akik/pdfviewer/data/pdf/ops/` covers `PdfOperationNaming` (output filename conventions for split/merge/crop/edit/scan) and `PdfPageRangeParser` (Split's page-range validation) — also plain JVM, no PDFBox or Android dependency.

Run with:

```
./gradlew testDebugUnitTest
```

## Feature set (Edit, Split, Merge, Crop, Scan)

All five planned PDF-writing features are implemented using **PDFBox-Android** (`com.tom-roush:pdfbox-android`), since Android's built-in `android.graphics.pdf.PdfRenderer` is read-only and cannot write PDFs. `PDFBoxResourceLoader.init()` runs once in `PdfViewerApplication.onCreate()`.

- `data/pdf/ops/` holds one dedicated engine per operation (`PdfMergeEngine`, `PdfSplitEngine`, `PdfCropEngine`, `PdfTextEditEngine`, `ScanToPdfEngine` + `ScanImageProcessor`), each running off the main thread (`Dispatchers.Default`) and returning `Result<T>`.
- `domain/repository/PdfOperationsRepository` + `data/local/LocalPdfOperationsRepository` wire those engines to the existing `PdfStorage` naming/collision logic and refresh `PdfRepository.pdfFiles` automatically — generated PDFs appear in the file list immediately, same as import.
- Every operation reads its source file(s) and writes a **new** file; originals are never modified.
- Split/Crop/Add-text currently act on a single page (first page for Crop/Edit, a user-chosen range for Split) to keep the touch UI on one screen — `PdfCropEngine.cropPages` already accepts multiple page indices if a future multi-page picker is added.
- Scan to PDF downsamples and EXIF-rotation-corrects captured photos (`ScanImageProcessor`) before embedding them, so a multi-page scan doesn't produce an oversized PDF or spike memory.

### Unicode / Bengali typed text

`PdfTextEditEngine` embeds **Noto Sans Bengali** (`PDType0Font.load`, `embedSubset = true`) for all typed text — Bengali and Latin alike — instead of `PDType1Font.HELVETICA`, which only supports Latin/WinAnsi and throws on anything outside that range.

The font binary (`app/src/main/assets/fonts/NotoSansBengali-Regular.ttf`) and its license file (`app/src/main/assets/fonts/OFL.txt`) are bundled directly in this repository — no download step is needed to use this feature. See `app/src/main/assets/fonts/ATTRIBUTION.md` for the required copyright/license notice.

**Known residual limitation:** PDFBox draws each Unicode code point as its own glyph in sequence — it doesn't run an OpenType shaping engine (no GSUB/GPOS, unlike HarfBuzz). Simple Bengali text renders correctly, but visually complex conjunct consonant clusters may not compose exactly as they would in a browser or word processor.


- No Firebase, no login/accounts, no ads, no subscriptions — none are used anywhere in this codebase.
- No storage permissions are requested. Import uses `ActivityResultContracts.OpenDocument()` (Storage Access Framework), and sharing uses a `FileProvider` scoped to the app's own `pdfs/` folder.
- Minification (`isMinifyEnabled`) is currently off for both build types to keep this early stage simple to debug; enable it for release builds once the app is closer to a store submission.

## Build verification status

The development sandbox this project was authored in has no Android SDK, no Gradle, no Kotlin compiler, and no network access — so a real `./gradlew build` / `./gradlew test` / `./gradlew lint` has **not** been run against this code yet. That first real build should happen in Android Studio (or CI) before this branch merges.

In place of a real build, every file went through a manual verification pass: every Gradle version-catalog reference checked against its catalog entry, every XML file validated as well-formed, every manifest resource reference (`@mipmap`, `@drawable`, `@xml`, `@style`) checked against an actual resource, every `R.string.*` usage checked against `strings.xml`, and every Kotlin file traced by hand for import/type/API correctness. The `PdfStorageTest` assertions were also dry-run against a line-for-line re-implementation of `PdfStorage`'s logic in Python, and all 8 passed. This caught and fixed several real issues (see commit history) but is **not a substitute for compiling the code** — please run a real sync/build as the first step when you open this in Android Studio.
