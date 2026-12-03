package com.trashtotreasure.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Entity(tableName = "cart_items", primaryKeys = ["userId", "listingId"])
data class CartItem(
    val userId: String,
    val listingId: String,
    val name: String,
    val price: Long,
    val condition: String,
    val seller: String,
    val category: String,
    val imageUrl: String?
)

// The cart stays locked to this checkout until its Firestore transaction is confirmed.
@Entity(tableName = "pending_checkout")
data class PendingCheckout(
    @PrimaryKey val userId: String,
    val orderId: String,
    val address: String,
    val saveAddress: Boolean,
    val express: Boolean,
    val paymentMethod: String
) {
    val shippingFee: Long get() = if (express) 120 else 50
}

@Dao
interface CartDao {
    @Query("SELECT * FROM cart_items WHERE userId = :uid ORDER BY name, listingId")
    fun observeItems(uid: String): Flow<List<CartItem>>

    @Query("SELECT * FROM cart_items WHERE userId = :uid ORDER BY name, listingId")
    suspend fun items(uid: String): List<CartItem>

    @Query("SELECT * FROM pending_checkout WHERE userId = :uid")
    suspend fun pending(uid: String): PendingCheckout?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: CartItem)

    @Insert
    suspend fun insertPending(checkout: PendingCheckout)

    @Query("DELETE FROM cart_items WHERE userId = :uid AND listingId = :listingId")
    suspend fun remove(uid: String, listingId: String)

    @Query("DELETE FROM cart_items WHERE userId = :uid")
    suspend fun clear(uid: String)

    @Query("DELETE FROM pending_checkout WHERE userId = :uid")
    suspend fun clearPending(uid: String)
}

@Database(entities = [CartItem::class, PendingCheckout::class], version = 1, exportSchema = false)
abstract class CartDatabase : RoomDatabase() {
    abstract fun cart(): CartDao

    suspend fun add(uid: String, listing: Listing) = withTransaction {
        check(cart().pending(uid) == null) { "Open your cart to finish the pending order." }
        cart().insert(
            CartItem(uid, listing.id, listing.name, listing.price, listing.condition,
                listing.seller, listing.category, listing.imageUrl)
        )
    }

    suspend fun remove(uid: String, listingId: String) = withTransaction {
        check(cart().pending(uid) == null) { "Open checkout to finish the pending order." }
        cart().remove(uid, listingId)
    }

    suspend fun prepareCheckout(
        uid: String,
        address: String,
        saveAddress: Boolean,
        express: Boolean,
        paymentMethod: String
    ): Pair<PendingCheckout, List<CartItem>> = withTransaction {
        val items = cart().items(uid)
        check(items.isNotEmpty()) { "Your cart is empty." }
        val pending = cart().pending(uid)
            ?: PendingCheckout(uid, UUID.randomUUID().toString(), address, saveAddress, express, paymentMethod)
                .also { cart().insertPending(it) }
        pending to items
    }

    suspend fun completeCheckout(checkout: PendingCheckout) = withTransaction<Unit> {
        val uid = checkout.userId
        if (cart().pending(uid)?.orderId == checkout.orderId) {
            cart().clear(uid)
            cart().clearPending(uid)
        }
    }

    companion object {
        @Volatile private var database: CartDatabase? = null

        fun get(context: Context): CartDatabase = database ?: synchronized(this) {
            database ?: Room.databaseBuilder(
                context.applicationContext, CartDatabase::class.java, "marketplace-cart.db"
            ).build().also { database = it }
        }
    }
}
