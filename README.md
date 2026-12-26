# PaperKit PDF Maker

A lightweight Android PDF utility app built with Kotlin and a WebView-based workspace.

## Features

- **Images to PDF** — convert multiple JPEG, PNG and WebP images; choose A4, A5 or original image dimensions; fit or fill the page; select image quality.
- **Merge PDFs** — combine multiple PDF files in selection order.
- **Extract pages** — export selected pages or ranges, such as `1-3,5,8-10`.
- **Compress PDF** — rasterize every page to JPEG at a selected quality/resolution to reduce size.
- **Organize pages** — reorder pages with a sequence such as `3,1,2`, omit pages by leaving them out of the sequence, and rotate all output pages.

## Build

GitHub Actions builds a debug APK on every push to `main`.

1. Open the repository's **Actions** tab.
2. Open the latest successful **Build PaperKit APK** run.
3. Download the `PaperKit-debug-apk` artifact and extract `app-debug.apk`.

Local build command: `gradle assembleDebug` (JDK 17, Android SDK, Gradle 8.9).

## Important notes

- PDF libraries (PDF-Lib and PDF.js) are loaded from CDNs, so an internet connection is required for PDF operations.
- Compression keeps every page but converts it to an image. This can remove selectable text, links, form fields, and some accessibility information. The reduced size depends on the source PDF and chosen quality; a specific target size cannot be guaranteed.
- This is a debug APK signed with the Android debug key. It is suitable for direct testing, not a Play Store release.
- The APK has been built successfully by GitHub Actions. A physical-device installation and runtime feature smoke test have not yet been performed.
