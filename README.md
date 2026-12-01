# Pigeon Memory

A personal screenshot memory hub for Android, built with Material Design 3 Expressive.

Screenshots become structured, searchable memories with a title, summary bullets, a dynamic two-level category（大分類／細分類）, tags, follow-up items, and extracted facts such as dates, places, people, phone numbers, and codes. Content can be anything: news, notes, offers, bills, manuals, and more.

## Capture

### Screenshot watch

Pigeon Memory watches MediaStore for new screenshots using a JobScheduler content trigger—no persistent notification and no foreground service. Each screenshot becomes a pending memory with a private copy stored by the app.

Taking two screenshots within approximately four seconds opens the app instead of capturing twice.

### Quick Capture（鴿子擷取）

Quick Capture is available through:

- A second launcher icon in the same APK
- A Quick Settings tile
- Launcher shortcuts for 快速擷取 and 開啟記憶倉

It uses MediaProjection with system consent for each capture; there is no always-on screen capture. A capture delay can be configured in Settings.

### Pending captures and gallery originals

A pending Live Update offers **分析** and **取消**. It does not auto-dismiss, although pending captures older than 24 hours are cleaned up. An optional setting analyzes captures automatically.

Original gallery screenshots are kept by default. An optional setting deletes the gallery original after analysis, and the detail page can save a screenshot back to the gallery.

## Analysis pipeline

Analysis uses these stages in order:

1. **Cloud AI — optional and off by default.** Sends the full screenshot image and OCR text to an OpenAI-compatible endpoint (OpenCode Go, model Kimi K3.1 Pro). The image is primary; OCR anchors nouns and numbers. The user enters their own API key in Settings, and the key is stored only on-device. This is the only path where data leaves the device, and only when the user enables it.
2. **Local model.** Gemma 4 E2B via LiteRT-LM reads the image directly and runs fully offline, including in the background. The approximately 2.6 GB model is downloaded on demand in Settings. CPU is the default; GPU is an opt-in Settings toggle.
3. **Bare fallback.** Uses the first OCR line as the title, assigns 待分類， and leaves the summary empty. Re-analysis can fill in the structured memory later.

ML Kit Chinese text recognition supplies OCR for search indexing and as the AI’s proper-noun and number anchor.

Extraction is deliberately conservative:

- Numbers, dates, and codes are copied verbatim or omitted.
- `eventTime` covers appointments and deadlines, including expiry/end dates and date-only values.
- Places must be real venues or addresses.
- `actionItems` contain only the user’s own follow-ups.
- Codes are verified against the OCR text.
- Amounts are not extracted.

Categories are fully dynamic and two-level. The AI reuses existing categories and subcategories first, creating new ones only when nothing fits.

## Notifications and Live Updates

The capture lifecycle is shown as:

**Pending（分析／取消） → analyzing (indeterminate progress, no fake percentage) → saved**

The saved state uses an ongoing capsule with **查看** and **關閉**. Pickup-code memories also receive a persistent card showing the code and a single **已取餐** button; optional auto-delete removes the memory on pickup.

Re-analysis started from the detail page is silent and posts no notifications.

## Interface

- Material 3 Expressive with dynamic color; all UI text uses written Traditional Chinese.
- Theme settings include eight accent-color presets, a Material You toggle, and 跟跟隨系統／淺色／深色 theme modes. Selecting an accent preset disables Material You.
- **Home:** search across title, summary, OCR, tags, source, and category; category chips; a filter sheet for subcategory and source app; a favorites filter; long-press multi-select for favorite/delete with overlay selection badges; and manual add via the FAB.
- **Detail:** pinch-zoom fullscreen screenshot, summary, extracted information, tap-to-copy codes, places that open in Google Maps, **加入行事曆** when a validated event time exists, personal notes, and screenshot sharing.
- A first-run onboarding wizard covers permissions and local model download.

## Privacy and safety

Bank-safe by design:

- No AccessibilityService
- No `READ_LOGS`
- No overlay windows
- No always-on screen capture
- HTTPS-only network configuration
- Backups disabled

Analysis and storage remain on-device unless the user explicitly enables Cloud AI.

## Tech stack

- Kotlin + Jetpack Compose
- Material 3 1.5.0, Material 3 Expressive, dynamic color
- Room 2.8.5 (database v4)
- LiteRT-LM 0.17.1
- ML Kit Chinese OCR (bundled)
- AGP 9.1.0
- `compileSdk 37`, `minSdk 30`, `targetSdk 35`

## Build

GitHub Actions builds the debug APK on every push to `main`. Stable signing uses a GitHub secret, allowing successive builds to overlay-install.

Download the `pigeon-memory-debug-apk` artifact from the Actions run.

## Testing

- **JVM unit tests:** analysis parser coverage. Run with `./gradlew :app:testDebugUnitTest`.
- **Emulator smoke test in CI:** installs and launches the APK, grants permissions, pushes a test screenshot, verifies the watcher notification, and fails on fatal crashes.
- **Real-device-only checks:** local model inference quality and speed, Live Update rendering, and OEM background restrictions.

## Device setup

1. Install the APK and complete the first-run onboarding wizard.
2. Grant photo access for screenshot watch and notification permission for Live Updates.
3. Set battery usage to unrestricted so background capture and analysis are not killed.
4. Optionally grant usage access to label memories with their source app.
5. Optionally download the local model and/or enter a cloud API key in Settings. Cloud AI remains off unless explicitly enabled.

## Roadmap

- Scheduled reminders for event times
- Memory collections and bill aggregation
- Semantic Q&A over saved memories
