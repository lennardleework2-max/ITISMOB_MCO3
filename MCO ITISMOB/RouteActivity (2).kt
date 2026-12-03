package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.trashtotreasure.app.data.Draft
import com.trashtotreasure.app.data.Route

/** Step 3 of 4: choose Recycle / Resale / Donate / Upcycle (+ price for Resale). */
class RouteActivity : AppCompatActivity() {

    private val cards = mutableListOf<MaterialCardView>()
    private lateinit var priceLayout: TextInputLayout
    private lateinit var priceInput: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_route)
        setupTopBar("Choose a route", "3 of 4")

        if (Draft.aiResult?.passed != true || Draft.photoUrls.isEmpty()) {
            toast("Run the AI check first")
            finish()
            return
        }

        val suggested = Draft.suggestedRoute()
        findViewById<TextView>(R.id.tvSuggestion).text =
            "AI suggests ${suggested.label}: ${Draft.suggestionReason()}"

        priceLayout = findViewById(R.id.tilPrice)
        priceInput = findViewById(R.id.etPrice)
        Draft.price?.let { if (savedInstanceState == null) priceInput.setText(formatPrice(it)) }
        priceInput.setOnFocusChangeListener { _, _ -> priceLayout.error = null }

        val container = findViewById<LinearLayout>(R.id.routesContainer)
        for (route in Route.values()) {
            val card = layoutInflater.inflate(R.layout.item_route, container, false) as MaterialCardView
            card.findViewById<ImageView>(R.id.ivIcon).setImageResource(route.iconRes)
            card.findViewById<TextView>(R.id.tvTitle).text = route.label
            card.findViewById<TextView>(R.id.tvDesc).text = route.description
            card.findViewById<TextView>(R.id.tvPoints).text = "+${route.points} eco-points"
            if (route == suggested) {
                card.findViewById<View>(R.id.tvBadge).visibility = View.VISIBLE
            }
            card.setOnClickListener {
                Draft.route = route
                highlightSelected()
            }
            container.addView(card)
            cards.add(card)
        }
        highlightSelected()

        findViewById<View>(R.id.btnContinue).setOnClickListener { goNext() }
    }

    /** Green border + check icon on the selected route; price field only for Resale. */
    private fun highlightSelected() {
        Route.values().forEachIndexed { i, route ->
            val selected = route == Draft.route
            cards[i].strokeColor = color(if (selected) R.color.primary else R.color.line)
            cards[i].strokeWidth = dp(if (selected) 2 else 1)
            cards[i].findViewById<View>(R.id.ivSelected).visibility = if (selected) View.VISIBLE else View.INVISIBLE
        }
        priceLayout.visibility = if (Draft.route == Route.RESALE) View.VISIBLE else View.GONE
    }

    private fun goNext() {
        if (Draft.route == Route.RESALE) {
            val price = priceInput.text.toString().replace(",", "").trim().toDoubleOrNull()
            when {
                price == null || price <= 0 -> {
                    priceLayout.error = "Enter an asking price"
                    priceInput.requestFocus()
                    return
                }
                price > MAX_PRICE -> {
                    priceLayout.error = "Price must be ₱${String.format("%,d", MAX_PRICE.toLong())} or less"
                    return
                }
            }
            priceLayout.error = null
            Draft.price = Math.round(price!! * 100) / 100.0
        } else {
            Draft.price = null
        }
        startActivity(Intent(this, SchedulePickupActivity::class.java))
    }

    private fun formatPrice(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    companion object {
        private const val MAX_PRICE = 500_000.0
    }
}
