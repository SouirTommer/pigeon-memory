package com.tommer.pigeonmemory.capture

// 已移除：無障礙擷取服務。
// 銀行 App 會將「無障礙服務＋截圖＋讀畫面內容」視為高風險（木馬常用手法），
// 所以擷取改用 MediaProjection（MediaProjectionCapture）同
// 原生 Snap Key 截圖監聽（ScreenshotWatcher），唔再需要無障礙服務。
