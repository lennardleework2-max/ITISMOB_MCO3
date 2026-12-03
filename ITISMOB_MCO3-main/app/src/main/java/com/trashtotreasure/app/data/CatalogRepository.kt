package com.trashtotreasure.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.trashtotreasure.app.R
import kotlinx.coroutines.tasks.await

data class Listing(
    val id: String,
    val name: String,
    val price: Long,
    val condition: String,
    val location: String,
    val category: String,
    val seller: String,
    val rating: Double,
    val sales: Long,
    val imageUrl: String?,
    val description: String,
    val featured: Boolean
)

data class Guide(
    val id: String,
    val title: String,
    val minutes: Long,
    val category: String,
    val body: String,
    val videoUrl: String?,
    val featured: Boolean
) {
    val isVideo: Boolean get() = !videoUrl.isNullOrBlank()
}

object CatalogRepository {
    private val db get() = FirebaseFirestore.getInstance()
    private val listings get() = db.collection("listings")
    private val guides get() = db.collection("guides")

    suspend fun listings(): List<Listing> =
        listings.get().await().documents.mapNotNull { it.toListing() }.sortedBy { it.name }

    suspend fun listing(id: String): Listing? = listings.document(id).get().await().toListing()

    suspend fun guides(): List<Guide> =
        guides.get().await().documents.sortedBy { it.getLong("order") ?: Long.MAX_VALUE }
            .mapNotNull { it.toGuide() }

    suspend fun guide(id: String): Guide? = guides.document(id).get().await().toGuide()

    fun comments(guideId: String) = guides.document(guideId).collection("comments")

    private fun DocumentSnapshot.toListing(): Listing? {
        val name = getString("name") ?: return null
        val price = getLong("price")?.takeIf { it >= 0 } ?: return null
        return Listing(
            id, name, price, getString("condition").orEmpty(), getString("location").orEmpty(),
            getString("category").orEmpty(), getString("seller").orEmpty(), getDouble("rating") ?: 0.0,
            getLong("sales") ?: 0, getString("imageUrl"), getString("description").orEmpty(),
            getBoolean("featured") == true
        )
    }

    private fun DocumentSnapshot.toGuide(): Guide? {
        val title = getString("title") ?: return null
        return Guide(
            id, title, getLong("minutes") ?: 0, getString("category").orEmpty(),
            getString("body").orEmpty(), getString("videoUrl"), getBoolean("featured") == true
        )
    }
}

fun listingIcon(category: String): Int = when (category) {
    "Electronics" -> R.drawable.ic_phone
    "Clothing" -> R.drawable.ic_shirt
    else -> R.drawable.ic_tag
}

fun peso(amount: Long): String = "₱" + String.format("%,d", amount)
