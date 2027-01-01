# Privacy Policy — FieldPunch

**Effective Date:** January 1, 2027  
**App:** FieldPunch (Android)  
**Developer:** Mudassar Memon  
**Contact:** [https://github.com/MudassarMemon/fieldpunch-android/issues](https://github.com/MudassarMemon/fieldpunch-android/issues)

---

## 1. Overview

FieldPunch is an offline-first construction punch list and field inspection app. Your privacy is built into the app's design:

- **No data collection:** FieldPunch does not collect, transmit, or store any of your personal or project data on external servers.
- **No data sharing or sale:** FieldPunch does not sell or share your data with third parties.
- **No accounts, ads, or analytics:** FieldPunch requires no sign-in and includes no advertising SDKs, analytics trackers, or crash-reporting SDKs.
- **No internet permission:** FieldPunch does not request Android's `INTERNET` permission and cannot transmit data over the network on its own.

---

## 2. Data Accessed and Stored Locally on Your Device

Everything you create or import in FieldPunch stays on your device inside the app's private storage:

- **Camera and photos:** When you take jobsite photos or import photos from your device's gallery, FieldPunch saves compressed copies and any markup you draw in the app's private local storage. For gallery imports, FieldPunch reads the photo's existing EXIF metadata (capture date/time, GPS coordinates, and compass heading, if present) locally on your device.
- **Location (precise or approximate, optional):** Location access is entirely optional and off unless you choose to enable it on the camera screen. If you grant location permission, FieldPunch reads your device's foreground location only while capturing live photos so it can stamp the photo with GPS coordinates. Location is never accessed in the background and never leaves your device unless you choose to export a report containing that photo.
- **Project, punch item, and branding data:** Project names, site addresses, client/GC names, punch items, notes, trade/subcontractor lists, and your optional company name, inspector name, and logo are stored locally in an on-device Room (SQLite) database and DataStore preferences.
- **User-initiated exports:** PDF and CSV reports are generated locally on your device. They leave the app only when you explicitly choose **Save to Device**, **Share**, or **Open**, at which point Android's system file picker or share sheet hands the exported file to the destination you choose.

---

## 3. Android Permissions

FieldPunch requests only the minimum runtime permissions needed for optional capture features:

- **Camera (`CAMERA`):** Used to capture live jobsite photos for punch items and re-walk updates. Optional — you can skip the camera or import existing photos using the system photo picker.
- **Location (`ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION`):** Optional. Location is requested only if you choose to add GPS to photo stamps on the camera screen. On Android 17 (API 37) and later, precise location is requested through the Android system location button and lasts for the current app session. On earlier Android versions, tapping the GPS control shows a short explanation and then the standard permission prompt, where you may allow precise location, approximate location, or deny location. Approximate location can still be used for photo stamps when precise location is not granted. Photos still capture and save normally without location.
- **Location button (`USE_LOCATION_BUTTON`):** Declared so Android can show the system location button on Android 17 and later. It does not give FieldPunch ongoing location access by itself.

FieldPunch does **not** declare or use the `INTERNET` permission, background location permissions, contacts, microphone, or phone-state permissions.

---

## 4. Third-Party Services and SDKs

FieldPunch does not use any third-party cloud services, advertising networks, analytics libraries, or external APIs.

- **Android system components:** The system photo picker, file picker (Storage Access Framework), and share sheet are part of the Android operating system. Any app or service you choose to send an exported PDF or CSV to is governed by that app's own privacy policy.
- **Bundled fonts:** App fonts (Plus Jakarta Sans and JetBrains Mono) are bundled locally inside the app and are not downloaded from the internet.

---

## 5. Data Retention, Backups, and Deletion

- **Retention:** FieldPunch stores your data solely on your device for as long as you keep it.
- **Recently Deleted:** Soft-deleted punch items remain in **Recently Deleted** for up to 30 days so you can restore them, after which they are automatically removed from the local database and local photo storage. You can also permanently delete individual items, photos, or entire projects at any time inside the app.
- **Backups disabled:** Android cloud backup and device-to-device data extraction are disabled (`allowBackup="false"` with full exclusion rules) so your jobsite data is not automatically uploaded or copied off your device.
- **Deleting all data:** Uninstalling FieldPunch or clearing its app storage in Android Settings permanently deletes all local projects, punch items, photos, and settings. Export any PDF or CSV reports you want to keep before uninstalling.

---

## 6. Security Practices

- All projects, photos, and settings are stored inside Android's private application sandbox, which isolates them from other apps on the device.
- Because FieldPunch has no `INTERNET` permission and no remote backend, it cannot transmit your data over any network.
- When you share or open an exported report, FieldPunch grants temporary, read-only access to that specific file through Android's `FileProvider`.
- Protecting your device (such as using a screen lock and device encryption) and safeguarding any reports you export outside the app remain your responsibility.

---

## 7. Regional Privacy Rights

Because FieldPunch does not collect, receive, or store your data on any server, all data remains exclusively on your device under your direct control.

- **European Economic Area and United Kingdom (GDPR / UK GDPR):** Because the developer does not collect or process your personal data off-device, you can exercise access, correction, portability, and deletion directly inside FieldPunch at any time by viewing or editing your items, exporting PDF/CSV reports, deleting items or projects, or uninstalling the app.
- **California (CCPA / CPRA):** FieldPunch does not collect personal information from users, does not sell personal information, and does not share personal information for cross-context behavioral advertising. Because all data remains on your device, you directly control access to and deletion of your data.
- **Children's Privacy (COPPA):** FieldPunch is a construction and property-management tool intended for adults and is not directed at children under 13 (or the applicable age of digital consent in your jurisdiction). We do not knowingly collect personal information from children.

*(This policy describes FieldPunch's actual data practices in plain language and does not constitute a formal legal certification.)*

---

## 8. Changes to This Policy

If FieldPunch's data practices change in a future release, we will update this policy with a new effective date both at the public URL and inside the app's Settings screen.

---

## 9. Contact

If you have questions or privacy inquiries about FieldPunch, please open an issue on GitHub:  
[https://github.com/MudassarMemon/fieldpunch-android/issues](https://github.com/MudassarMemon/fieldpunch-android/issues)
