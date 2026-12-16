# Could the candle be 3D? (research, Dec 2026)

## Options
1. **Ready-made 3D model** (Sketchfab, CGTrader have candles, some with animated flames or pre-melted shapes).
   Problem: a model is a fixed shape. It can't melt for exactly 25 or 90 minutes. Licences vary (only CC0/CC-BY or bought models are usable in a paid/ads app).
2. **Procedural 3D candle (recommended if we go 3D)**: build the candle in code as a 3D mesh and drive it with the
   existing `MeltModel` (height, pool, drips, shoulder). Wax uses a subsurface (light passes through) material,
   the flame is a glowing billboard with a point light that flickers.
   - Android: **SceneView** (Compose-native 3D on Google's **Filament** renderer). Filament has a subsurface material for wax.
   - Browser preview: **three.js** (LatheGeometry for the body, MeshPhysicalMaterial with transmission/thickness for wax).
3. **Fake 3D in 2D** (today's approach, improved): add a slow camera tilt / parallax and better lighting. Cheapest, no new libraries.

## Costs of 3D
- App size +5–8 MB (Filament), more GPU and battery during long sessions (cap at 30 fps, pause when the screen is off).
- Older/cheap phones: need a 2D fallback.
- Effort: about 2–3 days for a browser prototype, then about a week for Android.

## Suggested path
Prototype the procedural candle in the browser preview with three.js first (fast to compare side by side with the 2D one),
then port to SceneView only if it clearly looks better.

Sources: [SceneView](https://github.com/sceneview/sceneview), [Filament guide](https://proandroiddev.com/a-guide-to-filament-for-android-1d34638678df),
[Sketchfab animated melted candles](https://sketchfab.com/3d-models/animated-melted-wax-candles-f8771728497a41b38fb10d21ee4174ea),
[CGTrader burning candle with animated flame](https://www.cgtrader.com/3d-models/interior/other/burning-candle-with-animated-flame).
