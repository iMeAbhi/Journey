# Journeys

A standalone Android travel journal and lightweight trip planner. It has no dependency on Days, ABX or Capital.

## Version 1

- Upcoming, past and wishlist trips; editable dates, companions, notes and planned budgets.
- Offline city search across 34,208 places, plus custom coordinates. Stops distinguish visits from transit.
- Flight, train, road, bus, bike, walking, boat and other journey legs. Recorded distances or explicitly labelled straight-line estimates.
- World overview map with pan, zoom, route lines, tap-to-open places, and separate visited/planned/wishlist views.
- Private trip cover photos, profile photo and a chronological journal with photo memories.
- Packing/to-do lists with completion state.
- Yearly completed-trip and night totals, comparison with the previous year, monthly bars, transport-mode donut, distances, longest trip and lifetime place totals.
- Solid, Material You and Glass; system/light/dark and accents. Material You follows the device wallpaper.
- Optional read-only Gmail/primary Calendar sync, a booking review inbox, repeat-source detection, cross-source matching, cancellation/reschedule review and linking to manual trips. **Live Google access requires setup:** see [GOOGLE-SETUP.md](GOOGLE-SETUP.md).
- Complete ZIP export/restore with photos, validated before replacement. No automatic Android cloud backup.

Fresh installations start empty. Explicit dummy examples contain fictional data and generated photos. Google tokens and real account data are not embedded in the APK or source.

## Build

JDK 17, Android SDK 35, Gradle wrapper 8.11.1. Android 9 or later. Set `sdk.dir` in an untracked `local.properties`.

```sh
bash gradlew assembleDebug testDebugUnitTest lintDebug
```

On Windows use `gradlew.bat`. APK: `app/build/outputs/apk/debug/app-debug.apk`.

Signing keys are excluded from distributable source. The local project can use a privately retained `debug.keystore`; without it, Android's normal debug key is used. A different signing certificate needs a separate OAuth registration and cannot update an existing installation without uninstalling it first. Uninstalling can lose history: export before changing installations.

## Privacy and limits

Trip JSON is stored with `AtomicFile` in Android private storage. Photos are optimized private JPEG files. Data is not separately encrypted by Journeys. Exports contain readable metadata and photos, so store backups privately. Network access is used for optional Google API sync; there is no location, contacts, SMS, camera or broad gallery permission. Google scopes are read-only. No custom backend, analytics or advertising SDK is included.

The map is a low-resolution geographic overview, not turn-by-turn navigation. Booking recognition does not cover PDFs or every provider format. Sync-on-open is optional and is not continuous background tracking. Shared Google calendars are not scanned in version 1. Receipt/expense accounting, live prices, weather, collaborative planning, widgets and Days integration are not included.

History JSON is limited to 4 MB. Backups are limited to 100 MB expanded and fewer than 5,000 files. Camera capture uses the delegated preview thumbnail; the gallery supports higher-resolution source photos. See [DATA-SOURCES.md](DATA-SOURCES.md) for public map/city attribution and sample image prompts.

Instrumented tests use dummy data and restore the saved app state after each real-app test. Run on a dedicated unlocked test device. Test evidence and Google live-connection limits are described in TEST-REPORT.md.
