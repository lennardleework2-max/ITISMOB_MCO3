package com.trashtotreasure.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Tasks
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.math.max
import kotlin.math.roundToInt

/** Local photo files for the draft (taken with CameraActivity or picked from the gallery). */
object PhotoFiles {

    fun dir(context: Context): File = File(context.filesDir, "draft_photos").apply { mkdirs() }

    fun newFile(context: Context): File = File(dir(context), "photo_${System.currentTimeMillis()}.jpg")

    /** Copies a gallery image into our folder. Call off the main thread. */
    fun copyFromUri(context: Context, uri: Uri): File? = try {
        val file = newFile(context)
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { input.copyTo(it) }
        } ?: return null
        file
    } catch (e: Exception) {
        null
    }

    /**
     * Shrinks a photo to at most [maxSide] px, applies the EXIF rotation and re-encodes it
     * as JPEG, so uploads are small (~200-400 KB). Call off the main thread.
     */
    fun compressForUpload(file: File, maxSide: Int = 1600, quality: Int = 85): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        var bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return file.readBytes()

        val scale = maxSide.toFloat() / max(bitmap.width, bitmap.height)
        val degrees = when (ExifInterface(file.path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
        )) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (scale < 1f || degrees != 0f) {
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                if (degrees != 0f) postRotate(degrees)
            }
            val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (transformed !== bitmap) bitmap.recycle()
            bitmap = transformed
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        bitmap.recycle()
        return out.toByteArray()
    }
}

/**
 * Uploads the draft photos to Firebase Storage:
 *   submissions/{uid}/{draftId}/photo_0.jpg, photo_1.jpg, photo_2.jpg
 * and returns their download URLs (saved in Draft.photoUrls, then in Firestore by Part 3).
 *
 * NOTE: Firebase Storage needs the Blaze plan on new projects. Publish storage.rules too.
 */
object PhotoUploader {

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** onProgress(done, total) and onDone(urls, error) are called on the main thread. */
    fun upload(
        uid: String,
        draftId: String,
        files: List<File>,
        onProgress: (done: Int, total: Int) -> Unit,
        onDone: (urls: List<String>?, error: String?) -> Unit
    ) {
        executor.execute {
            try {
                val folder = FirebaseStorage.getInstance().reference.child("submissions/$uid/$draftId")
                val meta = StorageMetadata.Builder().setContentType("image/jpeg").build()
                val urls = mutableListOf<String>()
                files.forEachIndexed { i, file ->
                    main.post { onProgress(i, files.size) }
                    val ref = folder.child("photo_$i.jpg")
                    Tasks.await(ref.putBytes(PhotoFiles.compressForUpload(file), meta), 60, TimeUnit.SECONDS)
                    urls += Tasks.await(ref.downloadUrl, 30, TimeUnit.SECONDS).toString()
                }
                main.post {
                    onProgress(files.size, files.size)
                    onDone(urls, null)
                }
            } catch (e: Exception) {
                val cause = if (e is ExecutionException) e.cause ?: e else e
                val message = when {
                    cause is TimeoutException -> "Upload timed out. Check your internet and try again."
                    cause is StorageException && cause.errorCode == StorageException.ERROR_NOT_AUTHORIZED ->
                        "Upload not allowed. Check that you're logged in and the Storage rules are published."
                    cause is StorageException && cause.errorCode == StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                        "No internet connection. Try again."
                    else -> cause.localizedMessage ?: "Couldn't upload the photos. Try again."
                }
                main.post { onDone(null, message) }
            }
        }
    }

    /** Rough progress percentage for a progress bar. */
    fun percent(done: Int, total: Int): Int = if (total == 0) 0 else (done * 100.0 / total).roundToInt()
}
