package com.trashtotreasure.app

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import coil.load
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import com.trashtotreasure.app.adapter.showFirstPhoto
import com.trashtotreasure.app.adapter.showSubmissionStatus
import com.trashtotreasure.app.data.SubmissionRecord
import com.trashtotreasure.app.data.SubmissionRepository
import com.trashtotreasure.app.data.SubmissionStages
import com.trashtotreasure.app.notify.PickupReminderWorker

/** "Product Story": where the item is now, its photos, pickup point and impact. Live from Firestore. */
class ItemStoryActivity : AppCompatActivity() {

    private var listener: ListenerRegistration? = null
    private var shownPoint: LatLng? = null
    private var shownPhotos: List<String>? = null
    private var busy = false

    private lateinit var id: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_item_story)
        setupTopBar("Item story")

        id = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        findViewById<View>(R.id.thumb).clipToOutline = true
        findViewById<View>(R.id.mapCard).clipToOutline = true

        listener = SubmissionRepository.listen(id) { item, error ->
            if (isFinishing || isDestroyed) return@listen
            if (item == null) {
                toast(error ?: "Item not found")
                finish()
                return@listen
            }
            show(item)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        listener?.remove()
    }

    private fun show(item: SubmissionRecord) {
        findViewById<ImageView>(R.id.ivIcon).setImageResource(item.iconRes)
        findViewById<ImageView>(R.id.ivPhoto).showFirstPhoto(item.photoUrls)
        findViewById<TextView>(R.id.tvName).text = item.name
        findViewById<TextView>(R.id.tvCategory).text = "${item.categoryLabel} · ${item.condition}"
        findViewById<TextView>(R.id.tvStatus).showSubmissionStatus(item.status)
        findViewById<TextView>(R.id.tvCo2).text = "${item.co2} kg"
        findViewById<TextView>(R.id.tvKg).text = "${item.kg} kg"
        findViewById<TextView>(R.id.tvPts).text = "+${item.points}"
        findViewById<TextView>(R.id.tvPickupWhen).text = "${item.pickupDate} · ${item.pickupTime}"
        findViewById<TextView>(R.id.tvPickupWhere).text = item.address.ifBlank { "No address saved" }
        findViewById<TextView>(R.id.tvPartner).text = item.partner

        findViewById<TextView>(R.id.tvDescription).apply {
            val extra = listOfNotNull(
                item.description.takeIf { it.isNotBlank() },
                item.price?.let { "Asking price: ₱" + String.format("%,.2f", it) },
                item.notes.takeIf { it.isNotBlank() }?.let { "Pickup notes: $it" }
            )
            text = extra.joinToString("\n")
            visibility = if (extra.isEmpty()) View.GONE else View.VISIBLE
        }

        showPhotos(item.photoUrls)
        showMap(item)
        showTimeline(item)
        showActions(item)
    }

    // ---------- photos ----------

    private fun showPhotos(urls: List<String>) {
        if (urls == shownPhotos) return // don't reload images on every status update
        shownPhotos = urls
        val row = findViewById<LinearLayout>(R.id.photosContainer)
        row.removeAllViews()
        findViewById<View>(R.id.photosScroll).visibility = if (urls.isEmpty()) View.GONE else View.VISIBLE
        for (url in urls) {
            val image = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(120), dp(120)).apply { marginEnd = dp(10) }
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundResource(R.drawable.bg_soft)
                clipToOutline = true
                contentDescription = "Item photo"
                load(url) { crossfade(true) }
                setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
            row.addView(image)
        }
    }

    // ---------- small map of the pickup point ----------

    private fun showMap(item: SubmissionRecord) {
        val card = findViewById<View>(R.id.mapCard)
        val lat = item.lat
        val lng = item.lng
        if (lat == null || lng == null) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE
        val point = LatLng(lat, lng)
        if (point == shownPoint) return
        shownPoint = point
        (supportFragmentManager.findFragmentById(R.id.mapPreview) as SupportMapFragment).getMapAsync { map ->
            map.clear()
            map.uiSettings.isMapToolbarEnabled = false
            map.addMarker(MarkerOptions().position(point).title("Pickup point"))
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, 16f))
            // Tap the map: open the spot in Google Maps
            map.setOnMapClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng(Pickup point)")))
            }
        }
    }

    // ---------- journey timeline ----------

    private fun showTimeline(item: SubmissionRecord) {
        fun at(stage: Int): String? = item.stageDates[stage]?.let { SubmissionRecord.shortDate(it) }

        val steps = mutableListOf(
            "Submitted" to "${at(0) ?: item.createdLabel} · ${item.aiSummary}",
            "Pickup scheduled" to "${item.pickupDate} · ${item.pickupTime}",
            "Picked up" to (at(2)?.let { "$it · Collected by our pickup team" } ?: "Our pickup team will collect it"),
            "At partner" to ((at(3)?.let { "$it · " } ?: "") + item.partner),
            item.route.doneLabel to (if (item.isCompleted) "${at(4)?.let { "$it · " } ?: ""}+${item.points} eco-points added"
            else "Impact added to your profile")
        )
        if (item.isCancelled) {
            steps.add("Cancelled" to (item.cancelledAt?.let { SubmissionRecord.shortDate(it) } ?: "Pickup cancelled"))
        }

        val timeline = findViewById<LinearLayout>(R.id.timeline)
        timeline.removeAllViews()
        steps.forEachIndexed { i, (title, detail) ->
            val row = layoutInflater.inflate(R.layout.item_timeline, timeline, false)
            val titleView = row.findViewById<TextView>(R.id.tvTitle)
            titleView.text = title
            row.findViewById<TextView>(R.id.tvSub).text = detail
            val cancelledRow = item.isCancelled && i == steps.lastIndex
            when {
                cancelledRow -> {
                    row.findViewById<View>(R.id.dot).apply {
                        setBackgroundResource(R.drawable.bg_dot_done)
                        backgroundTintList = ColorStateList.valueOf(color(R.color.error))
                    }
                    row.findViewById<ImageView>(R.id.ivDot).setImageResource(R.drawable.ic_close)
                    titleView.setTextColor(color(R.color.error))
                }
                i <= item.stage ->
                    row.findViewById<View>(R.id.dot).setBackgroundResource(R.drawable.bg_dot_done)
                else -> {
                    row.findViewById<View>(R.id.ivDot).visibility = View.INVISIBLE
                    titleView.setTextColor(color(R.color.faint))
                }
            }
            if (i == steps.lastIndex) row.findViewById<View>(R.id.line).visibility = View.INVISIBLE
            timeline.addView(row)
        }
    }

    // ---------- cancel + admin/demo ----------

    private fun showActions(item: SubmissionRecord) {
        val cancel = findViewById<MaterialButton>(R.id.btnCancel)
        cancel.visibility = if (item.canCancel) View.VISIBLE else View.GONE
        cancel.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Cancel this pickup?")
                .setMessage("We won't come for ${item.name} on ${item.pickupDate}.")
                .setNegativeButton("No", null)
                .setPositiveButton("Yes, cancel") { _, _ -> cancelPickup(item) }
                .show()
        }

        val advance = findViewById<MaterialButton>(R.id.btnAdvance)
        val canAdvance = !item.isCancelled && item.stage < SubmissionStages.COMPLETED
        advance.visibility = if (canAdvance) View.VISIBLE else View.GONE
        if (canAdvance) {
            val next = item.stage + 1
            val nextLabel = if (next == SubmissionStages.COMPLETED) item.route.doneLabel else SubmissionStages.statusFor(next)
            advance.text = "Demo: move to “$nextLabel”"
        }
        advance.isEnabled = !busy
        advance.setOnClickListener { advanceStage() }
    }

    private fun cancelPickup(item: SubmissionRecord) {
        if (busy) return
        busy = true
        SubmissionRepository.cancel(item.id) { error ->
            busy = false
            if (error != null) {
                toast(error)
            } else {
                PickupReminderWorker.cancel(this, item.id)
                toast("Pickup cancelled")
            }
        }
    }

    private fun advanceStage() {
        if (busy) return
        busy = true
        findViewById<View>(R.id.btnAdvance).isEnabled = false
        SubmissionRepository.advanceStage(id) { stage, error ->
            busy = false
            if (isFinishing || isDestroyed) return@advanceStage
            findViewById<View>(R.id.btnAdvance).isEnabled = true
            when {
                stage == null -> toast(error ?: "Couldn't update the status")
                stage == SubmissionStages.COMPLETED && error == null -> toast("Completed! Eco-points added")
                error != null -> toast("Completed, but points failed: $error")
                else -> toast("Status: ${SubmissionStages.statusFor(stage)}")
            }
        }
    }

    companion object {
        private const val EXTRA_ID = "submission_id"

        fun intent(context: Context, id: String) =
            Intent(context, ItemStoryActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
