package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import coil.dispose
import coil.load
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.trashtotreasure.app.ai.AiRules
import com.trashtotreasure.app.data.Draft
import com.trashtotreasure.app.data.PhotoFiles
import java.io.File
import java.util.concurrent.Executors

/** Step 1 of 4: photos (in-app camera) and item details. */
class SubmitItemActivity : AppCompatActivity() {

    /** Views of one photo box. */
    private class Slot(
        val box: FrameLayout,
        val thumb: ImageView,
        val empty: View,
        val badge: TextView,
        val remove: View,
        val label: String
    )

    private lateinit var slots: List<Slot>
    private lateinit var categoryView: MaterialAutoCompleteTextView
    private var pendingSlot = 0
    private val io = Executors.newSingleThreadExecutor()

    private val takePhoto = registerForActivityResult(CameraActivity.TakePhoto()) { path ->
        if (path != null) setPhoto(pendingSlot, path)
    }

    private val pickFromGallery = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        val slot = pendingSlot
        io.execute {
            val file = PhotoFiles.copyFromUri(applicationContext, uri)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (file != null) setPhoto(slot, file.path) else toast("Couldn't open that photo")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_submit_item)
        setupTopBar("Submit an item", "1 of 4")

        if (savedInstanceState == null) Draft.reset() else pendingSlot = savedInstanceState.getInt(STATE_SLOT)

        slots = listOf(
            slot(R.id.photo1, R.id.photoThumb1, R.id.photoEmpty1, R.id.photoBadge1, R.id.photoRemove1, "Front"),
            slot(R.id.photo2, R.id.photoThumb2, R.id.photoEmpty2, R.id.photoBadge2, R.id.photoRemove2, "Back"),
            slot(R.id.photo3, R.id.photoThumb3, R.id.photoEmpty3, R.id.photoBadge3, R.id.photoRemove3, "Details")
        )
        slots.forEachIndexed { i, s ->
            s.box.clipToOutline = true // rounded corners on the thumbnail
            s.box.setOnClickListener { onSlotTapped(i) }
            s.remove.setOnClickListener { removePhoto(i) }
        }

        // Category dropdown changes with the item type
        categoryView = findViewById(R.id.actvCategory)
        val toggle = findViewById<MaterialButtonToggleGroup>(R.id.toggleType)
        Draft.isFashion = toggle.checkedButtonId == R.id.btnTypeFashion
        showCategories()
        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                Draft.isFashion = checkedId == R.id.btnTypeFashion
                showCategories()
            }
        }

        findViewById<View>(R.id.btnContinue).setOnClickListener { goNext() }
    }

    override fun onResume() {
        super.onResume()
        renderSlots() // shows "Retake" badges after a failed AI check
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_SLOT, pendingSlot)
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    private fun slot(box: Int, thumb: Int, empty: Int, badge: Int, remove: Int, label: String) =
        Slot(findViewById(box), findViewById(thumb), findViewById(empty), findViewById(badge), findViewById(remove), label)

    // ---------- photos ----------

    private fun onSlotTapped(i: Int) {
        pendingSlot = i
        val hasPhoto = Draft.localPhotos[i] != null
        val options = if (hasPhoto) arrayOf("Retake with camera", "Choose from gallery", "Remove photo")
        else arrayOf("Take photo", "Choose from gallery")
        MaterialAlertDialogBuilder(this)
            .setTitle("${slots[i].label} photo")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> takePhoto.launch(slots[i].label)
                    1 -> pickFromGallery.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                    2 -> removePhoto(i)
                }
            }
            .show()
    }

    private fun setPhoto(i: Int, path: String) {
        val old = Draft.localPhotos[i]
        if (old != null && old != path) File(old).delete()
        Draft.localPhotos[i] = path
        Draft.retakeSlots.remove(i)
        Draft.onPhotosChanged()
        renderSlot(i)
    }

    private fun removePhoto(i: Int) {
        Draft.localPhotos[i]?.let { File(it).delete() }
        Draft.localPhotos[i] = null
        Draft.retakeSlots.remove(i)
        Draft.onPhotosChanged()
        renderSlot(i)
    }

    private fun renderSlots() = slots.indices.forEach { renderSlot(it) }

    private fun renderSlot(i: Int) {
        val s = slots[i]
        val path = Draft.localPhotos[i]?.takeIf { File(it).exists() }
        if (path == null) {
            Draft.localPhotos[i] = null
            s.thumb.dispose()
            s.thumb.setImageDrawable(null)
            s.thumb.visibility = View.GONE
            s.empty.visibility = View.VISIBLE
            s.remove.visibility = View.GONE
            s.badge.visibility = View.GONE
            s.box.setBackgroundResource(R.drawable.bg_photo_slot)
        } else {
            s.thumb.load(File(path)) { crossfade(true) }
            s.thumb.visibility = View.VISIBLE
            s.empty.visibility = View.GONE
            s.remove.visibility = View.VISIBLE
            s.badge.visibility = if (i in Draft.retakeSlots) View.VISIBLE else View.GONE
            s.box.setBackgroundResource(R.drawable.bg_photo_added)
        }
    }

    // ---------- details ----------

    private fun showCategories() {
        val items = AiRules.categoriesFor(Draft.isFashion).toTypedArray()
        categoryView.setSimpleItems(items)
        val current = categoryView.text.toString()
        if (current !in items) categoryView.setText(items[0], false)
    }

    private fun goNext() {
        val nameInput = findViewById<TextInputEditText>(R.id.etName)
        val name = nameInput.text.toString().trim()
        val photoCount = Draft.photoSlots().size

        if (photoCount < Draft.MIN_PHOTOS) {
            toast("Take at least ${Draft.MIN_PHOTOS} photos (tap the boxes)")
            return
        }
        if (Draft.retakeSlots.isNotEmpty()) {
            toast("Retake the photos marked “Retake” first")
            return
        }
        if (name.isEmpty()) {
            nameInput.error = "Enter the item name"
            return
        }

        val conditions = findViewById<ChipGroup>(R.id.chipsCondition)
        Draft.name = name
        Draft.category = categoryView.text.toString()
        // A new type or category needs a new AI check (the old one compared other labels)
        if (Draft.aiCheckedFor != Draft.checkKey()) Draft.aiResult = null
        Draft.condition = findViewById<Chip>(conditions.checkedChipId).text.toString()
        Draft.description = findViewById<TextInputEditText>(R.id.etDescription).text.toString().trim()

        startActivity(Intent(this, ValidationActivity::class.java))
    }

    companion object {
        private const val STATE_SLOT = "pending_slot"
    }
}
