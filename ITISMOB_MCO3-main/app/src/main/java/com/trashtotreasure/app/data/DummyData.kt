package com.trashtotreasure.app.data

import com.trashtotreasure.app.R

/*
 * Phase 2 prototype: everything here is DUMMY data kept in memory.
 * No backend, courier API or payment channel is connected.
 */

enum class Route(val label: String, val doneLabel: String, val description: String, val points: Int, val iconRes: Int) {
    RECYCLE("Recycle", "Recycled", "Old or broken items are safely recycled.", 80, R.drawable.ic_recycle),
    RESALE("Resale", "Resold", "Working items are sold to a new owner.", 120, R.drawable.ic_tag),
    DONATE("Donate", "Donated", "Usable items go to partner charities.", 100, R.drawable.ic_heart),
    UPCYCLE("Upcycle", "Upcycled", "Makers turn it into something new.", 90, R.drawable.ic_build)
}

data class Submission(
    val id: Int,
    val name: String,
    val category: String,
    val route: Route,
    val stage: Int, // 0 submitted, 1 pickup scheduled, 2 picked up, 3 at partner, 4 completed
    val date: String,
    val pickupDate: String,
    val pickupTime: String,
    val partner: String,
    val co2: Double,
    val kg: Double,
    val iconRes: Int
) {
    val points: Int get() = route.points

    /** Pending / Picked up / Processing / Completed */
    val status: String
        get() = when (stage) {
            0, 1 -> "Pending"
            2 -> "Picked up"
            3 -> "Processing"
            else -> "Completed"
        }
}

/** Shown on the Rewards screen; loaded from Firestore by RewardsRepository. */
data class Reward(val name: String, val detail: String, val cost: Int, val iconRes: Int)

object DummyData {

    const val ADDRESS = "2401 Taft Ave, Malate, Manila"

    val submissions = mutableListOf(
        Submission(1, "Old Android Phone", "Electronics · Phone", Route.RECYCLE, 1, "Oct 27",
            "Thu, Oct 29", "9:00 – 11:00 AM", "GreenLoop Recycling, Pasig", 3.2, 0.2, R.drawable.ic_phone),
        Submission(2, "Floral Summer Dress", "Fashion · Dress", Route.DONATE, 2, "Oct 22",
            "Sat, Oct 24", "1:00 – 3:00 PM", "Kapwa Closet Foundation, QC", 2.1, 0.4, R.drawable.ic_shirt),
        Submission(3, "Bluetooth Speaker", "Electronics · Audio", Route.RESALE, 3, "Oct 15",
            "Sat, Oct 17", "9:00 – 11:00 AM", "T2T Resale Partners, Makati", 4.5, 0.6, R.drawable.ic_headphones),
        Submission(4, "Old Jeans (2 pairs)", "Fashion · Pants", Route.UPCYCLE, 4, "Oct 02",
            "Mon, Oct 05", "3:00 – 5:00 PM", "ReThread Studio, Taft", 5.8, 1.2, R.drawable.ic_shirt)
    )

}
