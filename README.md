# PaperKit PDF Maker

Android app (Kotlin WebView) with a browser-based PDF workspace.

## Build
GitHub Actions builds a debug APK on every push to main. Download it from Actions → latest successful run → Artifacts → PaperKit-debug-apk.

## Included
- Images to PDF (multiple images, A4/A5/original size, fit and quality)
- Merge PDFs
- Extract page ranges
- Basic PDF re-save

## Notes
PDF libraries are loaded from CDN, so internet is required. This first Android build is a debug APK, not a Play Store release-signed package. PDF compression and full page-management controls are not yet implemented in this Android iteration and will be added after renderer testing.
