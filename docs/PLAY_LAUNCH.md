# Play launch status

| Step | Status |
|---|---|
| Google Cloud project `candle-focus` | created 2026-12-15 |
| OAuth consent (Google Auth Platform): name, support email, External, contact email | done 2026-12-15 (Testing mode: only listed test users can sign in until "Publish app" in Audience) |
| Web OAuth client id -> `strings.xml` | done: `362766006719-29c4…apps.googleusercontent.com` |
| Android OAuth client (package + SHA-1) | after Play App signing exists |
| Play Console account "CandleMiner" created; **Qnarik: verify identity, declare trader status, verify Android device** (no apps can be created before) |
| AdMob account (payment country, terms) | **Qnarik must create** |
| AdMob app + Banner unit -> `gradle.properties` | after AdMob account |
| AdMob GDPR message (Privacy & messaging) | after AdMob account |
| Privacy policy URL | text in `docs/PRIVACY.md`; needs a public URL |
| Closed test: 12 testers opted in for 14 days | before production (new personal accounts) |
| Data safety, content rating, target audience 13+, category Productivity | in Play Console |

Package name `com.candlefocus.app` can never change after the first upload.
