# OAT AI GAMER

Android prototype for text-driven touch automation.

## Build
Push to `main` or run **Actions → Build Android APK → Run workflow**. The workflow builds a debug APK and stores it as the `oat-ai-gamer-debug-apk` artifact.

## Current prototype
- Android 8.0+ minimum (API 26).
- Accessibility gesture control after the user explicitly enables the service.
- Text command runner: forward/back, attack, jump, tap, swipe, wait, and stop.
- Sequential command list with progress reporting.

## Not implemented yet
- Visual recognition / OCR / AI vision.
- Game-specific farming logic, loot classification, health or inventory detection.
- Persistent background execution and joystick calibration.
- Tested compatibility across multiple manufacturers and Android versions.

This is an early functional prototype, not an autonomous game-playing AI. Gesture coordinates and on-screen button locations are generic defaults and need calibration for each game/layout. Use only where automation is permitted by the game and platform.
