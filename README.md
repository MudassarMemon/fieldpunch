# FieldPunch

Offline-first Android app for construction punch lists and jobsite photo PDF reports, with a photo-first field workflow.

FieldPunch keeps every project, punch item, photo, and export on the device. There is no account, cloud sync, backend, analytics SDK, or watermark.

## Requirements

- JDK 17 or newer (JDK 21 recommended)
- Android SDK Platform 36 and Build-Tools 36.0.0
- `minSdk` 26, `targetSdk` / `compileSdk` 36

Set `sdk.dir` in `local.properties`, or export `ANDROID_HOME`.

## Build and test

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew bundleRelease
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`  
Release APK (unsigned): `app/build/outputs/apk/release/app-release-unsigned.apk`  
Play AAB (unsigned): `app/build/outputs/bundle/release/app-release.aab`

## Architecture

| Package | Responsibility |
| --- | --- |
| `data/db` | Room entities, DAOs, and the SQLite database |
| `data/files` | App-private photo import, EXIF rotation, resize, and orphan cleanup |
| `data/repo` | Project, punch item, photo, and branding repositories |
| `data/sample` | Sample jobsite seeder and generated local photos |
| `export/pdf` | Multi-page `PdfDocument` report with measured item cards |
| `export/csv` | RFC 4180 CSV export |
| `ui/screens` | Compose screens for projects, punch items, photos, export, and settings |
| `ui/theme` | Material 3 jobsite theme |

Photos are stored in `filesDir/projects/<projectId>/photos/` and are never written to the public camera roll. Exports are written to `filesDir/exports/` and can be shared with the Android share sheet or saved through the Storage Access Framework.

## First-run check

1. Open the app and tap **Load Sample Jobsite Project**.
2. Inside a project, tap **+** to capture photos first, optionally mark them up, then Save Draft or fill details.
3. Use **Quick Photo Walk** to queue uncategorized photos, then convert or attach them.
4. Assign multiple trades and subcontractors, cross off one sub, and add a re-walk note.
5. Export a PDF and CSV, then Share or Save to Device.
6. Set company name, inspector, and logo in Settings and export the PDF again.
