package com.trashtotreasure.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Size
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.trashtotreasure.app.data.PhotoFiles
import java.io.File

/**
 * In-app camera (CameraX). Takes one photo, lets the user retake it, and returns the
 * JPEG path. Start it with CameraActivity.TakePhoto (see SubmitItemActivity).
 */
class CameraActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var reviewImage: ImageView
    private lateinit var captureBar: View
    private lateinit var reviewBar: View
    private lateinit var captureButton: View

    private var imageCapture: ImageCapture? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK
    private var capturedFile: File? = null
    private var accepted = false

    private val requestPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else showPermissionDenied()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_camera)

        previewView = findViewById(R.id.previewView)
        reviewImage = findViewById(R.id.ivReview)
        captureBar = findViewById(R.id.captureBar)
        reviewBar = findViewById(R.id.reviewBar)
        captureButton = findViewById(R.id.btnCapture)

        findViewById<TextView>(R.id.tvHint).text =
            "${intent.getStringExtra(EXTRA_LABEL) ?: "Photo"} · fill the frame, good light"
        findViewById<View>(R.id.btnClose).setOnClickListener { finish() }
        captureButton.setOnClickListener { takePhoto() }
        findViewById<View>(R.id.btnFlip).setOnClickListener {
            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK)
                CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
            startCamera()
        }
        findViewById<View>(R.id.btnRetake).setOnClickListener { retake() }
        findViewById<View>(R.id.btnUse).setOnClickListener { usePhoto() }

        savedInstanceState?.getString(STATE_FILE)?.let { path ->
            if (File(path).exists()) capturedFile = File(path)
        }

        if (hasCameraPermission()) startCamera() else requestPermission.launch(Manifest.permission.CAMERA)
        capturedFile?.let { showReview(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        capturedFile?.let { outState.putString(STATE_FILE, it.path) }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Photo taken but not used (user closed the camera): delete it.
        if (!accepted && !isChangingConfigurations) capturedFile?.delete()
    }

    private fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1600, 1200),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                            )
                        )
                        .build()
                )
                .setJpegQuality(90)
                .build()
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, selector, preview, capture)
                imageCapture = capture
            } catch (e: Exception) {
                if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                    // No front camera: go back to the rear one
                    lensFacing = CameraSelector.LENS_FACING_BACK
                    startCamera()
                } else {
                    toast("Couldn't open the camera")
                    finish()
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        captureButton.isEnabled = false
        val file = PhotoFiles.newFile(this)
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        capture.takePicture(options, ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    captureButton.isEnabled = true
                    capturedFile = file
                    showReview(file)
                }

                override fun onError(exception: ImageCaptureException) {
                    captureButton.isEnabled = true
                    file.delete()
                    toast("Couldn't take the photo. Try again.")
                }
            })
    }

    private fun showReview(file: File) {
        reviewImage.load(file)
        reviewImage.visibility = View.VISIBLE
        reviewBar.visibility = View.VISIBLE
        captureBar.visibility = View.GONE
    }

    private fun retake() {
        capturedFile?.delete()
        capturedFile = null
        reviewImage.setImageDrawable(null)
        reviewImage.visibility = View.GONE
        reviewBar.visibility = View.GONE
        captureBar.visibility = View.VISIBLE
    }

    private fun usePhoto() {
        val file = capturedFile ?: return
        accepted = true
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_PATH, file.path))
        finish()
    }

    private fun showPermissionDenied() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Camera permission needed")
            .setMessage("Trash to Treasure uses the camera to photograph your item for the AI check. " +
                "You can allow it in Settings.")
            .setNegativeButton("Close") { _, _ -> finish() }
            .setPositiveButton("Open settings") { _, _ ->
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null)))
                finish()
            }
            .setCancelable(false)
            .show()
    }

    /** launch("Front") -> path of the photo, or null if the user closed the camera. */
    class TakePhoto : ActivityResultContract<String, String?>() {
        override fun createIntent(context: Context, input: String): Intent =
            Intent(context, CameraActivity::class.java).putExtra(EXTRA_LABEL, input)

        override fun parseResult(resultCode: Int, intent: Intent?): String? =
            if (resultCode == Activity.RESULT_OK) intent?.getStringExtra(EXTRA_PATH) else null
    }

    companion object {
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_PATH = "path"
        private const val STATE_FILE = "captured_file"
    }
}
