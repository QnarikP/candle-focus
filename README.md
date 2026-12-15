# Candle Focus

A study and focus timer for Android where a realistic candle melts while you work.
Light a candle, say what you are working on, and focus until it burns down.

- **Realistic melting candle**: shaded wax, translucent glow near the flame, a melt pool that
  reflects the flame, drips that run down and pool at the base, a flickering layered flame,
  smoke when it goes out. 11 candles (pillars, tapers in a brass holder, glass jars).
- **Sessions**: presets (15 to 90 min), custom length, Pomodoro (4×25 with breaks; the candle
  rests during breaks), task + subject labels, quick picks of recent tasks.
- **Strict mode**: leave the app longer than the grace time and the candle blows out.
- **Points and levels**: only a candle that burns all the way down earns points
  (bonuses for full 25-minute blocks, never leaving the app, and day streaks).
  Spend points to unlock new candles.
- **Insights**: week, month, year or custom range, compared with the previous period;
  focus time chart, time by subject, weekday × hour heatmap, best hour, completion rate,
  focus rating, streaks, CSV export.
- **Buy real candles** (turned off for the first release, flip `Features.REAL_CANDLE_SHOP` to bring it back): links to shops plus candle safety tips.
- **Google sign-in** (Credential Manager), **AdMob** banner only on Insights and Shop,
  never while a candle burns, with the UMP consent form.
- Ambient sounds made in code (crackling wick, rain, night wind).

Blocking distracting apps and Do Not Disturb are planned for a later version (see docs/IDEAS.md).

## Project layout

| Module | What it holds |
| --- | --- |
| `core/` | Pure Kotlin: candle catalog, melt model, sessions, points, analytics, storage format, sound synth. Unit tested. |
| `app/` | Android app (Jetpack Compose). |
| `preview/` | Browser version of the app, same rules and the same candle drawing. Open `preview/index.html`. |

## Build

No Android Studio needed: every push builds on GitHub Actions (`.github/workflows/build.yml`).
Open the **Actions** tab, pick the latest run and download `candle-focus-debug-apk`.

Locally (any OS): `./gradlew :core:test` runs the logic tests, `./gradlew :app:assembleDebug` builds the APK
(needs the Android SDK).

See [docs/SETUP.md](docs/SETUP.md) for Google sign-in, AdMob and Play Store steps.
