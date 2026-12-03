package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.trashtotreasure.app.adapter.CartAdapter
import com.trashtotreasure.app.data.CartDatabase
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.data.peso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class CartActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cart)
        setupTopBar("My cart")
        val uid = UserRepository.currentUid ?: run {
            finish()
            return
        }
        val db = CartDatabase.get(this)
        val cartAdapter = CartAdapter { item ->
            lifecycleScope.launch {
                try {
                    db.remove(uid, item.listingId)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: IllegalStateException) {
                    toast(error.message ?: "Couldn't remove this item.")
                } catch (_: Exception) {
                    toast("Couldn't remove this item.")
                }
            }
        }
        val list = findViewById<RecyclerView>(R.id.rvCart).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = cartAdapter
        }
        val summary = findViewById<View>(R.id.summary)
        val emptyState = findViewById<View>(R.id.emptyState)
        summary.visibility = View.GONE
        emptyState.visibility = View.GONE
        list.visibility = View.GONE
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                db.cart().observeItems(uid).collect { items ->
                    cartAdapter.update(items)
                    list.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
                    emptyState.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    summary.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
                    findViewById<TextView>(R.id.tvSubtotal).text = peso(items.sumOf { it.price })
                }
            }
        }
        findViewById<View>(R.id.btnCheckout).setOnClickListener {
            startActivity(Intent(this, CheckoutActivity::class.java))
        }
    }
}
