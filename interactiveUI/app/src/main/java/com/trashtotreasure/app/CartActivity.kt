package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.trashtotreasure.app.adapter.CartAdapter
import com.trashtotreasure.app.data.DummyData

class CartActivity : AppCompatActivity() {

    private lateinit var adapter: CartAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cart)
        setupTopBar("My cart")

        adapter = CartAdapter(DummyData.cart) { position ->
            if (position >= 0) {
                DummyData.cart.removeAt(position)
                adapter.notifyItemRemoved(position)
                updateTotal()
            }
        }
        val rv = findViewById<RecyclerView>(R.id.rvCart)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        findViewById<View>(R.id.btnCheckout).setOnClickListener {
            startActivity(Intent(this, CheckoutActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        adapter.notifyDataSetChanged()
        updateTotal()
    }

    private fun updateTotal() {
        val empty = DummyData.cart.isEmpty()
        findViewById<View>(R.id.emptyState).visibility = if (empty) View.VISIBLE else View.GONE
        findViewById<View>(R.id.summary).visibility = if (empty) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvSubtotal).text = DummyData.peso(DummyData.cart.sumOf { it.price })
    }
}
