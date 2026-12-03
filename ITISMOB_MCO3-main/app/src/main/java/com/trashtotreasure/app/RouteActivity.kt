package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.trashtotreasure.app.data.Draft
import com.trashtotreasure.app.data.Route

/** Step 3 of 4: choose Recycle / Resale / Donate / Upcycle. */
class RouteActivity : AppCompatActivity() {

    private val cards = mutableListOf<MaterialCardView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_route)
        setupTopBar("Choose a route", "3 of 4")

        val container = findViewById<LinearLayout>(R.id.routesContainer)
        for (route in Route.values()) {
            val card = layoutInflater.inflate(R.layout.item_route, container, false) as MaterialCardView
            card.findViewById<ImageView>(R.id.ivIcon).setImageResource(route.iconRes)
            card.findViewById<TextView>(R.id.tvTitle).text = route.label
            card.findViewById<TextView>(R.id.tvDesc).text = route.description
            card.findViewById<TextView>(R.id.tvPoints).text = "+${route.points} eco-points"
            if (route == Draft.suggestedRoute()) {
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

        findViewById<View>(R.id.btnContinue).setOnClickListener {
            startActivity(Intent(this, SchedulePickupActivity::class.java))
        }
    }

    /** Green border + check icon on the selected route. */
    private fun highlightSelected() {
        Route.values().forEachIndexed { i, route ->
            val selected = route == Draft.route
            cards[i].strokeColor = color(if (selected) R.color.primary else R.color.line)
            cards[i].strokeWidth = dp(if (selected) 2 else 1)
            cards[i].findViewById<View>(R.id.ivSelected).visibility = if (selected) View.VISIBLE else View.INVISIBLE
        }
    }
}
