package com.trashtotreasure.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.trashtotreasure.app.data.DummyData

class ProductDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_product_detail)

        val id = intent.getIntExtra(EXTRA_ID, 1)
        val item = DummyData.listings.first { it.id == id }

        findViewById<ImageView>(R.id.ivIcon).setImageResource(item.iconRes)
        findViewById<TextView>(R.id.tvCategory).text = item.category
        findViewById<TextView>(R.id.tvName).text = item.name
        findViewById<TextView>(R.id.tvPrice).text = DummyData.peso(item.price)
        findViewById<TextView>(R.id.tvCondition).text = "${item.condition} condition"
        findViewById<TextView>(R.id.tvLocation).text = item.location
        findViewById<TextView>(R.id.tvSeller).text = item.seller
        findViewById<TextView>(R.id.tvSellerInitial).text = item.seller.take(1)
        findViewById<TextView>(R.id.tvRating).text = "${item.rating} · ${item.sales} sales"
        findViewById<TextView>(R.id.tvDescription).text = item.description

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnAddCart).setOnClickListener {
            if (!DummyData.cart.contains(item)) DummyData.cart.add(item)
            toast("Added to cart")
        }
        findViewById<View>(R.id.btnBuy).setOnClickListener {
            if (!DummyData.cart.contains(item)) DummyData.cart.add(item)
            startActivity(Intent(this, CheckoutActivity::class.java))
        }
    }

    companion object {
        private const val EXTRA_ID = "listing_id"
        fun intent(context: Context, id: Int) =
            Intent(context, ProductDetailActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
