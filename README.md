# 鴿子記憶倉（Pigeon Memory）

取代 OPPO「AI 記憶倉 / AI Mind Space」（`com.oplus.aimemory`）嘅個人 App。
行為同原版一樣：撳 Snap Key 即擷取畫面、自動摘要同分類、之後可以搜尋返；
分別係分析以本機 AI 為主、資料預設只存本機、介面用 Material 3 Expressive。

## 功能

| 原記憶倉 | 鴿子記憶倉 |
|---|---|
| Snap Key 一鍵閃記 | 原生 Snap Key 設「截圖」，App 監聽新截圖自動入倉；2.5 秒內雙按開倉 |
| 三指上滑擷取 | 系統手勢無法攔截，改用：快捷設定磚、App 內 + 按鈕（每次擷取先彈系統授權，拎到畫面即釋放） |
| 長按隨口記（語音） | 未做，列入後續 |
| AI 摘要／分類 | 本機 Gemini Nano（ML Kit GenAI Prompt API，經系統 AICore）即時分析：標題／摘要／分類／標籤／跟進事項／實體（日期・金額・地點・人物）；不可用時自動改用 Muse 通知橋接（只傳 OCR 文字），再唔得就用本地規則 |
| 擷取提示 | 擷取即喺流體雲（Live Updates）顯示「AI 正在分析圖片」，完成顯示「已存入 · 分類」 |
| 搜尋／集合 | 全文搜尋（標題／摘要／文字／標籤）＋分類篩選＋釘選 |
| AI 問答 | 詳情頁「分享俾 Muse 深入分析」：將記憶分享去 Muse 對話再問 |

分類：行程活動／賬單收據／購物／餐飲美食／旅行／文章知識／工作／個人備忘／其他。

## 技術

- Kotlin + Jetpack Compose + Material 3 Expressive（material3 1.4.0，`MaterialExpressiveTheme` + `MotionScheme.expressive()`），Room 儲存
- 文字辨識：ML Kit 中文 OCR（內置模型）
- 本機 AI：Gemini Nano（離線推理，唔上網、冇 web search；模型經系統 AICore 下載同儲存，所有 App 共用）
- 銀行安全設計：唔用無障礙服務、唔用 READ_LOGS、唔用懸浮窗
- minSdk 30 / targetSdk 35，Find X9 Pro（ColorOS 16）實測

## 安裝同設定（Find X9 Pro / ColorOS 16）

1. 安裝 APK（允許「未知來源」；出現 Play Protect 提示時揀「仍要安裝」）。
2. 設定 > Snap Key 設為「截圖」。
3. App 內「設定」頁跟住做：
   - 撳「允許讀取相片」
   - 開啟「Snap Key 監聽」
   - 本機 AI 狀態顯示「支援但未下載模型」嘅話，撳「下載本機 AI 模型」（由系統 AICore 排程下載，設定頁會顯示已下載 MB 數）
   - 電池設為「不受限制」，並喺最近使用鎖定 App
4. 停用原記憶倉：設定 > 應用程式管理 > AI 記憶倉 > 停用（`com.oplus.aimemory`，連同 `com.oplus.dmp` 一齊停）。
5. 流體雲唔出 Live Update 嘅話，檢查 `com.coloros.ocs.opencapabilityservice` 有冇被停用。

## 編譯

GitHub Actions 會自動編譯（Build APK workflow），喺 Actions 頁下載 artifact `pigeon-memory-debug-apk` 覆蓋安裝即可。

本機編譯需要 JDK 17 + Android SDK 35：

```bash
export ANDROID_HOME=$HOME/Android/Sdk
gradle :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

另有 Smoke Test workflow：喺模擬器安裝 APK、啟動 App、經 `START_WATCH` intent 啟動監聽服務，檢查有冇 crash（模擬器冇 AICore，驗證唔到本機 AI）。

## 私隱

截圖、文字、分析結果預設只存喺本機 Room 資料庫同 App 私有目錄。
本機 AI 推理完全離線。只有本機 AI 不可用而改用 Muse 橋接時，OCR 文字（上限 4000 字）會經通知傳去 Muse；主動分享時先會將內容交俾對話處理。
