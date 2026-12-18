package com.tommer.pigeonmemory.util

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

object OcrUtil {
    private const val TAG = "OcrUtil"
    private val recognizeMutex = Mutex()
    private val recognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    suspend fun recognize(bitmap: Bitmap, context: Context? = null): String =
        recognizeMutex.withLock {
            suspendCancellableCoroutine { cont ->
                try {
                    recognizer.process(InputImage.fromBitmap(bitmap, 0))
                        .addOnSuccessListener {
                            if (cont.isActive) cont.resume(it.text)
                        }
                        .addOnFailureListener { e ->
                            Log.w(TAG, "文字辨識失敗", e)
                            if (context != null) {
                                AnalysisLog.log(
                                    context,
                                    "OCR",
                                    "文字辨識失敗：${e.message ?: e.javaClass.simpleName}"
                                )
                            }
                            if (cont.isActive) cont.resume("")
                        }
                        .addOnCanceledListener {
                            Log.w(TAG, "文字辨識已取消")
                            if (context != null) {
                                AnalysisLog.log(context, "OCR", "文字辨識已取消")
                            }
                            if (cont.isActive) cont.resume("")
                        }
                } catch (e: Exception) {
                    Log.w(TAG, "文字辨識失敗", e)
                    if (context != null) {
                        AnalysisLog.log(
                            context,
                            "OCR",
                            "文字辨識失敗：${e.message ?: e.javaClass.simpleName}"
                        )
                    }
                    if (cont.isActive) cont.resume("")
                }
            }
        }
}
