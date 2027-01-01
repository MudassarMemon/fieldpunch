# FieldPunch: signing and uploading from your Mac

Use **zsh**, the default Terminal shell on current Macs. Create the key yourself. Never paste passwords or keystore contents into chat, and never commit them to Git.

## 1. Check the project and version

Open the local folder that is linked to https://github.com/MudassarMemon/fieldpunch-android. You previously referred to `~/Documents/GitHub/fieldpunch`, and earlier changes were also delivered to `~/Documents/GitHub/fieldpunch-android`.

```bash
cd ~/Documents/GitHub/fieldpunch   # or ~/Documents/GitHub/fieldpunch-android
git remote -v
git status
git pull --ff-only
```

If you have local commits that aren't on GitHub yet, keep them and push them when ready. Make sure the release fixes and privacy policy are included.

Confirm in `app/build.gradle.kts`:

| Setting | Expected value |
| --- | --- |
| `applicationId` | `com.fieldpunch.app` |
| `versionName` / `versionCode` | 1.3.0 / 4, unless a later change bumped them |
| `targetSdk` | 37 |

Package names are permanent once used on Google Play. Increase `versionCode` for every subsequent upload. The first upload can use 4 if you haven't uploaded any build yet. [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).

Since August 31, 2026, new apps must target API 36 or higher, so target 37 meets that requirement. [Target API level requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en).

Before uploading, resolve the precise-location requirement described in `content-rating.md`. [Foreground location policy](https://support.google.com/googleplay/android-developer/answer/17033915?hl=en).

## 2. Install or locate JDK 21

```bash
/usr/libexec/java_home -V
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export PATH="$JAVA_HOME/bin:$PATH"
keytool -help >/dev/null && echo "keytool is available"
```

If Java 21 isn't installed, install a JDK 21 distribution, or use the JDK included with Android Studio by setting `JAVA_HOME` to `/Applications/Android Studio.app/Contents/jbr/Contents/Home`, after checking its version. The Android SDK for platform 37 is also required. If the build can't find the SDK, set `ANDROID_HOME` to your SDK folder, commonly `~/Library/Android/sdk`, or create a local `local.properties` file containing `sdk.dir=/Users/YOUR_MAC_USER/Library/Android/sdk`. Don't commit `local.properties`.

## 3. Generate the upload keystore

Store it outside the repository, in `~/Keystores/FieldPunch/`.

The build reads exactly these settings from `app/build.gradle.kts`:

| Build setting | Value |
| --- | --- |
| `KEYSTORE_PATH` | Full path to the keystore |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Password for the key |
| Key alias (hardcoded) | `upload` |

```bash
mkdir -p "$HOME/Keystores/FieldPunch"
chmod 700 "$HOME/Keystores/FieldPunch"

if [ -e "$HOME/Keystores/FieldPunch/fieldpunch-upload.jks" ]; then
  echo "A keystore already exists here. Use that one; don't overwrite it."
else
  keytool -genkeypair -v \
    -storetype JKS \
    -keystore "$HOME/Keystores/FieldPunch/fieldpunch-upload.jks" \
    -alias upload \
    -keyalg RSA -keysize 4096 \
    -sigalg SHA256withRSA \
    -validity 10000
  chmod 600 "$HOME/Keystores/FieldPunch/fieldpunch-upload.jks"
fi
```

keytool prompts for the passwords and for certificate details. Use strong passwords and save them immediately in your password manager. When it asks for the key password, pressing Enter uses the same password as the keystore, which is the simplest option. The certificate name is visible in the public certificate, so you can use your developer or business name.

Google requires an RSA upload key of at least 2048 bits. Android's guidance recommends a validity of at least 25 years, and Google Play requires validity beyond October 22, 2033. Ten thousand days is about 27 years. [Use Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en); [Sign your app](https://developer.android.com/studio/publish/app-signing).

Check the key:

```bash
keytool -list -v -keystore "$HOME/Keystores/FieldPunch/fieldpunch-upload.jks" -alias upload
```

## 4. Back up the keystore

- Make at least two backups, for example an encrypted external drive and a reputable encrypted cloud backup. Store the passwords separately in your password manager, and make sure the password manager itself can be recovered.
- Compare a backup with the original using `shasum -a 256`. Both files should produce the same hash.
- Don't put the keystore in the Git repository. `*.jks` and `*.keystore` are gitignored, but that's only a backup precaution.
- Keep your Google account protected with 2-Step Verification.

[Sign your app](https://developer.android.com/studio/publish/app-signing); [Use Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en).

If you lose the upload key or it's compromised, Google can reset it because Google holds the app signing key. Create a new key, export its public certificate, and use **Request upload key reset** on the Play app signing page. [Use Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en).

## 5. Build the signed AAB

From the repository root:

```bash
export KEYSTORE_PATH="$HOME/Keystores/FieldPunch/fieldpunch-upload.jks"
trap 'stty echo' EXIT INT TERM
printf 'Keystore password: '
stty -echo; IFS= read -r STORE_PASSWORD; stty echo; echo
printf 'Key password (press Enter if same as keystore): '
stty -echo; IFS= read -r KEY_PASSWORD; stty echo; echo
trap - EXIT INT TERM
if [ -z "$KEY_PASSWORD" ]; then KEY_PASSWORD="$STORE_PASSWORD"; fi
export STORE_PASSWORD KEY_PASSWORD

test -f "$KEYSTORE_PATH" && ./gradlew testDebugUnitTest bundleRelease
```

The passwords aren't echoed and aren't written into shell history. The bundle is created at:

`app/build/outputs/bundle/release/app-release.aab`

Release builds enable R8 minification and resource shrinking. On January 1, 2027, the unsigned release APK built on the verification machine was 6,193,249 bytes (5.91 MiB), and the release AAB was 10,110,515 bytes (9.64 MiB). A signed upload can differ slightly. Package name is `com.fieldpunch.app`, versionName 1.3.0, versionCode 4. PDF and CSV export leave deleted punch items out unless you turn on the export option to include them.

If `KEYSTORE_PATH` points to a missing file, the current build produces an **unsigned** bundle instead of stopping. That's why the command checks that the file exists. Verify the signature:

```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab | tail -n 30
```

Look for `jar verified.` and your certificate. Warnings about a self-signed certificate or missing timestamp are normal for an upload key. If it says the jar is unsigned, don't upload it.

Then clear the passwords from the terminal session:

```bash
./gradlew --stop
unset STORE_PASSWORD KEY_PASSWORD KEYSTORE_PATH
```

Repeat the password prompts in each new terminal session. Don't save passwords in `.zshrc`, Gradle files, or Git.

## 6. Create the app in Play Console

Finish developer account registration and verification first; see `launch-checklist.md`.

1. Open [Play Console](https://play.google.com/console) and click **Create app**.
2. App name: **FieldPunch: Offline Punch List**, or **FieldPunch**.
3. Package name: `com.fieldpunch.app`.
4. Default language: English (United States).
5. Type: **App**.
6. Free or paid: **Free**. Once offered for free, the app can't later become a paid download. [Set up your app's prices](https://support.google.com/googleplay/android-developer/answer/6334373?hl=en).
7. Enter your support email address yourself.
8. Acknowledge the Developer Program Policies and US export laws declarations, and accept the Play App Signing Terms of Service if you agree.
9. Click **Create app**.

Source: [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en).

## 7. Enroll in Play App Signing

New apps are automatically enrolled in Play App Signing with Google-generated keys. Under the current default, Google creates signing keys for both newer and older Android versions.

1. On the first release, keep the default Google-generated app signing key.
2. Upload the AAB signed with your upload key. Google uses the upload key to verify that the upload came from you, then signs the APKs delivered to users with its app signing key.
3. Confirm the setup on the Play app signing page, listed by Google as **Protected with Play > Play Store distribution > Go to Play app signing**, or **Protected with Play > Play Store protection > Manage Play app signing**. Menu labels may differ slightly.

[Use Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en); [Prepare and roll out a release](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en).

## 8. Switch from your debug build

**The Play-signed app won't install over your debug build**, because the signatures are different. The same applies to a locally built release signed only with your upload key.

Before uninstalling, use **Save to Device** to export PDF and CSV files for every project you want to keep. These exports are records only; FieldPunch has no restore feature. Android backup is off, so **uninstalling permanently deletes the app's local data**.

The older AI Studio build with package `com.aistudio.fieldpunch.kmvrqx` is a separate app. Its data won't transfer either.

Android only accepts an update when its signing certificate matches the installed app. After the first Play install, later Play updates will install normally. [Sign your app](https://developer.android.com/studio/publish/app-signing).

## 9. Internal testing

Internal testing is optional but recommended, supports up to 100 testers, and can start before app setup is complete.

1. Go to **Test and release > Testing > Internal testing > Testers**.
2. Create an email list with your own Google account and a few trusted testers.
3. Add a feedback URL or email, save, and copy the sharing link.
4. On the Internal testing page, click **Create new release**, upload `app-release.aab`, name the release, and add short release notes.
5. Review any errors and warnings, then complete the rollout using the prompts. If changes are waiting under **Publishing overview**, send them for review there.
6. Accept the invitation and install from Google Play, after handling your existing install as described above.
7. Test in airplane mode: create a project, take and import photos, mark them up, force-close and reopen the app, and save, share, and open PDF and CSV exports.

Suggested release notes: "First release of FieldPunch: offline punch lists, jobsite photo markup, and PDF and CSV reports."

Review the pre-launch report if one is available. [Set up an open, closed, or internal test](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en); [Prepare and roll out a release](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en); [Pre-launch reports](https://support.google.com/googleplay/android-developer/answer/9842757?hl=en).

## 10. Closed testing

**Verified January 1, 2027:** personal developer accounts created after **November 13, 2023** must run a closed test with at least **12 testers who have been opted in continuously for at least 14 days** before applying for production. Internal testing doesn't satisfy this requirement. [App testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).

1. Complete the store listing, graphics, screenshots, privacy policy, Data safety, and all App content declarations.
2. Go to **Test and release > Testing > Closed testing > Manage track**.
3. On **Testers**, use an email list or a Google Group. Set the feedback channel and save.
4. On **Countries / regions**, select every country where your testers' Google Play accounts are registered. [Distribute app releases](https://support.google.com/googleplay/android-developer/answer/7550024?hl=en).
5. Create a release. Upload a new signed AAB with a higher `versionCode`, or use **Add from library** to reuse an existing uploaded bundle. Roll it out.
6. Send testers the opt-in link. They need a Google account, must join the test, and then install from Google Play. Allow several hours for the first link to become available.
7. Recruit a few extra testers, for example 15, in case someone drops out. This is a precaution, not a Google requirement.
8. Tell testers to stay opted in for the whole period. If someone opts out and later rejoins, their 14 days start over.
9. If a tester is in your **internal** test, they must opt out of internal testing before they can receive the closed test. [App testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en); [Set up an open, closed, or internal test](https://support.google.com/googleplay/android-developer/answer/9845334?hl=en).

Give testers a short test script and collect feedback through GitHub Issues or your support email. Keep a record of feedback and fixes. Upload fixes to the closed test with an increased `versionCode`, and tell testers to update rather than uninstall. [App testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).

## 11. Apply for production

1. After at least 12 testers have been continuously opted in for 14 days, open **Dashboard > Apply for production**.
2. Answer the three sections:
   - **About your closed test:** how easy recruiting was, whether testers used all features, whether their use matched expected real use, and a summary of feedback and how you collected it.
   - **About your app/game:** target audience, value of the app, and estimated first-year installs. Use your own realistic estimate.
   - **About your production readiness:** changes made because of testing and how you decided the app was ready.
3. Use only your actual testing results. Suggested audience text: "Adult general contractors, superintendents, project managers, inspectors, subcontractors, small landlords, property managers, and handymen who document and track repairs."
4. Wait for Google's review, which usually takes seven days or less but can take longer. Google may ask for more testing if there are too few testers or too little engagement. [App testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en).
5. After approval, go to **Test and release > Production**, choose countries, and create a production release. Reuse the tested bundle from the library or upload a new one with a higher version code.
6. Review everything, then roll out only when you're ready to publish. [Prepare and roll out a release](https://support.google.com/googleplay/android-developer/answer/9859348?hl=en).

Suggested first value statement for the application: "FieldPunch lets field teams record construction and property issues with marked-up photos, track them through sign-off, and export PDF and CSV reports without an internet connection or an account."
