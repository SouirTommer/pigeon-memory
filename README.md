<p align="center"><img src="docs/screenshots/icon.png" width="120" alt="Pigeon Memory icon" /></p>

<h1 align="center">Pigeon Memory</h1>

<p align="center">
  <strong>Turn forgotten screenshots into structured, searchable memories.</strong>
</p>

<p align="center">
  <a href="https://github.com/SouirTommer/pigeon-memory/actions/workflows/build.yml">
    <img src="https://github.com/SouirTommer/pigeon-memory/actions/workflows/build.yml/badge.svg" alt="Build status" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="License: GPL-3.0" />
  </a>
  <img src="https://img.shields.io/badge/platform-Android%2011%2B-3DDC84?logo=android&logoColor=white" alt="Platform: Android 11+" />
  <img src="https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white" alt="Language: Kotlin" />
</p>

Screenshots are easy to take—and easy to forget. **Pigeon Memory** is a personal screenshot memory hub for Android that turns each capture into a structured, searchable memory. Built with Material 3 Expressive, it works with anything you screenshot: news, notes, offers, bills, manuals, appointments, pickup codes, and more.

## ✨ Features

### Capture

- 👀 **Automatic screenshot watch** — detects new screenshots through MediaStore using a JobScheduler content trigger, without a foreground service or persistent notification.
- ⚡ **Quick Capture（鴿子擷取）** — capture from a second launcher icon, a Quick Settings tile, or the 快速擷取 launcher shortcut.
- ✅ **Consent on every capture** — Quick Capture uses MediaProjection with system consent each time, plus a configurable capture delay.
- 🗃️ **Your gallery stays yours** — original screenshots are kept by default, with optional deletion after analysis and save-back from the detail page.

### AI Analysis

- 🧠 **Structured memories** — generates a title, summary bullets, tags, follow-ups, and a dynamic two-level category（大分類／細分類）.
- 🔎 **Useful facts, conservatively extracted** — finds dates, places, people, phone numbers, and codes without inventing missing details.
- 📴 **Fully offline option** — Gemma 4 E2B runs locally through LiteRT-LM, including during background analysis.
- ☁️ **Optional Cloud AI (BYOK)** — disabled by default; choose OpenCode Go, Gemini, OpenAI, or OpenRouter, each with your own API key and model. OpenRouter works with a free API key and :free models (e.g. nvidia/nemotron-3.5-super-vl:free, 50 free requests/day).
- 🀄 **Chinese OCR** — ML Kit Chinese text recognition (Play services) powers search indexing and anchors proper nouns and numbers for AI analysis.

### Organization

- 🏷️ **Dynamic categories** — existing categories and subcategories are reused before new ones are created.
- 🔍 **Fast discovery** — search titles, summaries, OCR text, tags, sources, and categories; refine results with category chips, filters, and favorites.
- ☑️ **Efficient management** — long-press to multi-select memories, with overlay selection badges and favorite/archive/delete actions.
- 🗄️ **Archive** — archive memories to hide them from home while keeping them searchable, with a dedicated archive view and undo.
- 🖼️ **Rich detail view** — pinch-zoom screenshots, copy codes, open places in Google Maps, add validated events with 加入行事曆, write notes, and share.
- 🔔 **Useful Live Updates** — follow captures from pending to analyzed, and keep pickup codes available until 已取餐.

### Privacy

- 📍 **On-device first** — storage and analysis remain local unless Cloud AI is explicitly enabled.
- 🚫 **No invasive capture mechanisms** — no AccessibilityService, log access, overlays, or always-on screen capture.
- 🔐 **Restricted data handling** — HTTPS-only networking and disabled backups.

## 📸 Screenshots

<table align="center">
  <tr>
    <td align="center">
      <img src="docs/screenshots/home.jpg" width="200" alt="Memory home" /><br />
      <strong>Memory home</strong>
    </td>
    <td align="center">
      <img src="docs/screenshots/detail.jpg" width="200" alt="Memory detail" /><br />
      <strong>Memory detail</strong>
    </td>
    <td align="center">
      <img src="docs/screenshots/pending.jpg" width="200" alt="Capture prompt" /><br />
      <strong>Capture prompt</strong>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/analyzing.jpg" width="200" alt="Analyzing" /><br />
      <strong>Analyzing</strong>
    </td>
    <td align="center">
      <img src="docs/screenshots/saved.jpg" width="200" alt="Saved" /><br />
      <strong>Saved</strong>
    </td>
    <td align="center">
      <img src="docs/screenshots/pickup.jpg" width="200" alt="Pickup code" /><br />
      <strong>Pickup code</strong>
    </td>
  </tr>
</table>

## 🚀 Getting Started

1. **Download and install** the latest APK from [Releases](https://github.com/SouirTommer/pigeon-memory/releases) on a device running Android 11 or later.
2. **Open Pigeon Memory** and complete the first-run onboarding wizard.
3. **Grant the permissions you need:**
   - Photo access for automatic screenshot watch.
   - Notification access for capture progress and Live Updates.
4. **Keep background work reliable** by setting battery usage to unrestricted. Optionally grant usage access to label memories with their source app.
5. **Choose an analysis setup in Settings:**
   - Download the approximately **2.6 GB local model** for offline analysis; or
   - Choose a cloud provider (OpenCode Go, Gemini, OpenAI, or OpenRouter), enter your own API key, and explicitly enable Cloud AI.
   
   Neither is required to save captures—the bare fallback can create a basic memory for later re-analysis.

## 🧠 How It Works

### Capture paths

**Screenshot watch** monitors MediaStore for new screenshots. Each screenshot becomes a pending memory with a private copy stored by the app.

**Quick Capture（鴿子擷取）** is available through:

- A second launcher icon in the same APK
- A Quick Settings tile
- Launcher shortcuts for 快速擷取 and 開啟記憶倉

A pending Live Update offers **分析** and **取消** (promoted ongoing, without a progress bar). It does not auto-dismiss, although pending captures older than 24 hours are cleaned up. Optional auto-analyze can start analysis without manual confirmation.

### Analysis engines

Analysis runs in this order: **Cloud AI → local model → bare fallback**.

| Engine | Availability | Behavior |
|---|---|---|
| **Cloud AI** | Optional; off by default | Sends the full screenshot and OCR text to the cloud provider you selected (OpenCode Go, Gemini, OpenAI, or OpenRouter), each with its own API key and model. The image is primary, while OCR anchors nouns and numbers. Your API keys are stored only on-device. |
| **Local Gemma 4 E2B** | After the on-demand model download in Settings | Reads the image directly through LiteRT-LM and runs fully offline, including in the background. CPU is the default; GPU is opt-in. |
| **Bare fallback** | When structured AI analysis is unavailable | Uses the first OCR line as the title, assigns 待分類, and leaves the summary empty. Re-analysis can complete the memory later. |

Cloud AI is the **only path where screenshot data leaves the device**, and only when you explicitly enable it.

### Conservative extraction

Pigeon Memory prefers omissions over hallucinated details:

- Numbers, dates, and codes are copied **verbatim** or omitted.
- `eventTime` covers appointments and deadlines, including expiry/end dates and date-only values.
- Places must be real venues or addresses.
- `actionItems` contain only your own follow-ups.
- Codes are verified against the OCR text.
- **Amounts are not extracted.**

Categories are fully dynamic and two-level. Existing categories and subcategories are reused first; new ones are created only when nothing fits.

### Notifications and Live Updates

The capture lifecycle is:

**Pending（分析／取消） → Analyzing → Saved**

Analyzing uses indeterminate progress—no fabricated percentage. The saved state appears as an ongoing capsule with **查看** and **關閉**.

Pickup-code memories also receive a persistent card showing the code and a single **已取餐** action. Optional auto-delete removes the memory after pickup. Re-analysis started from the detail page runs in a background service with an analyzing notification; if it fails, the previous content is kept.

## 🎨 Customization

Pigeon Memory uses Material 3 Expressive with dynamic color and a written Traditional Chinese interface.

Theme settings include:

- 🎨 **Eight accent-color presets** — selecting one disables Material You.
- 🌈 **Material You toggle** — use system-derived dynamic colors.
- 🌗 **Theme modes** — 跟隨系統／淺色／深色.

The home screen also provides configurable filtering, favorites, and adding images from the gallery through the FAB. Quick Capture delay, automatic analysis, gallery-original handling, and local-model acceleration can be adjusted in Settings.

## 🔒 Privacy & Safety

Bank-safe by design:

- No AccessibilityService
- No `READ_LOGS`
- No overlay windows
- No always-on screen capture
- HTTPS-only network configuration
- Android backups disabled

Analysis and storage stay on-device by default. If you explicitly enable Cloud AI, the full screenshot image and OCR text are sent to the configured endpoint for analysis. Your API key is stored only on-device.

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| **Language** | Kotlin |
| **UI** | Jetpack Compose, Material 3 1.5.0, Material 3 Expressive, dynamic color |
| **Storage** | Room 2.8.5, database v7 |
| **AI** | Gemma 4 E2B via LiteRT-LM 0.17.1; optional OpenAI-compatible Cloud AI |
| **OCR** | ML Kit Chinese text recognition (Play services) |
| **Build** | AGP 9.1.0, `compileSdk 37`, `minSdk 30`, `targetSdk 35` |

## 🏗️ Building from Source

