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

data class Listing(
    val id: Int,
    val name: String,
    val price: Int,
    val condition: String,
    val location: String,
    val category: String,
    val seller: String,
    val rating: Double,
    val sales: Int,
    val iconRes: Int,
    val description: String
)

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

data class Reward(val name: String, val detail: String, val cost: Int, val iconRes: Int)

data class Guide(val title: String, val isVideo: Boolean, val minutes: Int, val category: String, val body: String)

data class Comment(val name: String, val text: String, val time: String)

object DummyData {

    const val USER_NAME = "Lennard"
    const val USER_FULL_NAME = "Lennard Lee"
    const val USER_EMAIL = "lennard@email.com"
    const val REFERRAL_CODE = "LENNARD-T2T"
    const val ADDRESS = "2401 Taft Ave, Malate, Manila"

    /** Simulated eco-points balance (not connected to any pay channel). */
    var points = 1240

    val monthLabels = listOf("May", "Jun", "Jul", "Aug", "Sep", "Oct")
    val monthlyPoints = listOf(120, 200, 90, 260, 310, 380)

    val listings = listOf(
        Listing(1, "iPhone 11 · 64GB", 8500, "Good", "Malate, Manila", "Electronics", "Bea T.", 4.9, 41,
            R.drawable.ic_phone, "Battery health 81%. Minor scuffs on the frame, no screen scratches. Comes with case and cable."),
        Listing(2, "Denim Jacket (M)", 650, "Like new", "Quezon City", "Clothing", "Maxine C.", 4.8, 27,
            R.drawable.ic_shirt, "Light-wash denim jacket. Worn twice, no stains or tears."),
        Listing(3, "Wireless Headphones", 1200, "Good", "Makati", "Electronics", "Paula S.", 4.7, 18,
            R.drawable.ic_headphones, "Over-ear Bluetooth headphones with about 20 hours of battery."),
        Listing(4, "Upcycled Tote Bag", 380, "New", "Taft, Manila", "Upcycled", "ReThread Studio", 5.0, 64,
            R.drawable.ic_tag, "Handmade from old jeans and canvas offcuts. One of a kind."),
        Listing(5, "Laptop · 8GB RAM", 14500, "Fair", "Dasmariñas, Cavite", "Electronics", "Arcie P.", 4.6, 9,
            R.drawable.ic_laptop, "14-inch laptop, Core i5, 256GB SSD. Works perfectly."),
        Listing(6, "Linen Button-down", 420, "Like new", "Pasig", "Clothing", "Francheska C.", 4.9, 33,
            R.drawable.ic_shirt, "Breathable beige linen shirt, size L.")
    )

    /** Shopping cart (pre-filled so the screen shows content). */
    val cart: MutableList<Listing> = mutableListOf(listings[1], listings[3])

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

    val rewards = listOf(
        Reward("GCash ₱50", "E-wallet credit", 500, R.drawable.ic_wallet),
        Reward("Load ₱30", "Smart · Globe · DITO", 300, R.drawable.ic_sim),
        Reward("Shopee ₱100", "Shopping voucher", 900, R.drawable.ic_cart),
        Reward("GrabFood ₱75", "Food voucher", 700, R.drawable.ic_food)
    )

    val guides = listOf(
        Guide("How to submit your first item", true, 3, "Tutorial",
            "Take at least two clear photos in good lighting. Pick the item type and category, and be honest " +
                "about the condition. Our AI check compares your photos with your details. Then choose a route " +
                "and book a pickup."),
        Guide("What counts as e-waste?", false, 4, "E-waste",
            "E-waste is any old device with a plug, battery or circuit board: phones, chargers, laptops, " +
                "earphones and small appliances. Before submitting, back up your files and do a factory reset."),
        Guide("The true cost of fast fashion", false, 5, "Fashion",
            "Most clothes are worn only a few times before being thrown away. Reselling, donating or upcycling " +
                "them keeps them out of landfills."),
        Guide("3 easy upcycling ideas for old shirts", true, 6, "Upcycling",
            "Turn old shirts into tote bags, cleaning rags or pillow covers. All you need is scissors and a little patience.")
    )

    val comments = mutableListOf(
        Comment("Bea T.", "Really helpful! I didn't know chargers count as e-waste.", "2d"),
        Comment("Arcie P.", "Just submitted my old phone. The pickup was so easy.", "5d")
    )

    val faqs = listOf(
        "Is the pickup free?" to "Yes. During the prototype, all pickups are free.",
        "How do eco-points work?" to "You earn points when your item is processed. Points are simulated in this prototype.",
        "Can I cancel a pickup?" to "Yes. Go to Activity, open the item, and tap Cancel pickup while it is still pending.",
        "Where do my items go?" to "To partner recyclers, resellers, charities and upcycling workshops."
    )

    fun peso(amount: Int): String = "₱" + String.format("%,d", amount)
}
