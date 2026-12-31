# FieldPunch

An offline-first Android construction punch list and field inspection app built with **Kotlin** and **Jetpack Compose** for superintendents, project managers, and subcontractors walking active jobsites.

## Features
- **Project & Roster Management:** Multi-step project creation wizard, custom cover photos, and reusable trade and subcontractor rosters.
- **Punch List Workflow:** Create, edit, filter, and group punch items by status, location, trade, or priority, with full update history tracking and recently deleted recovery.
- **Photo Capture & Markup:** In-app CameraX photo capture with built-in markup tools and photo preview.
- **Offline-First Storage:** Local persistence using Room and DataStore Preferences—no account or cloud sync required.
- **Exporting:** Generate and share punch list PDF/CSV reports directly from the device.

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Local Data:** Room, DataStore Preferences
- **Camera & Media:** CameraX, Coil
- **Build System:** Gradle (Kotlin DSL)

## Running Locally

**Prerequisites:** [Android Studio](https://developer.android.com/studio)

1. Clone this repository:
   ```bash
   git clone [https://github.com/MudassarMemon/fieldpunch.git](https://github.com/MudassarMemon/fieldpunch.git)
