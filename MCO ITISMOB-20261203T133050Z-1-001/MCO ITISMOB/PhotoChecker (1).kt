package com.trashtotreasure.app.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

/** Raw AI output for the photos, in order. AiRules.evaluate() turns it into checks. */
data class PhotoAnalysis(val labelsPerPhoto: List<List<AiLabel>>, val blurScores: List<Double>)

/**
 * Runs on-device ML Kit Image Labeling and the blur check on every photo.
 * Works offline (the labeling model is bundled with the app).
 */
object PhotoChecker {

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** onDone is called on the main thread. */
    fun analyze(context: Context, files: List<File>, onDone: (Result<PhotoAnalysis>) -> Unit) {
        val app = context.applicationContext
        executor.execute {
            val labeler = ImageLabeling.getClient(
                ImageLabelerOptions.Builder().setConfidenceThreshold(0.4f).build()
            )
            try {
                val labels = mutableListOf<List<AiLabel>>()
                val blur = mutableListOf<Double>()
                for (file in files) {
                    blur.add(BlurDetector.score(file))
                    // fromFilePath reads the EXIF rotation, so labels work on rotated photos too
                    val image = InputImage.fromFilePath(app, Uri.fromFile(file))
                    val result = Tasks.await(labeler.process(image), 30, TimeUnit.SECONDS)
                    labels.add(result.map { AiLabel(it.text, it.confidence) })
                }
                main.post { onDone(Result.success(PhotoAnalysis(labels, blur))) }
            } catch (e: Exception) {
                main.post { onDone(Result.failure(e.cause ?: e)) }
            } finally {
                labeler.close()
            }
        }
    }
}

/** Blur check: variance of the Laplacian on a 512px grayscale copy of the photo. */
object BlurDetector {

    private const val TARGET_SIZE = 512

    /** Higher = sharper. Compare with AiRules.BLUR_FAIL / BLUR_WARN. Call off the main thread. */
    fun score(file: File): Double {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return 0.0

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= TARGET_SIZE) sample *= 2
        val decoded = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return 0.0

        val scale = TARGET_SIZE.toFloat() / max(decoded.width, decoded.height)
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).roundToInt().coerceAtLeast(3),
                (decoded.height * scale).roundToInt().coerceAtLeast(3),
                true
            )
        } else decoded

        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        if (bitmap !== decoded) bitmap.recycle()
        decoded.recycle()

        val gray = IntArray(w * h) { i ->
            val p = pixels[i]
            ((p shr 16 and 0xFF) * 299 + (p shr 8 and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
        }
        return AiRules.laplacianVariance(gray, w, h)
    }
}
