# Mlaku V6 Changelog

## Status

This document records the V6 work applied to the latest `main` source. Build and unit-test status are recorded separately from emulator and physical-device verification.

## Applied changes

- Removed the duplicate `:app` entry from `settings.gradle`.
- Removed the fabricated Surabaya coordinate from the GPS state in `MainActivity`; the coordinate is now used only as the map camera fallback.
- Added coarse-location handling and safe empty-location rendering.
- Extended the planner form with total/per-person budget, budget mode, category selection, date, start/end time, transport mode, origin text, and optional snack input.
- Passed planner selections into `TripSchedule.Options` and the local planner.
- Added gallery selection using `ACTION_OPEN_DOCUMENT` alongside camera capture.
- Added photo resizing before Vision requests and connected the identification action to `VisionClient`.
- Added a safe SQLite migration for persistent favorites.

## Architecture

The Android app uses Java, Android Views, View Binding, SQLite, osmdroid, and a local Java backend. `TripPlanner` selects destinations and budgets, `TripSchedule` validates timing and transport estimates, `TripStore` persists trips and favorites, and `AiClient`/`VisionClient` communicate with the optional backend.

## Build and tests

- Gradle: 9.6.0
- Android compile SDK: 36
- Java compilation/toolchain: 17
- `testDebugUnitTest`: passed
- `:backend:build`: passed
- `clean assembleDebug`: passed

## Known verification limits

Emulator GPS, physical-device location, camera hardware, Photo Picker behavior, and Gemini responses require device/API configuration and must be validated separately. Estimates for destination prices, opening hours, and routes remain explicitly marked as estimates unless verified by a live source.
