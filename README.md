# OAT AI GAMER

Android touch automation prototype with on-device screen text recognition.

## Build
The GitHub Actions workflow builds a debug APK. Open **Actions → Build Android APK → Run workflow** to start a build manually if a push does not start it. Download the `oat-ai-gamer-debug-apk` artifact after a successful run.

## Included in prototype 0.2
- Android 8.0+ minimum (API 26).
- Accessibility gesture control after the user enables the service.
- User-approved MediaProjection screen capture.
- On-device ML Kit OCR, refreshing the detected screen text periodically.
- Mission form: target name, item rarity preference, stop condition, editable command list.
- Repeating mission loop with time limit, attack/move commands and OCR-based checks for visible inventory-full or low-health text.
- Save mission settings locally and emergency stop.

## Important limitations
This is not yet a complete autonomous game-playing AI. OCR reads visible text; it does not yet visually identify monsters, item icons, rarity colors, health bars, loot drops, or inventory slots. The selected target and rarity are stored as mission preferences but do not yet drive reliable visual targeting or item pickup. Stop rules only work when the game displays readable text matching the supported patterns. Default touch coordinates are generic and require calibration for each game layout. Compatibility across manufacturers still needs real-device testing.


Build pipeline note: Android SDK setup now skips the obsolete tools package and installs API 35/build-tools explicitly.
