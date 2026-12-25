<img src="fastlane/metadata/android/en-US/images/icon.png" width="96" />

# Pigeon Memory（鴿子記憶倉）

I take a lot of screenshots and then forget why. This app watches for new screenshots, runs them through AI, and turns each one into a memory with a title, a short summary, tags and a category, so I can search for it later instead of scrolling through my gallery.

It replaces the AI Mind Space on my OPPO phone, which I didn't want to rely on.

## What it does

- Detects new screenshots automatically, or captures the screen on demand from a Quick Settings tile / second launcher icon (Android asks for consent each time)
- Analyses each screenshot and extracts what matters: dates, places, phone numbers, pickup codes. Numbers and codes are copied verbatim or left out, never guessed
- Two-level categories that grow as you use it; existing ones are reused before new ones are created
- Search across titles, summaries, OCR text, tags and categories; favorites, archive, multi-select
- Pickup codes get a persistent notification until you tap 已完成
- Home screen widget with the three most recent memories and a capture button
- Notes, checkable action items and your own tags on each memory
- Local backup export/import (a zip you keep yourself; API keys are not included)
- Interface and analysis language can each be switched between Traditional Chinese and English
- Original screenshots stay in your gallery unless you turn on cleanup

## Analysis

Three engines, tried in this order:

1. **Cloud AI (optional, off by default)** — bring your own API key: OpenCode Go, Gemini, OpenAI or OpenRouter. OpenRouter works with a free key and `:free` models. This is the only path where a screenshot leaves the phone, and only if you enable it.
2. **Local model** — Gemma 4 E2B via LiteRT-LM, about 2.6 GB, downloaded on demand in Settings. Runs fully offline. GPU acceleration can be turned on in Settings; it falls back to CPU if that fails.
3. **Bare fallback** — no AI available: first OCR line as the title, category 待分類. You can re-analyse it later once an engine is set up.

OCR is ML Kit Chinese text recognition. It anchors proper nouns and numbers for the AI and powers search.

## Privacy

No AccessibilityService, no `READ_LOGS`, no overlays, no always-on capture — bank apps on my phone object to those, so they're out. HTTPS only, backups disabled, API keys stay on the device.

## Install

Grab the APK from [Releases](https://github.com/SouirTommer/pigeon-memory/releases). Android 11 or later. It's not on Google Play, so Play Protect will suggest scanning it on install.

First run walks through the permissions: photo access for screenshot watch, notifications for capture progress. Set battery usage to unrestricted or background analysis may get killed. Usage access is optional and only labels memories with the app they came from.

## Screenshots

| Capture prompt | Analysing (local AI) | Detail |
|---|---|---|
| <img src="docs/screenshots/capture-prompt-en.jpg" width="220" /> | <img src="docs/screenshots/analyzing-en.jpg" width="220" /> | <img src="docs/screenshots/detail-en.jpg" width="220" /> |

| Home | Settings | Language / GPU |
|---|---|---|
| <img src="docs/screenshots/home-en.jpg" width="220" /> | <img src="docs/screenshots/settings-en.jpg" width="220" /> | <img src="docs/screenshots/settings-language-en.jpg" width="220" /> |

## Building

Kotlin + Jetpack Compose (Material 3), Room for storage. Open in Android Studio or run `./gradlew assembleRelease`. Release builds are signed with a keystore supplied through GitHub Secrets in CI; a local build without one falls back to the debug key.

There is also a `foss` build flavor (`./gradlew assembleFossRelease`) without ML Kit OCR for F-Droid. You can add my F-Droid repo: https://souirtommer.github.io/pigeon-memory/fdroid/repo

## License

GPL-3.0. See [LICENSE](LICENSE).
