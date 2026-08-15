# Font attribution — Noto Sans Bengali

**Font:** Noto Sans Bengali
**Files in this folder:** `NotoSansBengali-Regular.ttf` (the font) and `OFL.txt` (its license — required to ship alongside it)
**Copyright:** Copyright 2022 The Noto Project Authors (https://github.com/notofonts/bengali)
**License:** SIL Open Font License, Version 1.1 (https://scripts.sil.org/OFL)
**Used for:** all typed text drawn onto PDFs by the Add Text / PDF Edit feature (`PdfTextEditEngine`), for both Bengali and Latin/English text.

## Why this font

- Covers the Bengali Unicode block, so typing Bengali text works instead
  of throwing a font-encoding exception (the previous `PDType1Font.HELVETICA`
  only supported Latin/WinAnsi characters).
- Also covers Latin, so one bundled font serves both languages — no
  font-switching logic needed.
- SIL OFL 1.1 explicitly permits bundling, embedding, and redistributing
  the font with an application, including commercially, without royalty
  — provided `OFL.txt` travels with it, which it does (same folder).

## How it's loaded

`PdfTextEditEngine` reads `assets/fonts/NotoSansBengali-Regular.ttf` via
Android's `AssetManager` and embeds it into the output PDF with
`PDType0Font.load(document, fontBytes, embedSubset = true)` — only the
glyphs actually used in a given PDF are embedded, keeping output file
size down even though the bundled source font covers the full Bengali
block.
