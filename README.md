# OAT AI GAMER

Android touch automation prototype with on-device screen text recognition.

## Build
The GitHub Actions workflow builds a debug APK. Open **Actions → Build Android APK → Run workflow** to start a build manually if a push does not start it. Download the `oat-ai-gamer-debug-apk` artifact after a successful run.

## Included in prototype 0.2
- Android 8.0+ minimum (API 26).
- Accessibility gesture control after the user enables the service.
- User-approved MediaProjection screen capture.
- On-device OCR: ML Kit Latin fallback plus Tesseract Thai+English models downloaded once to private app storage (free, local processing).
- Mission form: target name, item rarity preference, stop condition, editable command list.
- Repeating mission loop with time limit, attack/move commands and OCR-based checks for visible inventory-full or low-health text.
- User-defined item allowlist: enter one item per line as `ชื่อไอเทม | ระดับ` (for example `ดาบเพลิง | Legendary`). The app checks OCR text for the configured name before tapping the configured `ปุ่มเก็บของ` coordinate; a 10-second repeat guard reduces duplicate taps.\n- Save mission settings locally and emergency stop.

## Important limitations

This is not yet a complete autonomous game-playing AI. The following capabilities are **not implemented in the current version**:

- เดินตามหามอนสเตอร์เอง — ยังไม่ได้
- เล็งเป้าหมายและปรับกล้องเอง — ยังไม่ได้
- จำแนกไอเทมจากรูปภาพ — ยังไม่ได้
- แยกสีและระดับ Common / Rare / Epic / Legendary — ยังไม่ได้
- เดินไปเก็บไอเทมที่ตก — ยังไม่ได้
- ตรวจหลอดเลือดจากภาพ — ยังไม่ได้
- ตรวจช่องกระเป๋าจากไอคอน — ยังไม่ได้
- หลบการโจมตีหรือเอาตัวรอด — ยังไม่ได้

Additional technical limitations:
- Item collection is name-text matching only. It does not recognize an item from its icon or independently verify the displayed rarity/color. The level written beside an item is a user-provided label; the app applies the selected minimum-rarity rule to that label.
- The selected target is stored as a mission preference but does not yet drive reliable visual targeting. Item-name matching requires the item name to be visible and readable on screen, and the pickup button coordinate must be configured for the current game.
- Thai OCR depends on downloading the Thai and English Tesseract language files on first use; if download/init fails, the app falls back to Latin-only ML Kit OCR. Text recognition can be wrong on small, stylized, animated, or low-contrast labels. Stop rules still do not inspect health-bar or inventory icons.
- Default touch coordinates are generic and require calibration for each game layout.
- Compatibility across manufacturers still needs real-device testing.

## Build pipeline note
Android SDK setup skips the obsolete tools package and installs API 35/build-tools explicitly.
