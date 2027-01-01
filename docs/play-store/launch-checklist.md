# FieldPunch: launch checklist

Ordered actions for Mudassar. Google requirements were checked on January 1, 2027. **[Prepared]** means this pack contains the draft or asset; you still need to review it and enter it yourself. Nothing in this pack has been submitted, published, or paid for.

Items marked **Double-check** need your judgment or a check in Play Console, because the exact console wording or the final build may differ.

## 1. Finish and publish the app code and privacy policy

- [ ] Review and merge the pending app fixes, and run the release build and tests on the final version. Apps must be stable and functional. [Functionality](https://support.google.com/googleplay/android-developer/answer/9898783?hl=en).
- [ ] Precise-location policy: the app now uses the Android system location button for precise photo location on Android 17 (API 37) and later, declares `ACCESS_FINE_LOCATION` with `onlyForLocationButton`, and keeps `ACCESS_COARSE_LOCATION`. Older Android versions keep the previous optional GPS runtime prompt. Device-test both paths before upload. If Play Console still shows a precise-location declaration because `ACCESS_FINE_LOCATION` is declared, describe the location button rather than ongoing precise access. Mandatory from January 27, 2027. See `content-rating.md`. [Foreground location policy](https://support.google.com/googleplay/android-developer/answer/17033915?hl=en).
- [ ] Inspect the final release's merged manifest: `CAMERA`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` with `onlyForLocationButton`, and `USE_LOCATION_BUTTON`, plus the internal signature permission. Confirm there is no internet, advertising ID, background location, or broad media access, and that backup is disabled. [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en); [Declare permissions](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en).
- [ ] Push `docs/PRIVACY.md` to `main` on GitHub and open https://github.com/MudassarMemon/fieldpunch-android/blob/main/docs/PRIVACY.md in a private browser window. It returned 404 on January 1, 2027. **Double-check** that the repository or another host makes it public.
- [ ] Check that the privacy policy names FieldPunch or the listing's developer, gives a privacy contact, describes local camera, photo, and location access, manual exports, security, retention, and deletion, and is linked inside the app. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en); [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).
- [ ] Confirm you have rights to bundled photos, fonts, and logos, and check that the FieldPunch name doesn't conflict with another trademark. [Intellectual Property](https://support.google.com/googleplay/android-developer/answer/9888072?hl=en).
- [ ] Optional: review `terms-of-use.md` with a lawyer and publish it. A custom EULA is optional. **[Prepared]** [Developer Distribution Agreement](https://play.google.com/about/developer-distribution-agreement.html).

## 2. Create the developer account

- [ ] Decide between a **personal** and an **organization** account. Personal is intended for personal use, including semi-professional developers. Organization is for business use. If you publish through Memelope LLC, **double-check** which type fits. An organization needs a free D-U-N-S number, which can take up to 30 days. [Choose a developer account type](https://support.google.com/googleplay/android-developer/answer/13634885?hl=en); [Contact information requirements](https://support.google.com/googleplay/android-developer/answer/10840893?hl=en); [Required account information](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en).
- [ ] Use a Google account you control, and turn on 2-Step Verification. You must be at least 18. [Get started](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en); [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en).
- [ ] Choose your **public developer email** now. Use a dedicated address if you don't want your personal email public. A required support email can't be replaced by GitHub Issues. [Required account information](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en); [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).
- [ ] Sign up at [Play Console](https://play.google.com/console), accept the Developer Distribution Agreement, and pay the **US$25 one-time registration fee** yourself. Prepaid cards aren't accepted. [Get started](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en).
- [ ] Link a Google payments profile and provide the required details. For a personal account: developer name, legal name and address, contact email and phone for Google, public developer email, and trader status. An organization also needs its organization details and a public developer phone number. [Required account information](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en).
- [ ] Verify your contact email, contact phone, and public developer email with the one-time codes. Keep these details working for as long as you have the account. [Required account information](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en); [Contact information requirements](https://support.google.com/googleplay/android-developer/answer/10840893?hl=en).
- [ ] **Double-check what becomes public:** for a personal account, Google displays your legal name, country, and developer email. Google may display more in certain regions or if you monetize. The email and phone you give Google for contacting you aren't shown to users. [Required account information](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en); [Identity verification](https://support.google.com/googleplay/android-developer/answer/10841920?hl=en).
- [ ] Complete identity verification with an official government ID. All documents must exactly match your payments profile. Google may also require a credit card in your legal name, and invalid information doesn't qualify for a refund of the registration fee. [Identity verification](https://support.google.com/googleplay/android-developer/answer/10841920?hl=en); [Get started](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en).
- [ ] For a personal account, verify access to a real Android device, such as your S26 Ultra, using the Play Console mobile app. [Device verification](https://support.google.com/googleplay/android-developer/answer/14316361?hl=en).
- [ ] Declare **trader or non-trader** status yourself, by **February 1, 2027**. **Double-check:** being free doesn't automatically make you a non-trader, and trader status can expose contact details. See `content-rating.md`. [Trader status](https://support.google.com/googleplay/android-developer/answer/17594752?hl=en).
- [ ] Complete any other verification or package registration prompt shown in Play Console. **Double-check** the console for account-specific notices.

## 3. Create the upload key

- [ ] Generate the upload keystore on your Mac with alias `upload`, outside the repository. **[Prepared: instructions]** in `signing-and-upload.md`. [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en).
- [ ] Back up the keystore in two secure places and save its passwords in your password manager. [Sign your app](https://developer.android.com/studio/publish/app-signing).

## 4. Create the app and enroll in signing

- [ ] Create the app: FieldPunch, package `com.fieldpunch.app`, English (US), App, **Free**. The package name is permanent. [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).
- [ ] Add your support email, acknowledge Developer Program Policies and US export laws, and accept the Play App Signing Terms of Service if you agree. [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).
- [ ] Keep the default Google-generated app signing key for Play App Signing. [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en).
- [ ] Build and verify the signed AAB with `./gradlew bundleRelease`. **[Prepared: instructions]** in `signing-and-upload.md`.

## 5. Store listing, graphics, and screenshots

- [ ] Paste the app name, one short description, and the full description from `store-listing.md`. **[Prepared]** [Metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842?hl=en).
- [ ] Set the category to **Productivity** and choose up to five tags. **[Prepared]** [Category and tags](https://support.google.com/googleplay/android-developer/answer/9859673?hl=en).
- [ ] In Store settings, add the required public support email and, optionally, https://github.com/MudassarMemon/fieldpunch-android as the website. [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).
- [ ] Upload `graphics/fieldpunch-icon-512.png` and `graphics/fieldpunch-feature-1024x500.png`, with alt text. **[Prepared]** [Preview assets](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en); [Icon design specifications](https://developer.android.com/google-play/resources/icon-design-specifications).
- [ ] Take, resize, and upload the phone screenshots from `screenshots-plan.md`. Check them for real locations or confidential jobsite details. **[Prepared: plan only]** [Preview assets](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en).
- [ ] Choose distribution countries for closed testing and, later, production. [Country distribution](https://support.google.com/googleplay/android-developer/answer/7550024?hl=en).

## 6. App content declarations

Fill these under **Monitor and improve > Policy and programs > App content**, and check both the Needs attention tab and the Dashboard. [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en); [Set up your app](https://support.google.com/googleplay/android-developer/answer/9859454?hl=en).

- [ ] Privacy policy URL. **[Prepared]** [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en).
- [ ] Ads: **No**. **[Prepared]** [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).
- [ ] App access / Sign-in details: **no login needed**. **[Prepared]** [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en).
- [ ] Target audience: **18 and over** only; not designed for children. **[Prepared]** [Target audience](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en); [Families policies](https://support.google.com/googleplay/android-developer/answer/9893335?hl=en).
- [ ] Content rating questionnaire. **Double-check** the questions about sharing content and location. **[Prepared]** [Content ratings](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en).
- [ ] Data safety: **does not collect; does not share**. **Double-check** the final build. The app no longer depends on `play-services-location`. **[Prepared]** [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en).
- [ ] Government apps: **No**. **[Prepared]** [Government apps](https://support.google.com/googleplay/android-developer/answer/9514050?hl=en).
- [ ] Financial features: **none**. **[Prepared]** [Financial features](https://support.google.com/googleplay/android-developer/answer/13849271?hl=en).
- [ ] Health: **none**. **[Prepared]** [Health apps](https://support.google.com/googleplay/android-developer/answer/14738291?hl=en).
- [ ] News: **No**, if asked. **[Prepared]** [News declaration](https://support.google.com/googleplay/android-developer/answer/16189314?hl=en).
- [ ] Advertising ID: **No**, if asked. **[Prepared]** [Advertising ID](https://support.google.com/googleplay/android-developer/answer/6048248?hl=en).
- [ ] Precise location declaration, if Play Console still asks because `ACCESS_FINE_LOCATION` is declared, plus any other permission declaration shown after upload. Explain that precise location is optional photo tagging through the system location button on Android 17 and later. **[Prepared: guidance]** [Foreground location policy](https://support.google.com/googleplay/android-developer/answer/17033915?hl=en); [Declare permissions](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en).
- [ ] Review the remaining [Developer Program Policies](https://play.google.com/about/developer-content-policy/) summary in `content-rating.md`. **[Prepared]**

You can start internal testing before completing app setup. Closed testing requires app setup to be complete. [Testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).

## 7. Internal testing

- [ ] Export anything you want to keep from your current debug app. Uninstall it before installing the Play version. **Uninstalling deletes local data permanently**, and PDF/CSV exports can't be imported back. [Sign your app](https://developer.android.com/studio/publish/app-signing).
- [ ] Create an internal test, add yourself and a few testers, upload the signed AAB, and roll it out. **[Prepared: instructions]** [Testing tracks](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en); [Prepare and roll out a release](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en).
- [ ] Install from Google Play and test the main flows offline, including exports.
- [ ] Review the pre-launch report and fix crashes or failures. [Pre-launch reports](https://support.google.com/googleplay/android-developer/answer/9842757?hl=en).

## 8. Closed testing with at least 12 testers

- [ ] Recruit at least 12 testers, preferably a few more, ideally people who do construction, inspections, or property work. [Testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).
- [ ] Start the closed test and send the opt-in link. Testers currently in the internal test must leave it before joining the closed test. [Testing tracks](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en).
- [ ] Keep at least **12 testers opted in continuously for 14 days**. Required for personal accounts created after November 13, 2023. [Testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).
- [ ] Record feedback and fixes. Increase `versionCode` for every new upload. [Testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en); [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).

## 9. Production

- [ ] On the Dashboard, click **Apply for production** and answer using your actual testing results. **[Prepared: guidance]** [Testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).
- [ ] Wait for Google's approval. Review usually takes seven days or less. [Testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).
- [ ] Choose production countries, create the production release, and publish when you're ready. [Prepare and roll out a release](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en); [Country distribution](https://support.google.com/googleplay/android-developer/answer/7550024?hl=en).
- [ ] Open the public listing and confirm the privacy policy link and Data safety information are correct.

## 10. After launch

- [ ] Monitor reviews, support requests, crashes, and Play Console policy notices. You're responsible for supporting the app. [Developer Distribution Agreement](https://play.google.com/about/developer-distribution-agreement.html).
- [ ] Update Data safety, the privacy policy, and other declarations before adding accounts, sync, ads, analytics, backup, or payments. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en); [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en).
- [ ] Keep contact information and trader status current, and meet future target API requirements. [Required account information](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en); [Trader status](https://support.google.com/googleplay/android-developer/answer/17594752?hl=en); [Target API level](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en).
