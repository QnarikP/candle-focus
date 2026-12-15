# How Candle Focus is tested

Everything runs in the cloud on GitHub Actions; nothing needs to be installed on a laptop.

| Layer | Tool | What it catches | When it runs |
| --- | --- | --- | --- |
| 1. Logic | JUnit / kotlin.test on the JVM (`:core:test`) | Melting math, session timing, Pomodoro, strict mode, points, analytics, storage format | Every push (seconds) |
| 2. App on the JVM | Robolectric + Compose UI test (`createComposeRule`) in `app/src/test` | Screens render, buttons work, start → finish flow, store survives restart, settings | Every push (no emulator, ~1 min) |
| 3. Screenshots | Roborazzi on Robolectric | The candle and screens still look right; images uploaded as a CI artifact to eyeball | Every push |
| 4. Static checks | Android Lint, release build with R8 (`assembleRelease`) | API misuse, missing keep rules, crashes that only happen in minified builds | Every push |
| 5. Real device | Emulator via `reactivecircus/android-emulator-runner`, instrumented smoke test | Lifecycle (leaving and coming back), real rendering, sign-in sheet opens | On demand / nightly (slow) |
| 6. Pre-launch report | Google Play Console (internal testing track) | Crashes on many real phones, accessibility, security warnings | Each upload to Play |
| 7. Browser preview | Playwright (`node preview/tests/preview.spec.js`) | Same rules in the web preview, no console errors | When the preview changes |

Manual checks before each release (10 minutes on a phone):
1. Light a 15 min candle, lock the screen for 30 s in strict mode: candle blows out, no points.
2. Same in relaxed mode: one interruption counted, candle keeps burning.
3. Kill the app from recents during a session and reopen: the session continues.
4. Finish a Pomodoro round: candle goes out for the break and relights.
5. Insights: week/month/year/custom, export CSV opens the share sheet.
6. Rotate (portrait lock), dark system theme, large font size (Settings > Display > Font size).

Sources: Android docs on [Compose testing](https://developer.android.com/jetpack/compose/testing),
[Robolectric strategies](https://developer.android.com/training/testing/local-tests/robolectric),
[screenshot testing](https://developer.android.com/training/testing/ui-tests/screenshot).

## Status (Dec 2026)
Layers 1 to 4 and 7 are in place and green: 23 core tests, 15 app tests (Robolectric + Compose), Roborazzi screenshots (CI artifact `screenshots`), lint report, R8 release build, 7 preview checks. Layer 5: the smoke test (`app/src/androidTest`) and its manual workflow exist, but the hosted emulator kept dropping out mid-test, so it is not yet a reliable check. Layer 6 (Play pre-launch report) starts with the first internal-testing upload and gives real-device coverage anyway.
