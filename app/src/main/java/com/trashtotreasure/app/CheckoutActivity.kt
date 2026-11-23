package com.trashtotreasure.app

import android.os.Bundle
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.trashtotreasure.app.data.DummyData

class CheckoutActivity : AppCompatActivity() {

    private var shippingFee = 50

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_checkout)
        setupTopBar("Checkout")

        findViewById<TextView>(R.id.tvAddress).text = DummyData.ADDRESS
        findViewById<View>(R.id.btnChangeAddress).setOnClickListener {
            toast("Address book is coming in the next phase")
        }

        findViewById<RadioGroup>(R.id.rgShipping).setOnCheckedChangeListener { _, checkedId ->
            shippingFee = if (checkedId == R.id.rbExpress) 120 else 50
            updateTotals()
        }
        updateTotals()

        findViewById<View>(R.id.btnPlaceOrder).setOnClickListener {
            DummyData.cart.clear()
            startActivity(
                SuccessActivity.intent(
                    this,
                    title = "Order placed!",
                    message = "Your pre-loved find is on its way. You'll get updates in your notifications.",
                    badge = "+20 eco-points for buying pre-loved",
                    primaryLabel = "Keep shopping",
                    primaryTab = R.id.nav_shop
                )
            )
            finish()
        }
    }

    private fun updateTotals() {
        val subtotal = DummyData.cart.sumOf { it.price }
        findViewById<TextView>(R.id.tvItemsLabel).text = "Items (${DummyData.cart.size})"
        findViewById<TextView>(R.id.tvSubtotal).text = DummyData.peso(subtotal)
        findViewById<TextView>(R.id.tvShipping).text = DummyData.peso(shippingFee)
        findViewById<TextView>(R.id.tvTotal).text = DummyData.peso(subtotal + shippingFee)
    }
}
