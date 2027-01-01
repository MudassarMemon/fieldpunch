# FieldPunch

An offline-first Android construction punch list and field inspection app built with **Kotlin** and **Jetpack Compose** for superintendents, project managers, and subcontractors walking active jobsites.

- **Application ID:** `com.fieldpunch.app`
- **Version:** 1.3.0 (versionCode 4)
- **SDK:** minSdk 24, targetSdk 37, compileSdk 37

## Features
- **Projects & rosters:** Five-step project creation wizard (name, jobsite details, cover photo, trades, subcontractors), custom cover photos, and reusable trade and subcontractor rosters.
- **Punch list workflow:** Create, edit, search, filter, and group punch items by status, location, trade, subcontractor, or priority. Item numbers are never reused. Long-press to multi-select and bulk update location, priority, status, trades, subcontractors, or due date.
- **History:** Field notes, re-walk photos, status changes, and subcontractor sign-offs are logged with timestamps and the inspector name.
- **Recently Deleted:** Deleted items are kept for 30 days and can be restored from Project Settings. A filter can show deleted items in the list.
- **Photos & markup:** In-app CameraX capture with timestamp, GPS, and compass heading, plus gallery import. The markup editor has Select, Pan, Draw, Shapes (circle, arrow, rectangle, triangle, revision cloud), Text (Hand, Sans, Serif, Mono fonts), and Eraser tools.
- **Offline only:** All data stays on the device in Room and DataStore. No account, no cloud sync, no internet permission, and Android backup is disabled.
- **Export:** Generate a PDF report or CSV file with a file name of your choice, then **Save to Device**, **Share**, or **Open** it directly. No print step.

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Local data:** Room, DataStore Preferences
- **Camera & media:** CameraX, Coil
- **Build:** Gradle (Kotlin DSL), JDK 21

## Wireframes

### 1. Home & Global Settings
The Projects home screen in its empty and populated states, and the app Settings screen for appearance and report branding.

<p align="center"><img src="docs/wireframes/01-home-settings.png" width="900" alt="Home screen empty state, populated project list, and app settings"></p>

### 2. Project Creation Wizard
Creating a project in five steps: project name, jobsite details, cover photo, trades, and subcontractors.

<p align="center"><img src="docs/wireframes/02-project-wizard.png" width="1000" alt="Five steps of the project creation wizard"></p>

### 3. Project Detail & Overlays
The project punch list with multi-select bulk actions, the filter and group sheet, project settings with Recently Deleted, and the export sheet.

<p align="center"><img src="docs/wireframes/03-project-detail-overlays.png" width="1000" alt="Project detail screen with selection mode, filters, project settings, recently deleted, and export"></p>

### 4. Punch Item & Photo Workflow
Capturing photos, filling in punch item details, marking up and previewing photos, and reviewing updates and history, trades, and subcontractors.

<p align="center"><img src="docs/wireframes/04-punch-item-photo-workflow.png" width="1000" alt="Photo capture, punch item details, photo markup, photo preview, history, trades, and subcontractors"></p>

### 5. Exported PDF Report
The first page and later pages of an exported punch list PDF report.

<p align="center"><img src="docs/wireframes/05-exported-pdf-report.png" width="800" alt="First page and subsequent pages of an exported PDF report"></p>

## Building

**Prerequisites:** JDK 21 and the Android SDK (platform 37). Android Studio is optional.

```bash
git clone https://github.com/MudassarMemon/fieldpunch-android.git
cd fieldpunch
./gradlew testDebugUnitTest assembleDebug assembleRelease bundleRelease
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/`
- Release bundle: `app/build/outputs/bundle/release/app-release.aab`

### Release signing (optional)

Without a keystore, `assembleRelease` and `bundleRelease` produce unsigned outputs. To sign, provide an upload keystore and its passwords through environment variables:

| Variable | Purpose |
|---|---|
| `KEYSTORE_PATH` | Path to the upload keystore. Defaults to `my-upload-key.jks` in the repo root. |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Password for the `upload` key alias |

If the keystore file exists, release builds are signed with it. Never commit keystores or passwords; `*.jks` and `*.keystore` are gitignored.

## Demo

<!-- Demo GIFs will be added here. -->

## Play Store launch

Launch drafts, declarations, graphics, and the ordered checklist are in [docs/play-store/launch-checklist.md](docs/play-store/launch-checklist.md).
