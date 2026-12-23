package com.max.assistant.vision

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.max.assistant.service.MaxAccessibilityService
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Module 4: Screen Vision and Smart OCR Engine.
 *
 * Uses Google ML Kit on-device Text Recognition for images/bitmaps and
 * MaxAccessibilityService (explicitly authorized by the user) for reading
 * active window text, identifying clickable buttons, and scrolling pages.
 */
class ScreenVisionEngine(private val context: Context) {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    data class ScreenSnapshot(
        val packageName: String,
        val visibleText: String,
        val buttons: List<String>,
        val timestampMs: Long = System.currentTimeMillis()
    )

    fun isAccessibilityEnabled(): Boolean = MaxAccessibilityService.instance != null

    fun captureAccessibilitySnapshot(): ScreenSnapshot? {
        val service = MaxAccessibilityService.instance ?: return null
        return service.readCurrentScreen()
    }

    fun scrollScreen(direction: String): Boolean {
        val service = MaxAccessibilityService.instance ?: return false
        return if (direction.equals("up", ignoreCase = true)) {
            service.performScroll(forward = false)
        } else {
            service.performScroll(forward = true)
        }
    }

    suspend fun recognizeTextFromUri(uri: Uri): Result<String> =
        suspendCancellableCoroutine { cont ->
            try {
                val image = InputImage.fromFilePath(context, uri)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        cont.resume(Result.success(visionText.text.trim()))
                    }
                    .addOnFailureListener { e ->
                        cont.resume(Result.failure(e))
                    }
            } catch (e: Exception) {
                cont.resume(Result.failure(e))
            }
        }

    suspend fun recognizeTextFromBitmap(bitmap: Bitmap): Result<String> =
        suspendCancellableCoroutine { cont ->
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        cont.resume(Result.success(visionText.text.trim()))
                    }
                    .addOnFailureListener { e ->
                        cont.resume(Result.failure(e))
                    }
            } catch (e: Exception) {
                cont.resume(Result.failure(e))
            }
        }

    fun release() {
        recognizer.close()
    }
}
