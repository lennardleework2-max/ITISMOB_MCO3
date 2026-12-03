package com.trashtotreasure.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.trashtotreasure.app.adapter.loadListingImage
import com.trashtotreasure.app.data.CartDatabase
import com.trashtotreasure.app.data.CatalogRepository
import com.trashtotreasure.app.data.Listing
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.data.peso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ProductDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_product_detail)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        val name = findViewById<TextView>(R.id.tvName)
        val details = findViewById<View>(R.id.listingDetails)
        val category = findViewById<View>(R.id.tvCategory)
        details.visibility = View.GONE
        category.visibility = View.GONE
        setCartButtonsEnabled(false)
        name.text = "Loading listing…"

        val id = intent.getStringExtra(EXTRA_ID)
        lifecycleScope.launch {
            try {
                val item = id?.let { CatalogRepository.listing(it) }
                if (item == null) {
                    name.text = "This listing is unavailable."
                } else {
                    bind(item)
                    category.visibility = View.VISIBLE
                    details.visibility = View.VISIBLE
                    setCartButtonsEnabled(true)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                name.text = "Couldn't load this listing."
            }
        }
    }

    private fun bind(item: Listing) {
        findViewById<ImageView>(R.id.ivIcon).loadListingImage(item.imageUrl, item.category)
        findViewById<TextView>(R.id.tvCategory).text = item.category
        findViewById<TextView>(R.id.tvName).text = item.name
        findViewById<TextView>(R.id.tvPrice).text = peso(item.price)
        findViewById<TextView>(R.id.tvCondition).text = item.condition
        findViewById<TextView>(R.id.tvLocation).text = item.location
        findViewById<TextView>(R.id.tvSeller).text = item.seller
        findViewById<TextView>(R.id.tvSellerInitial).text = item.seller.take(1)
        findViewById<TextView>(R.id.tvRating).text = "${item.rating} · ${item.sales} sales"
        findViewById<TextView>(R.id.tvDescription).text = item.description
        findViewById<View>(R.id.btnAddCart).setOnClickListener { addToCart(item, false) }
        findViewById<View>(R.id.btnBuy).setOnClickListener { addToCart(item, true) }
    }

    private fun addToCart(item: Listing, checkout: Boolean) {
        val uid = UserRepository.currentUid ?: return
        setCartButtonsEnabled(false)
        lifecycleScope.launch {
            try {
                CartDatabase.get(this@ProductDetailActivity).add(uid, item)
                if (checkout) startActivity(Intent(this@ProductDetailActivity, CheckoutActivity::class.java))
                else toast("Added to cart")
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalStateException) {
                toast(error.message ?: "Couldn't add this item.")
            } catch (_: Exception) {
                toast("Couldn't add this item.")
            } finally {
                setCartButtonsEnabled(true)
            }
        }
    }

    private fun setCartButtonsEnabled(enabled: Boolean) {
        findViewById<View>(R.id.btnAddCart).isEnabled = enabled
        findViewById<View>(R.id.btnBuy).isEnabled = enabled
    }

    companion object {
        private const val EXTRA_ID = "listing_id"

        fun intent(context: Context, id: String) =
            Intent(context, ProductDetailActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
