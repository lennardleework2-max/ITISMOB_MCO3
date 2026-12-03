package com.trashtotreasure.app.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.Date

object OrdersRepository {
    const val PURCHASE_POINTS = 20L
    private val db get() = FirebaseFirestore.getInstance()

    suspend fun place(checkout: PendingCheckout, items: List<CartItem>) {
        val uid = checkout.userId
        val order = db.collection("orders").document(checkout.orderId)
        val logId = "purchase-${checkout.orderId}"
        val user = db.collection(UserRepository.USERS).document(uid)
        val pointsEntry = user.collection(UserRepository.POINTS_LOG).document(logId)
        val subtotal = items.sumOf { it.price }
        val data = mapOf(
            "userId" to uid,
            "address" to checkout.address,
            "shippingMethod" to if (checkout.express) "Express" else "Standard",
            "paymentMethod" to checkout.paymentMethod,
            "paymentStatus" to "Simulated",
            "status" to "Placed",
            "items" to items.map {
                mapOf("listingId" to it.listingId, "name" to it.name, "price" to it.price)
            },
            "subtotal" to subtotal,
            "shippingFee" to checkout.shippingFee,
            "total" to subtotal + checkout.shippingFee,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.runTransaction { tx ->
            // The stable log also marks an order whose commit succeeded before the cart was cleared.
            if (!tx.get(pointsEntry).exists()) {
                PointsRepository.addPoints(tx, uid, PURCHASE_POINTS, PointsRules.REASON_PURCHASE, order.id, logId)
                tx.set(order, data)
                if (checkout.saveAddress) tx.update(user, "address", checkout.address)
            }
            Unit
        }.await()
    }

    data class PastOrder(
        val id: String,
        val items: List<String>,
        val address: String,
        val status: String,
        val total: Long,
        val date: Date?
    )

    suspend fun history(uid: String): List<PastOrder> =
        db.collection("orders").whereEqualTo("userId", uid).get().await().documents.map { doc ->
            val items = doc.get("items") as? List<*>
            PastOrder(
                doc.id,
                items.orEmpty().mapNotNull { (it as? Map<*, *>)?.get("name") as? String },
                doc.getString("address").orEmpty(), doc.getString("status") ?: "Placed",
                doc.getLong("total") ?: 0, doc.getTimestamp("createdAt")?.toDate()
            )
        }.sortedByDescending { it.date }
}
