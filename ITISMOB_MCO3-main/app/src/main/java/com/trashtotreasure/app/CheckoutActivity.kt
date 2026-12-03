package com.trashtotreasure.app

import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.firebase.firestore.ListenerRegistration
import com.trashtotreasure.app.data.CartDatabase
import com.trashtotreasure.app.data.PendingCheckout
import com.trashtotreasure.app.data.OrdersRepository
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.data.peso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class CheckoutActivity : AppCompatActivity() {

    private lateinit var db: CartDatabase
    private lateinit var address: EditText
    private lateinit var saveAddress: CheckBox
    private lateinit var shipping: RadioGroup
    private lateinit var payment: RadioGroup
    private lateinit var placeOrder: TextView
    private lateinit var status: TextView
    private var userListener: ListenerRegistration? = null
    private var pending: PendingCheckout? = null
    private var itemCount = 0
    private var subtotal = 0L
    private var allowAddressPrefill = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_checkout)
        setupTopBar("Checkout")
        val uid = UserRepository.currentUid ?: run {
            finish()
            return
        }
        db = CartDatabase.get(this)
        address = findViewById(R.id.etDeliveryAddress)
        saveAddress = findViewById(R.id.cbSaveAddress)
        shipping = findViewById(R.id.rgShipping)
        payment = findViewById(R.id.rgPayment)
        placeOrder = findViewById(R.id.btnPlaceOrder)
        status = findViewById(R.id.tvOrderStatus)
        allowAddressPrefill = savedInstanceState?.getBoolean("allowAddressPrefill", true) ?: true
        address.doAfterTextChanged { allowAddressPrefill = false }
        shipping.setOnCheckedChangeListener { _, _ -> updateTotals() }
        placeOrder.setOnClickListener { placeOrder(uid) }
        updateTotals()
        setBusy(true)
        status.text = "Loading your cart…"

        lifecycleScope.launch {
            try {
                val items = db.cart().items(uid)
                itemCount = items.size
                subtotal = items.sumOf { it.price }
                pending = db.cart().pending(uid)
                pending?.let { showPending(it) }
                updateTotals()
                status.text = when {
                    pending != null -> "Retry to finish your pending order."
                    itemCount == 0 -> "Your cart is empty."
                    else -> ""
                }
                val recipient = findViewById<TextView>(R.id.tvRecipient)
                userListener = UserRepository.listenToCurrentUser { user ->
                    if (user == null || isDestroyed) return@listenToCurrentUser
                    recipient.text = user.username
                    recipient.visibility = if (user.username.isBlank()) View.GONE else View.VISIBLE
                    if (allowAddressPrefill && user.address.isNotBlank()) address.setText(user.address)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status.text = "Couldn't load your cart. Reopen checkout to try again."
            } finally {
                setBusy(false)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("allowAddressPrefill", allowAddressPrefill)
    }

    override fun onDestroy() {
        userListener?.remove()
        super.onDestroy()
    }

    private fun placeOrder(uid: String) {
        val deliveryAddress = address.text.toString().trim()
        if (deliveryAddress.isBlank()) {
            address.error = "Enter a delivery address"
            address.requestFocus()
            return
        }
        val express = shipping.checkedRadioButtonId == R.id.rbExpress
        val method = findViewById<RadioButton>(payment.checkedRadioButtonId).text.toString()
        val save = saveAddress.isChecked
        setBusy(true)
        status.text = "Placing your order…"
        lifecycleScope.launch {
            try {
                val (checkout, items) = db.prepareCheckout(uid, deliveryAddress, save, express, method)
                pending = checkout
                showPending(checkout)
                OrdersRepository.place(checkout, items)
                db.completeCheckout(checkout)
                startActivity(
                    SuccessActivity.intent(
                        this@CheckoutActivity,
                        title = "Order placed!",
                        message = "You can find this order under Profile → Order history.",
                        badge = "+${OrdersRepository.PURCHASE_POINTS} eco-points for buying pre-loved",
                        primaryLabel = "Keep shopping",
                        primaryTab = R.id.nav_shop
                    )
                )
                finish()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status.text = "Couldn't confirm the order. Try again when you're online."
                setBusy(false)
            }
        }
    }

    private fun showPending(checkout: PendingCheckout) {
        address.setText(checkout.address)
        saveAddress.isChecked = checkout.saveAddress
        shipping.check(if (checkout.express) R.id.rbExpress else R.id.rbStandard)
        val paymentId = when (checkout.paymentMethod) {
            "Apple Pay" -> R.id.rbApple
            "Credit / Debit card" -> R.id.rbCard
            else -> R.id.rbGcash
        }
        payment.check(paymentId)
    }

    private fun setBusy(busy: Boolean) {
        val editable = !busy && pending == null
        address.isEnabled = editable
        saveAddress.isEnabled = editable
        for (group in listOf(shipping, payment)) {
            for (index in 0 until group.childCount) group.getChildAt(index).isEnabled = editable
        }
        placeOrder.isEnabled = !busy && itemCount > 0
        placeOrder.text = if (pending == null) "Place order" else "Retry order"
    }

    private fun updateTotals() {
        val fee = if (shipping.checkedRadioButtonId == R.id.rbExpress) 120L else 50L
        findViewById<TextView>(R.id.tvItemsLabel).text = "Items ($itemCount)"
        findViewById<TextView>(R.id.tvSubtotal).text = peso(subtotal)
        findViewById<TextView>(R.id.tvShipping).text = peso(fee)
        findViewById<TextView>(R.id.tvTotal).text = peso(subtotal + fee)
    }
}
