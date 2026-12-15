# Ideas and next steps

## Next version
- **Bring back the real-candle shop**: the code is still there (`ShopScreen.kt`, `core/shop/ShopLinks.kt`); set `Features.REAL_CANDLE_SHOP = true` in the app and `REAL_CANDLE_SHOP = true` in `preview/app.js`. Add affiliate tags and the commission note at the same time.
- **Block distracting apps and turn on Do Not Disturb** while a candle burns.
  Needs `ACCESS_NOTIFICATION_POLICY` for DND and Usage Access (or Accessibility) to detect other apps.
  Google Play reviews these permissions strictly: add a clear disclosure screen and a Play Console declaration.
- Cloud backup of sessions and candles with the Google account (Firebase Auth + Firestore).
- Home screen widget and an ongoing notification with the remaining time (foreground service).
- Google Calendar: start a candle when a study event begins.

## Later
- Study rooms: friends' candles burn side by side; group challenges.
- Goals per subject ("10 h of Math this week") with a progress candle.
- Wax sculpture: drips from all sessions build up into a collection piece.
- Seasonal and rare candles, candle holders, more scents/sounds.
- Weekly recap card to share; PDF export.
- Evening wind-down candle that dims the screen.
- Wear OS tile.
- Pro tier: premium candles, deep analytics, no ads. Affiliate tags for shop links (`ShopLinks.affiliateTags`).
