# FieldPunch: Google Play Data safety answers

Prepared January 1, 2027. These answers reflect the FieldPunch code reviewed for this launch pack. Another round of app fixes is in progress, so recheck the final release build before submitting. Google holds the developer responsible for accurate answers and requires them to match the privacy policy. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en); [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).

**Summary: FieldPunch does not collect user data and does not share user data under Google Play's definitions. Do not describe the app as never accessing data.** It accesses the camera, selected photos, and optional location, and it stores projects and names on the device. The privacy policy must disclose all of that local access even though it isn't declared as collection. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).

Complete the form in **Monitor and improve > Policy and programs > App content > Data safety**. Every app must complete it, including apps that collect nothing, and every app must link to a privacy policy. It is required for closed, open, and production tracks. Apps that are only on internal testing are exempt, but complete the form before starting the closed test. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en).

## Privacy policy

Enter: https://github.com/MudassarMemon/fieldpunch-android/blob/main/docs/PRIVACY.md

This URL returned a 404 when checked on January 1, 2027. That is expected if the file hasn't been pushed yet, but it must open publicly before you submit it.

The policy must be on an active, public, non-geofenced web page, not a PDF, and must not be editable by the public. It must also be linked or shown inside the app. It must name the app or the developer entity, give a developer and privacy contact or a way to submit inquiries, list the personal and sensitive data accessed, name any parties receiving it, and explain security, retention, and deletion. Label it clearly as a privacy policy. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en); [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).

**Double-check:** Open the GitHub URL in a private browser window. If the repository is private, the policy needs another public host. Use the same developer identity in the policy and on the store listing. You can use the GitHub Issues page as the privacy contact mechanism, and warn users not to post confidential details in public issues.

## Form answers

| Step or question | Answer | Reason and source |
| --- | --- | --- |
| Overview | Read it and select **Next**. | [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Does your app collect or share any of the required user data types? | **No** | Collection means transmitting data off the user's device, including by libraries. Data accessed and processed only on the device doesn't need to be disclosed. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Collection | **No** | Projects, photos, markup, names, settings, and location stamps are stored locally. The app has no internet permission. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Sharing | **No** | Exports and shares happen only when the user chooses to save, share, or open a specific file. See below. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Is all user data collected by your app encrypted in transit? | **Not applicable** | This follow-up appears if you answer Yes to the collection question. FieldPunch transmits no data. **Double-check:** If Play Console still asks, don't claim that the app encrypts transfers. Recheck the first answer and the form wording. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Do you provide a way for users to request that their data is deleted? | **Not applicable to collected data; deletion is available on the device** | Also a follow-up to answering Yes. The developer holds no user data and can't delete anything remotely. **Double-check:** If the form still asks, don't select an answer that implies a developer-run deletion service without reading the exact wording. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Account creation | If asked: **no accounts / no sign-in** | FieldPunch has no user accounts. The web and in-app account deletion requirements apply to apps that allow account creation. Leave any account deletion URL empty unless the console requires one. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en) |
| Data types and per-type usage, handling, and purpose | **None selected** | These sections apply only when the app collects or shares data. See the inventory below. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Ephemeral processing | **Not applicable** | Nothing is transmitted, so there is no ephemeral server processing to declare. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Independent security review | **Leave off** | Optional, paid review. None has been done for FieldPunch. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Families policy badge | **Leave off** | The app is for adults only. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Unified Payments Interface badge | **Leave off** | The app has no payments. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |
| Store listing preview | Review, then **Save as draft** or **Submit** | The preview should show that no data is collected or shared. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) |

## User-initiated exports

When the user wants a copy, they generate a PDF or CSV. They then choose **Save to Device**, which uses Android's document picker, **Share**, which opens the Android share sheet, or **Open**, which sends the file to another app.

Google normally treats transferring data to another app on the same device as sharing. It excludes transfers based on a **specific user-initiated action where the user reasonably expects the data to be shared**. FieldPunch's exports fit that exception. The same applies to an export the user saves into a cloud storage provider through Android's picker. FieldPunch doesn't receive a copy. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en).

Exports can contain photos, project addresses, GPS coordinates, compass headings, inspector names, and subcontractor details. The privacy policy should say this, and users should review files before sending them. Recipient apps and storage providers handle those files under their own policies. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).

If a future version automatically uploads, syncs, or sends reports, this exception may no longer apply. Update the form first. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en).

## Inventory of data handled on the device

| Data type | What FieldPunch does | Declare as collected or shared? |
| --- | --- | --- |
| Precise location | Optional GPS coordinates are attached to camera photos. Imported photos can retain the location stored in their own metadata. | No. Local processing only. |
| Approximate location | Optional coarse location permission; stored and used on the device. | No. |
| Photos | In-app camera captures, gallery imports, cover photos, and company logos are stored locally. | No. |
| Personal info: name and other user-entered details | Company name, inspector name, subcontractors, and project addresses are entered by the user and stored locally. | No. |
| Files and docs | PDF and CSV reports are generated locally and exported only by user action. | No. |
| Other app or file data: notes and history | Punch items, markup, field notes, sign-offs, and re-walk history are stored locally. | No. |
| Messages, contacts, calendar, financial info, health, audio, app activity, browsing, app info and performance, device or other IDs | No app feature collects these. There are no ads, analytics, or crash-reporting services integrated. | No. |

Sources: [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en); [Photo and Video Permissions policy](https://support.google.com/googleplay/android-developer/answer/14115180?hl=en). Gallery photos and logos are chosen through Android's photo picker. The app doesn't request broad photo or storage permissions.

## Permissions and SDKs

The main manifest declares:

- `CAMERA`: taking photos.
- `ACCESS_COARSE_LOCATION`: optional approximate photo location stamps.
- `ACCESS_FINE_LOCATION` with `android:usesPermissionFlags="onlyForLocationButton"`: precise location for optional photo stamps, obtained through the system location button on Android 17 and later.
- `USE_LOCATION_BUTTON`: required to render the system location button.
- No `INTERNET`, background location, advertising ID, or broad media permissions.
- `android:allowBackup="false"`: Android backup is disabled.

The release manifest built for this launch pack contains those app permissions plus the AndroidX internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. Declaring a permission alone doesn't make data collected. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en); [Advertising ID](https://support.google.com/googleplay/android-developer/answer/6048248?hl=en).

**Location libraries.** FieldPunch no longer depends on `play-services-location`. Location reads use AndroidX `LocationManagerCompat` and the platform `LocationManager`. On Android 17 and later, the capture screen uses the Jetpack location button library `androidx.core.locationbutton:locationbutton-compose:1.0.0-alpha01` to show the system location button. These libraries run on the device. They do not add an `INTERNET` permission. Developers are still responsible for SDKs. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en); [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en). Inspect the merged manifest of the uploaded bundle before submitting.

## Privacy and permission requirements beyond the form

- Google treats camera data, photos, and device location as personal and sensitive user data. Limit access to expected app functions and request runtime permissions before access. Don't sell user data. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).
- A prominent in-app disclosure and affirmative consent are required when access wouldn't be within the user's reasonable expectation. Photo timestamps and optional location stamps are explained by the camera workflow. Camera permission is requested separately from location. Before location is requested, the camera screen shows: "Adds GPS to photo stamps. Stays on this device." On Android 17 and later, that text appears beside the system location button. On earlier versions, it appears in the GPS explanation dialog before the runtime prompt. **Double-check** this on the device you test. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).
- Apps targeting Android 17 (API 37), like FieldPunch, must use the Android location button for one-time precise location, which Google illustrates with tagging photos. FieldPunch now uses that button on Android 17 and later, declares `ACCESS_FINE_LOCATION` with `onlyForLocationButton`, and keeps the earlier runtime prompt on older Android versions. `ACCESS_FINE_LOCATION` is still declared, so Play Console may still show a precise-location declaration. If it does, describe the location button rather than ongoing precise access. Compliance is mandatory from **January 27, 2027**. See `content-rating.md`. [Foreground location and the location button](https://support.google.com/googleplay/android-developer/answer/17033915?hl=en).
- The developer remains responsible for privacy laws in each country where the app is distributed. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).

## Deletion and retention

- Delete individual punch items in the app. They stay in **Recently Deleted** for 30 days, where they can be restored or permanently deleted.
- Delete an entire project from Project Settings.
- Clear the app's storage in Android settings, or uninstall FieldPunch, to remove all local data.
- Android backup is disabled, and there is no cloud copy. **Uninstalling or clearing storage permanently deletes local projects.**
- Files the user saved elsewhere or shared with others remain in those locations. Users must delete those copies themselves.
- Support questions posted to GitHub Issues are separate from the app and are governed by GitHub's practices. Those posts are public if the repository is public. Mention this support channel in the privacy policy if you want to be thorough.

Put this retention and deletion information in the privacy policy. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).

## Keep the form current

The form covers every version of the app currently distributed on Google Play. Update both the form and the privacy policy before releasing any change that adds sync, accounts, ads, analytics, crash reporting, backup, or automatic sharing. [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en); [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).
