package com.trashtotreasure.app

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.trashtotreasure.app.data.Draft
import com.trashtotreasure.app.data.DummyData
import com.trashtotreasure.app.data.Submission

/**
 * Step 4 of 4: book a home pickup.
 * Following our adviser's feedback, there is no courier (Lalamove / Grab) integration.
 * The user just picks a date and time, and the "pickup team" handles it.
 */
class SchedulePickupActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_schedule_pickup)
        setupTopBar("Pickup", "4 of 4")

        findViewById<TextView>(R.id.tvSumItem).text = Draft.name
        findViewById<TextView>(R.id.tvSumRoute).text = Draft.route.label
        findViewById<TextView>(R.id.tvSumPoints).text = "+${Draft.route.points} eco-points"

        findViewById<View>(R.id.btnConfirm).setOnClickListener { confirm() }
    }

    private fun confirm() {
        val date = findViewById<Chip>(findViewById<ChipGroup>(R.id.chipsDate).checkedChipId).text.toString()
        val time = findViewById<Chip>(findViewById<ChipGroup>(R.id.chipsTime).checkedChipId).text.toString()

        // Add the new item to the top of the Activity list
        DummyData.submissions.add(
            0,
            Submission(
                id = (DummyData.submissions.maxOfOrNull { it.id } ?: 0) + 1,
                name = Draft.name,
                category = (if (Draft.isFashion) "Fashion · " else "Electronics · ") + Draft.category,
                route = Draft.route,
                stage = 1,
                date = "Today",
                pickupDate = date,
                pickupTime = time,
                partner = "Assigned after pickup",
                co2 = 3.0,
                kg = 0.4,
                iconRes = if (Draft.isFashion) R.drawable.ic_shirt else R.drawable.ic_phone
            )
        )

        startActivity(
            SuccessActivity.intent(
                this,
                title = "Pickup booked!",
                message = "We'll pick up your item on $date, $time.",
                badge = "+${Draft.route.points} eco-points once processed",
                primaryLabel = "Track my item",
                primaryTab = R.id.nav_activity
            )
        )
    }
}
