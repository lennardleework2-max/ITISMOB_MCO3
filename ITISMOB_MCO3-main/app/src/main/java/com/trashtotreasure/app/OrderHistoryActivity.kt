package com.trashtotreasure.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.trashtotreasure.app.data.OrdersRepository
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.data.peso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat

class OrderHistoryActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_order_history)
        setupTopBar("Order history")
        val uid = UserRepository.currentUid ?: run {
            finish()
            return
        }
        val list = findViewById<RecyclerView>(R.id.rvOrders)
        list.layoutManager = LinearLayoutManager(this)
        val status = findViewById<TextView>(R.id.tvOrderHistoryStatus)
        lifecycleScope.launch {
            try {
                val orders = OrdersRepository.history(uid)
                if (orders.isEmpty()) {
                    status.text = "You haven't placed any orders yet."
                } else {
                    status.visibility = View.GONE
                    list.adapter = OrderAdapter(orders)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status.text = "Couldn't load order history. Reopen it to try again."
            }
        }
    }

    private class OrderAdapter(private val orders: List<OrdersRepository.PastOrder>) :
        RecyclerView.Adapter<OrderAdapter.Row>() {

        class Row(view: View) : RecyclerView.ViewHolder(view) {
            val date: TextView = view.findViewById(R.id.tvOrderDate)
            val items: TextView = view.findViewById(R.id.tvOrderItems)
            val address: TextView = view.findViewById(R.id.tvOrderAddress)
            val total: TextView = view.findViewById(R.id.tvOrderTotal)
            val reference: TextView = view.findViewById(R.id.tvOrderReference)
        }

        private val dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)

        override fun getItemCount() = orders.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Row =
            Row(LayoutInflater.from(parent.context).inflate(R.layout.item_order, parent, false))

        override fun onBindViewHolder(row: Row, position: Int) {
            val order = orders[position]
            row.date.text = listOfNotNull(order.date?.let { dateFormat.format(it) }, order.status).joinToString(" · ")
            row.items.text = order.items.joinToString("\n").ifBlank { "Order items unavailable" }
            row.address.text = order.address
            row.address.visibility = if (order.address.isBlank()) View.GONE else View.VISIBLE
            row.total.text = peso(order.total)
            row.reference.text = "Order ${order.id.take(8).uppercase()}"
        }
    }
}
