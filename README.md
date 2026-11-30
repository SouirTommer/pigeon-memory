# Pigeon Memory

A personal, on-device replacement for OPPO's AI Mind Space (`com.oplus.aimemory`) on ColorOS 16, built with Material Design 3 Expressive.

Take a screenshot and it becomes a structured, searchable memory: title, summary, two-level category, tags, follow-up items, and extracted facts (codes, dates, amounts, places, people, phone numbers, calendar events). Everything is analyzed and stored on the phone — nothing leaves the device.

## How capture works

- **Screenshot watch (primary path):** set the native Snap Key to "Screenshot". The app watches MediaStore for new screenshots (JobScheduler content trigger, no persistent notification, no foreground service) and saves each one as a pending memory. Pressing Snap Key twice in quick succession opens the app instead of capturing twice.
- **Pending Live Update:** a new capture shows a promoted Live Update (Fluid Cloud on ColorOS) with **Analyze** / **Cancel** actions. Analyze runs in the background without opening the app; Cancel, swipe-away, or 10 seconds of inaction discards the capture. Only the newest pending capture is kept.
- **Done Live Update:** after analysis, a promoted Live Update shows "Saved to Pigeon Memory" with a **View** button that opens the memory's detail page.
- **Pickup codes:** when a memory contains a pickup/collection code （取餐號/取件號）, a persistent Live Update shows the code in the Fluid Cloud capsule with Copy / Done actions.

Original screenshots in the gallery are kept by default (the app stores its own private copy). An optional setting deletes the gallery original after analysis; the detail page can save the screenshot back to the gallery.

## Analysis engines

Selectable in Settings → **Analysis engine**:

| Mode | Behavior |
|---|---|
| **Auto (recommended)** | Gemini Nano first; when AICore blocks background use, the local MediaPipe model takes over |
| **Nano only** | Gemini Nano only; captures that can't be analyzed in the background wait for the next app open |
| **Local model only** | MediaPipe (Qwen2.5-1.5B) only; fully offline, works in the background |

- **Gemini Nano** via the ML Kit GenAI Prompt API (system AICore). It reads the screenshot image directly — OCR is only used for search text and as a fallback. AICore only allows foreground use, so background captures fall back and are automatically re-analyzed with Nano when the app is opened.
- **MediaPipe LLM Inference** (`tasks-genai`) with Qwen2.5-1.5B-Instruct (q8, ~1.6 GB, downloaded on demand in Settings). Runs in the background, no AICore restriction.
- **Local rules** are the last-resort fallback: title from the first OCR line plus code extraction (for pickup-code notifications). No provisional summary — the summary is filled in by AI analysis.

Categories are fully dynamic: the AI reuses existing top-level categories and subcategories first, and only creates new ones when nothing fits. Extraction is deliberately conservative — dates only when they need follow-up (end/deadline dates, not start dates), amounts only when they are the point of the content, places only for physical venues/addresses, codes copied verbatim.

## Features

- Two-level dynamic categories with subcategory filter chips
- Favorites （最愛）: star items individually or via long-press multi-select; dedicated favorites filter
- Full-text search (title / summary / OCR text / tags), filter by category, subcategory, and source app
- Calendar: memories with a detected event time appear in a "pending events" section; one tap adds them to the calendar; places open in Google Maps
- Detail page: screenshot, AI summary, extracted info with tap-to-copy codes, clickable places/phones/links, personal notes, share the screenshot image
- Live Updates throughout: pending → analyzing (progress) → saved
- Bank-safe by design: no AccessibilityService, no `READ_LOGS`, no overlay windows, no always-on screen capture

## Tech stack

- Kotlin + Jetpack Compose + Material 3 Expressive, Android dynamic color
- Room (v4) for storage
- ML Kit Chinese OCR (bundled) for search text / fallback
- ML Kit GenAI Prompt API (`genai-prompt:1.0.0-beta4`) for Gemini Nano
- MediaPipe Tasks GenAI (`tasks-genai:0.10.35`) for the local LLM
- minSdk 30 / targetSdk 35, tested on Oppo Find X9 Pro (ColorOS 16)

## Build

CI builds the debug APK on every push to `main` (`.github/workflows/build.yml`, stable signing via a GitHub secret, so builds overlay-install). Download the `pigeon-memory-debug-apk` artifact from the Actions run.

## Testing

- **Unit tests** (`app/src/test`): parser filters, summary cleanup, local code extraction, event-time validation. Run with `./gradlew :app:testDebugUnitTest`.
- **Emulator smoke test** (`.github/workflows/smoke-test.yml`): installs the APK, launches the app, grants permissions, pushes a test screenshot into `Pictures/Screenshots`, and verifies the screenshot watcher posts the pending notification; also fails on any fatal crash in logcat.
- Not covered by CI (needs a real device): Gemini Nano via AICore, MediaPipe inference quality, Fluid Cloud rendering, Snap Key behavior, and ColorOS background restrictions.

## Device setup (Find X9 Pro / ColorOS 16)

1. Install the APK (overlay installs work after the first stable-signed install).
2. Grant photo access (screenshot watch) and notification permission; set battery to unrestricted so the watcher isn't killed.
3. Set Snap Key to "Screenshot" in system settings.
4. Optional: grant usage access so memories are labeled with the source app's name.
5. Optional: download the Gemini Nano model (Settings → On-device AI) and/or the MediaPipe local model (Settings → Analysis engine).

## Roadmap

- Memory collections and bill aggregation
- Semantic Q&A over saved memories （記憶顧問）
- Voice quick-capture
- Retiring the stock Mind Space packages once feature parity is confirmed
