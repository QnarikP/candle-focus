# Setup before publishing

Everything works in debug without this: sign-in shows "not set up yet" and ads use Google's test ids.

## 1. Package name
`app/build.gradle.kts` uses `applicationId = "com.candlefocus.app"`. Pick the final one before the
first upload to Play: it can never change afterwards.

## 2. Google sign-in (Credential Manager)
1. In [Google Cloud Console](https://console.cloud.google.com/) create a project (or reuse one).
2. APIs & Services > OAuth consent screen: app name, support email, privacy policy URL.
3. Credentials > Create credentials > OAuth client ID:
   - one **Android** client with the package name and the SHA-1 of your signing key
     (Play Console > App integrity shows the SHA-1 of the Play signing key; add the upload key and debug key too);
   - one **Web application** client. Copy its client id.
4. Put the Web client id in `app/src/main/res/values/strings.xml` (`google_web_client_id`).

Today the account is only shown on the Profile tab. For cloud backup, send the ID token to a
backend (for example Firebase Auth) and verify it there.

## 3. AdMob
1. Create the app in AdMob and one **Banner** ad unit.
2. Put the ids in `gradle.properties` (`ADMOB_APP_ID`, `ADMOB_BANNER_ID`). Debug builds keep using test ids.
3. In AdMob > Privacy & messaging, create a GDPR message (the app already shows it through UMP).

## 4. Play Console checklist
- Privacy policy URL (data: Google account name and email if signed in; study sessions stay on the phone; ads SDK).
- Data safety form: account info (optional), app activity (on device only), device ids (ads).
- Content rating questionnaire, target audience (not designed for children under 13 because of ads).
- App category: Productivity or Education.
