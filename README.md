# 鴿子記憶倉（Pigeon Memory）

取代 OPPO「AI 記憶倉 / AI Mind Space」（`com.oplus.aimemory`）嘅個人 App。
行為同原版一樣：撳 Snap Key 即擷取畫面、自動摘要同分類、之後可以搜尋返；
分別係分析邏輯由 Pigeon（Muse）設計、資料預設只存本機、介面用 Material Design 3。

## 功能對照

| 原記憶倉 | 鴿子記憶倉 |
|---|---|
| Snap Key 一鍵閃記 | Snap Key 單按擷取（READ_LOGS 監聽 log，同 SnapKey Mapper 同一原理，Find X9 Pro ColorOS 16 實測可行） |
| 三指上滑擷取 | 系統手勢無法攔截，改用：快捷設定磚「擷取到記憶倉」、分享目標、App 內 + 按鈕 |
| 長按隨口記（語音） | v1 未做語音，改用分享文字入倉；語音列入 v2 |
| AI 摘要／分類 | 本地規則分析（離線）＋可選 Gemini 分析（Pigeon 設計 prompt，分類：行程活動／賬單收據／購物／餐飲美食／旅行／文章知識／工作／個人備忘／其他） |
| 搜尋／集合 | 全文搜尋（標題／摘要／文字／標籤）＋分類篩選＋釘選 |
| Gemini 問答 | 詳情頁「分享俾 Muse 深入分析」：將記憶分享去 Muse 對話再問 |

## 點解分析唔係即時連去 Muse？

Muse 嘅 VM 只可以向外連線、唔接受入站連線（Tailscale 係 client-only），
手機裝置 API 亦無讀取第三方 App 資料或發 Intent 嘅通道，
所以 sideload App 無法即時將畫面傳俾 Muse 再拎返結果。
做法改為：Pigeon 寫好分類法、抽取規則同 Gemini prompt 放入 App 執行；
需要深入分析時，用「分享俾 Muse」將該則記憶交返對話處理。

## 安裝同設定（Find X9 Pro / ColorOS 16）

1. 安裝 APK（允許「未知來源」；出現 Play Protect 提示時揀「仍要安裝」）。
2. 設定 > 應用程式 > 鴿子記憶倉 > ⋮ > 允許受限制的設定。
3. App 內「設定」頁跟住做：
   - 無障礙設定開啟「鴿子記憶倉擷取」
   - 授予 READ_LOGS（一次性，免 root）：
     `adb shell pm grant com.tommer.pigeonmemory android.permission.READ_LOGS`
     ColorOS 要先開隱藏開關：將手機語言轉英文，搜尋 `Disable system optimisation` 開啟，再轉返中文。
   - 設定 > Snap Key 設為「無動作」
   - 電池設為「不受限制」，並喺最近使用鎖定 App
   - 開啟「Snap Key 監聽」
4. 停用原記憶倉：設定 > 應用程式管理 > AI 記憶倉 > 停用（`com.oplus.aimemory`，連同 `com.oplus.dmp` 一齊停）。

## 編譯

需要 JDK 17 + Android SDK 35：

```bash
export ANDROID_HOME=$HOME/Android/Sdk
gradle :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## 私隱

截圖、文字、分析結果預設只存喺本機 Room 資料庫同 App 私有目錄。
只有主動開啟 Gemini 分析（文字會傳去 Google）或主動分享，先會離開部機。
