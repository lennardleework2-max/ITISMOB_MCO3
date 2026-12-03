package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.trashtotreasure.app.data.Draft

/** Step 1 of 4: photos and item details. */
class SubmitItemActivity : AppCompatActivity() {

    private val ewasteCategories = arrayOf("Phone", "Laptop", "Tablet", "Audio", "Chargers & cables", "Other")
    private val fashionCategories = arrayOf("Tops", "Pants", "Dresses", "Jackets", "Shoes", "Other")
    private var photosAdded = 0

    private lateinit var categoryView: MaterialAutoCompleteTextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_submit_item)
        setupTopBar("Submit an item", "1 of 4")
        Draft.isFashion = false

        // Photo boxes: tapping one pretends a photo was taken (no camera in the prototype)
        setupPhoto(R.id.photo1, R.id.photoIcon1, R.id.photoLabel1)
        setupPhoto(R.id.photo2, R.id.photoIcon2, R.id.photoLabel2)
        setupPhoto(R.id.photo3, R.id.photoIcon3, R.id.photoLabel3)

        // Category dropdown changes with the item type
        categoryView = findViewById(R.id.actvCategory)
        showCategories(ewasteCategories)
        findViewById<MaterialButtonToggleGroup>(R.id.toggleType)
            .addOnButtonCheckedListener { _, checkedId, isChecked ->
                if (isChecked) {
                    Draft.isFashion = checkedId == R.id.btnTypeFashion
                    showCategories(if (Draft.isFashion) fashionCategories else ewasteCategories)
                }
            }

        findViewById<View>(R.id.btnContinue).setOnClickListener { goNext() }
    }

    private fun setupPhoto(boxId: Int, iconId: Int, labelId: Int) {
        findViewById<View>(boxId).setOnClickListener { box ->
            if (box.isSelected) return@setOnClickListener
            box.isSelected = true
            box.setBackgroundResource(R.drawable.bg_photo_added)
            findViewById<ImageView>(iconId).setImageResource(R.drawable.ic_check_circle)
            findViewById<TextView>(labelId).text = "Added"
            photosAdded++
        }
    }

    private fun showCategories(items: Array<String>) {
        categoryView.setSimpleItems(items)
        categoryView.setText(items[0], false)
    }

    private fun goNext() {
        val nameInput = findViewById<TextInputEditText>(R.id.etName)
        val name = nameInput.text.toString().trim()

        if (photosAdded < 2) {
            toast("Add at least 2 photos (tap the boxes)")
            return
        }
        if (name.isEmpty()) {
            nameInput.error = "Enter the item name"
            return
        }

        val conditions = findViewById<ChipGroup>(R.id.chipsCondition)
        Draft.name = name
        Draft.category = categoryView.text.toString()
        Draft.condition = findViewById<Chip>(conditions.checkedChipId).text.toString()

        startActivity(Intent(this, ValidationActivity::class.java))
    }
}
