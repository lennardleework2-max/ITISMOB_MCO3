package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.trashtotreasure.app.data.Draft

/**
 * Step 2 of 4: AI check.
 * Prototype only: no real AI is called, the results below are dummy results.
 */
class ValidationActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_validation)
        setupTopBar("AI check", "2 of 4")

        val checks = listOf(
            "Photo clarity" to "Photos are clear and well lit",
            "Details match photos" to "Condition looks \"${Draft.condition}\"",
            "Category confirmed" to "Looks like: ${Draft.category}"
        )
        val container = findViewById<LinearLayout>(R.id.checksContainer)
        for ((title, result) in checks) {
            val row = layoutInflater.inflate(R.layout.item_check, container, false)
            row.findViewById<TextView>(R.id.tvTitle).text = title
            row.findViewById<TextView>(R.id.tvSub).text = result
            container.addView(row)
        }

        findViewById<TextView>(R.id.tvNote).text =
            "We suggest: ${Draft.suggestedRoute().label}. You can still pick another route."

        findViewById<View>(R.id.btnRetake).setOnClickListener { finish() }
        findViewById<View>(R.id.btnContinue).setOnClickListener {
            Draft.route = Draft.suggestedRoute()
            startActivity(Intent(this, RouteActivity::class.java))
        }
    }
}
