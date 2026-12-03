package com.trashtotreasure.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.trashtotreasure.app.R

/**
 * Loads the rewards catalog from the Firestore "rewards" collection.
 * If the collection is empty (first run), it seeds the default rewards below.
 *
 * NOTE: the final security rules make "rewards" read-only, so make sure the seed has
 * happened (open the Rewards screen once) BEFORE publishing firestore.rules.
 */
object RewardsRepository {

    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    private const val REWARDS = "rewards"

    /** A reward plus its Firestore document id (needed when saving a redemption). */
    data class RewardOption(val id: String, val reward: Reward)

    /** Default catalog. icon is a key, turned into a drawable by [iconFor]. */
    private data class Seed(val id: String, val name: String, val detail: String, val cost: Long, val icon: String, val order: Long)

    private val defaults = listOf(
        Seed("gcash50", "GCash ₱50", "E-wallet credit", 500, "wallet", 1),
        Seed("load30", "Load ₱30", "Smart · Globe · DITO", 300, "sim", 2),
        Seed("shopee100", "Shopee ₱100", "Shopping voucher", 900, "cart", 3),
        Seed("lazada100", "Lazada ₱100", "Shopping voucher", 900, "cart", 4),
        Seed("grabfood75", "GrabFood ₱75", "Food voucher", 700, "food", 5),
        Seed("ecobrand15", "15% off eco brands", "Partner discount", 400, "tag", 6)
    )

    /** Firestore stores a short key; the app maps it to one of its icons. */
    private fun iconFor(key: String?): Int = when (key) {
        "wallet" -> R.drawable.ic_wallet
        "sim" -> R.drawable.ic_sim
        "cart" -> R.drawable.ic_cart
        "food" -> R.drawable.ic_food
        "tag" -> R.drawable.ic_tag
        else -> R.drawable.ic_gift
    }

    private fun Seed.toOption() = RewardOption(id, Reward(name, detail, cost.toInt(), iconFor(icon)))

    /**
     * onResult always gets a list: from Firestore if possible, otherwise the defaults
     * (e.g. offline), so the screen is never empty.
     */
    fun loadRewards(onResult: (List<RewardOption>) -> Unit) {
        db.collection(REWARDS).orderBy("order").get()
            .addOnSuccessListener { result ->
                if (result.isEmpty) {
                    seedDefaults()
                    onResult(defaults.map { it.toOption() })
                } else {
                    onResult(result.documents.map { doc ->
                        RewardOption(
                            doc.id,
                            Reward(
                                doc.getString("name") ?: "Reward",
                                doc.getString("detail") ?: "",
                                (doc.getLong("cost") ?: 0L).toInt(),
                                iconFor(doc.getString("icon"))
                            )
                        )
                    })
                }
            }
            .addOnFailureListener { onResult(defaults.map { it.toOption() }) }
    }

    /** Writes the default catalog once. Ignored if the rules no longer allow it. */
    private fun seedDefaults() {
        val batch = db.batch()
        for (seed in defaults) {
            batch.set(db.collection(REWARDS).document(seed.id), mapOf(
                "name" to seed.name,
                "detail" to seed.detail,
                "cost" to seed.cost,
                "icon" to seed.icon,
                "order" to seed.order
            ))
        }
        batch.commit()
    }
}
