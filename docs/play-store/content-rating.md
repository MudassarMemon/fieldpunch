# FieldPunch: content rating and App content declarations

Prepared January 1, 2027. Complete these in **Monitor and improve > Policy and programs > App content**. Check the **Needs attention** tab for any additional declaration Play Console shows, and keep all answers current. [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).

Do these in order: privacy policy, ads, and app access first. Google requires ads, app access, and the privacy policy before you fill out target audience. [Target audience and content](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en).

## Content rating (IARC)

Every app needs an IARC content rating. Unrated apps can be removed, and inaccurate answers can lead to removal. [Content rating requirements](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en); [Content Ratings policy](https://support.google.com/googleplay/android-developer/answer/9898843?hl=en).

| Question | Answer |
| --- | --- |
| Email address | Enter your own developer contact email. IARC uses it for correspondence. |
| Category | **Utility, Productivity, Communication, or Other**, or the closest equivalent shown. **Double-check:** Google's help page doesn't list the category names. |
| Terms | Accept the displayed terms if you agree with them. |

**Double-check:** The exact IARC questionnaire is only visible in Play Console and changes depending on earlier answers. The topics below describe the expected subjects, not verified verbatim questions. Answer each actual question according to what FieldPunch itself provides.

| Topic | Answer | Reason |
| --- | --- | --- |
| Violence, blood, or gore | No | Construction and inspection records; the app provides no violent content. |
| Fear or horror content | No | None. |
| Sexual content or nudity | No | None. |
| Profanity or crude humor | No | None. |
| Drugs, alcohol, or tobacco | No | None. |
| Gambling or simulated gambling | No | None. |
| Discrimination or hateful content | No | None. |
| Users can interact or communicate with each other in the app | No | No accounts, chat, comments from other users, or collaboration service. |
| Users can share content with other users | Depends on wording; see below | A user can manually send a PDF or CSV to another app. |
| App shares the user's current location with other users | No, with the export caveat below | Location is stored on the device for photo stamps. No live location sharing. |
| Users can purchase digital goods | No | No in-app purchases. |
| Unrestricted internet access or web browser | No | No internet permission in the reviewed build. A privacy policy link opens outside the app. |
| AI-generated content | No | None. |
| Promotes or features news content | No | None. |

**Sharing caveat:** FieldPunch lets users create their own photos, notes, and markup, including photos that may have location data, and manually export them through Android. Nothing is published inside FieldPunch or made visible to other FieldPunch users. Google defines regulated user-generated content as content users contribute that is visible or accessible to at least some of the app's users. [User Generated Content policy](https://support.google.com/googleplay/android-developer/answer/9876937?hl=en).

If an IARC question asks only whether users share content **within the app or with the app's other users**, answer **No**. If it asks generally whether the app lets users share content or location with other people, including outside the app, answer truthfully and account for manual exports. **Double-check this wording in Play Console.** Don't answer No to a broadly worded question just to get a particular rating.

Review the calculated ratings on the Summary page before submitting. Different regions can assign different ratings. The content rating is separate from the target audience: the app may receive a rating suitable for general audiences even though its target audience is 18+. Retake the questionnaire after any update that changes the answers. [Content rating requirements](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en).

## Target audience and content

- **Target age:** select **18 and over** only. The app is a professional tool for contractors, superintendents, project managers, inspectors, subcontractors, landlords, property managers, and handymen.
- **Designed for children:** No. Don't select any under-18 group just to make the app available to more people. Adding children would bring the app under the Families policy. [Target audience and content](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en); [Families policies](https://support.google.com/googleplay/android-developer/answer/9893335?hl=en).
- **Further questions**, such as whether the store listing could unintentionally appeal to children: answer **No**, if the final listing remains a professional one. Keep listing text and graphics professional. Google can reassess an app based on its marketing. [Target audience and content](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en); [Families policies](https://support.google.com/googleplay/android-developer/answer/9893335?hl=en).
- **Restrict Minor Access:** optional. If only 18 and over is selected, you can enable this to prevent Google from letting minors find and download the app. FieldPunch contains no adult content, so enabling it isn't necessary. **Double-check** this choice yourself. [Target audience and content](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en).
- Data safety Families badge: don't opt in. [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en).

Even apps not designed for children must follow the other Developer Program Policies and the Developer Distribution Agreement. [Content rating requirements](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en).

## App access / sign-in details

- **Answer:** All functionality is available without special access or sign-in. Don't add login credentials.
- If the console offers a notes field, you can write: "FieldPunch has no accounts. Open the app and create a project, or load the sample project from the empty home screen. Camera permission is needed for in-app photos. Location is optional."
- Google's current help page calls this section **Sign-in details**. It requires access instructions only for functionality restricted by login, membership, location, or other authentication. **Double-check** the exact option label in Play Console. [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).

## Ads

- **Answer: No, my app does not contain ads.**
- This covers display ads, third-party ad SDKs, native ads, and in-app promotion of your own other products. FieldPunch has none. A false declaration can lead to suspension. If you add ads later, change this declaration first. [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).

## Advertising ID

- **Answer if asked: No.** The reviewed manifest doesn't include `com.google.android.gms.permission.AD_ID`, and the app doesn't use advertising IDs.
- Recheck the final merged manifest, because SDKs can add this permission automatically. Google's help page explains the permission but doesn't spell out the current console question, so **double-check** the form text. [Advertising ID](https://support.google.com/googleplay/android-developer/answer/6048248?hl=en).

## Government apps

- **Answer: No.** FieldPunch is an independent app. It isn't provided by or on behalf of a government, and it doesn't claim government affiliation or offer government services.
- Inspectors may use it for their own records, including inspectors who work for public agencies. That doesn't make it a government app. Don't let the listing suggest official certification or government endorsement.
- Every developer must complete the Government apps declaration. [Government information and government apps](https://support.google.com/googleplay/android-developer/answer/9514050?hl=en).

## Financial features

- **Answer: My app doesn't provide any financial features.** No payments, loans, wallets, trading, or financial advice.
- All apps must complete this form, including those with no financial features, and including closed and open testing. [Financial features declaration](https://support.google.com/googleplay/android-developer/answer/13849271?hl=en).

## Health

- **Answer: My app doesn't provide any health features.** FieldPunch records construction and property issues. It doesn't record health data.
- All apps must complete this form, even with no health features. The sample project is named Riverside Medical Office, but it only depicts construction punch items. [Health apps declaration](https://support.google.com/googleplay/android-developer/answer/14738291?hl=en).

## News and magazines

- **Answer: No, if asked.** FieldPunch isn't a news or magazine app and shouldn't be categorized as one.
- Google requires the news declaration for apps in the News and Magazines category, apps describing themselves as news or magazines, and aggregators. If Play Console shows a yes/no question, choose No. If it doesn't, no further action is needed. [News and magazine declaration](https://support.google.com/googleplay/android-developer/answer/16189314?hl=en).

## Permissions: precise location uses the location button on Android 17+

FieldPunch targets API 37. Precise location is used only to stamp photos, which Google lists as location tagging, a one-time use case. The shipped app uses the Android system location button for precise location on Android 17 (API 37) and later. Devices below API 37 keep the earlier optional GPS control and the standard runtime permission prompt.

The release manifest declares:

- `ACCESS_COARSE_LOCATION`, kept for optional approximate photo stamps.
- `ACCESS_FINE_LOCATION` with `android:usesPermissionFlags="onlyForLocationButton"`.
- `USE_LOCATION_BUTTON`, required by the location button implementation.
- `CAMERA`.

Google's policy says: "For apps targeting Android 17 (API level 37) and higher, the Android location button is the required minimum scope method for obtaining precise location for \"transactional\" (one-time) use cases." It lists "Location Tagging: Attaching a location to user-generated content like photos or social posts." It also says: "If your app only requires precise location via the button, you must declare it in your AndroidManifest.xml using the onlyForLocationButton attribute." Compliance is mandatory from **January 27, 2027**. [Foreground location policy](https://support.google.com/googleplay/android-developer/answer/17033915?hl=en).

The Android location button guide says to declare the standard location permissions plus `USE_LOCATION_BUTTON`, and that the `onlyForLocationButton` flag is for an app that uses the location button to access precise location. [Location button guide](https://developer.android.com/guide/topics/permissions/private-alternatives/location-button).

`ACCESS_FINE_LOCATION` is still declared, so Play Console may still show the precise-location declaration. If it does, do not claim that FieldPunch needs ongoing precise location. Say that precise location is optional photo tagging, obtained through the system location button on Android 17 and later, and that the manifest marks `ACCESS_FINE_LOCATION` as `onlyForLocationButton`. **Double-check** the form wording in Play Console.

A jobsite walk can involve many photos. The button grants precise location for the current app session, so confirm on an Android 17 device that later photos in the same session can still be stamped, and that photos still save if location is declined.

Other permission checks:

| Item | Answer |
| --- | --- |
| Background location | Not requested. No background location declaration. [Background location](https://support.google.com/googleplay/android-developer/answer/9799150?hl=en) |
| Foreground services | Not requested. No foreground service declaration. [Foreground services](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en) |
| Photos and videos | System photo picker only; no broad media permissions. [Photo and Video Permissions](https://support.google.com/googleplay/android-developer/answer/14115180?hl=en) |
| SMS, call logs, and other high-risk permissions | Not requested. Google evaluates permissions after the bundle is uploaded; complete any form it then shows. [Declare permissions](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en) |

## Account-level trader status

**Mudassar must decide this himself.** All active developer accounts must declare whether they are a trader or non-trader under EEA and UK law by **February 1, 2027**, wherever their apps are distributed. Declare it under **Manage account > Account details > About you**.

A trader acts for purposes relating to a trade, business, craft, or profession. Intending to earn money from the app, including through future in-app purchases, points toward being a trader. The app being free today doesn't automatically make you a non-trader. Publishing as a trader can make your phone number and address public. Missing the deadline can block app updates or lead to removal. Google says this is your legal responsibility and recommends legal advice if unsure. FieldPunch's original plan includes possible paid features, so review this carefully. [Trader status declaration](https://support.google.com/googleplay/android-developer/answer/17594752?hl=en).

## Privacy policy and Data safety

See `data-safety.md`. Privacy policy URL: https://github.com/MudassarMemon/fieldpunch-android/blob/main/docs/PRIVACY.md. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).

## Other Developer Program Policies to review

Check the broader [Developer Policy Center](https://play.google.com/about/developer-content-policy/) before submitting.

| Policy area | FieldPunch assessment |
| --- | --- |
| Restricted content, child safety, illegal content, malware | The app provides none. Don't change ratings or target audience answers without rechecking. [Developer Policy Center](https://play.google.com/about/developer-content-policy/) |
| Metadata | The drafted listing, icon, and graphics describe the app without rankings or price claims. Screenshots must show the actual app. [Metadata](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en) |
| Intellectual property and impersonation | Confirm you have rights to bundled sample photos, fonts, and logos, and that the FieldPunch name and icon don't infringe someone else's mark. This pack didn't include a trademark search. [Intellectual Property](https://support.google.com/googleplay/android-developer/answer/9888072?hl=en); [Developer Policy Center](https://play.google.com/about/developer-content-policy/) |
| User-generated content | Private local content; manual exports only. Revisit if team collaboration or public sharing is added. [User Generated Content](https://support.google.com/googleplay/android-developer/answer/9876937?hl=en) |
| Functionality | Test the final release for crashes and broken flows. [Functionality, Content, and User Experience](https://support.google.com/googleplay/android-developer/answer/9898783?hl=en) |
| SDKs | Review each SDK's permissions and data practices. [Developer Policy Center](https://play.google.com/about/developer-content-policy/) |
| Export laws and support | Acknowledge US export law compliance when creating the app, and maintain working support contact details. [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en); [Developer Distribution Agreement](https://play.google.com/about/developer-distribution-agreement.html) |

## Terms of use / EULA recommendation

**A custom EULA isn't required to publish on Google Play.** Section 5.3 of the [Developer Distribution Agreement](https://play.google.com/about/developer-distribution-agreement.html) says a developer **may** include a separate EULA, which is solely between the developer and the user and can't override that agreement. Google also requires a privacy policy, but the publishing requirements reviewed here don't require custom terms.

A short custom terms document is still **recommended but optional**, because users create inspection reports that other people may rely on, and because uninstalling deletes all data. Google's User Generated Content policy requires terms and moderation only for content visible to other app users, which FieldPunch doesn't have. [User Generated Content](https://support.google.com/googleplay/android-developer/answer/9876937?hl=en).

If you want this extra protection, review `terms-of-use.md`, ideally with a lawyer, publish it publicly, and link to it from Settings. Google notes that traders can provide a Terms of Service link on the store listing. [Trader status declaration](https://support.google.com/googleplay/android-developer/answer/17594752?hl=en). This is general information, not legal advice.
