package com.trashtotreasure.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.trashtotreasure.app.data.DummyData

/** "Product Story": where the item is now and its environmental impact. */
class ItemStoryActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_item_story)
        setupTopBar("Item story")

        val id = intent.getIntExtra(EXTRA_ID, 1)
        val item = DummyData.submissions.firstOrNull { it.id == id }
        if (item == null) {
            finish()
            return
        }

        findViewById<ImageView>(R.id.ivIcon).setImageResource(item.iconRes)
        findViewById<TextView>(R.id.tvName).text = item.name
        findViewById<TextView>(R.id.tvCategory).text = item.category
        findViewById<TextView>(R.id.tvStatus).showStatus(item.status)
        findViewById<TextView>(R.id.tvCo2).text = "${item.co2} kg"
        findViewById<TextView>(R.id.tvKg).text = "${item.kg} kg"
        findViewById<TextView>(R.id.tvPts).text = "+${item.points}"
        findViewById<TextView>(R.id.tvPickupWhen).text = "${item.pickupDate} · ${item.pickupTime}"
        findViewById<TextView>(R.id.tvPickupWhere).text = DummyData.ADDRESS
        findViewById<TextView>(R.id.tvPartner).text = item.partner

        // Journey timeline: steps up to item.stage are done (green)
        val steps = listOf(
            "Submitted" to "${item.date} · Passed the AI check",
            "Pickup scheduled" to "${item.pickupDate} · ${item.pickupTime}",
            "Picked up" to "Collected by our pickup team",
            "At partner" to item.partner,
            item.route.doneLabel to "Impact added to your profile"
        )
        val timeline = findViewById<LinearLayout>(R.id.timeline)
        steps.forEachIndexed { i, (title, detail) ->
            val row = layoutInflater.inflate(R.layout.item_timeline, timeline, false)
            row.findViewById<TextView>(R.id.tvTitle).text = title
            row.findViewById<TextView>(R.id.tvSub).text = detail
            if (i <= item.stage) {
                row.findViewById<View>(R.id.dot).setBackgroundResource(R.drawable.bg_dot_done)
            } else {
                row.findViewById<View>(R.id.ivDot).visibility = View.INVISIBLE
                row.findViewById<TextView>(R.id.tvTitle).setTextColor(color(R.color.faint))
            }
            if (i == steps.lastIndex) row.findViewById<View>(R.id.line).visibility = View.INVISIBLE
            timeline.addView(row)
        }

        // Pending pickups can be cancelled
        if (item.status == "Pending") {
            val cancel = findViewById<View>(R.id.btnCancel)
            cancel.visibility = View.VISIBLE
            cancel.setOnClickListener {
                MaterialAlertDialogBuilder(this)
                    .setTitle("Cancel this pickup?")
                    .setNegativeButton("No", null)
                    .setPositiveButton("Yes, cancel") { _, _ ->
                        DummyData.submissions.remove(item)
                        toast("Pickup cancelled")
                        finish()
                    }
                    .show()
            }
        }
    }

    companion object {
        private const val EXTRA_ID = "submission_id"
        fun intent(context: Context, id: Int) =
            Intent(context, ItemStoryActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
