package com.trashtotreasure.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

/** Reusable confirmation screen (order placed, pickup booked…). */
class SuccessActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_success)

        findViewById<TextView>(R.id.tvTitle).text = intent.getStringExtra(EXTRA_TITLE)
        findViewById<TextView>(R.id.tvMessage).text = intent.getStringExtra(EXTRA_MESSAGE)

        val badge = intent.getStringExtra(EXTRA_BADGE)
        if (badge != null) {
            findViewById<TextView>(R.id.tvBadge).apply {
                text = badge
                visibility = View.VISIBLE
            }
        }

        val primaryTab = intent.getIntExtra(EXTRA_TAB, R.id.nav_home)
        findViewById<MaterialButton>(R.id.btnPrimary).apply {
            text = intent.getStringExtra(EXTRA_PRIMARY) ?: "Continue"
            setOnClickListener { goTo(primaryTab) }
        }
        findViewById<MaterialButton>(R.id.btnSecondary).setOnClickListener { goTo(R.id.nav_home) }

        // Back also returns to home instead of the finished flow.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goTo(R.id.nav_home)
        })
    }

    private fun goTo(tab: Int) {
        MainActivity.open(this, tab)
        finish()
    }

    companion object {
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_MESSAGE = "message"
        private const val EXTRA_BADGE = "badge"
        private const val EXTRA_PRIMARY = "primary"
        private const val EXTRA_TAB = "tab"

        fun intent(
            context: Context,
            title: String,
            message: String,
            badge: String?,
            primaryLabel: String,
            primaryTab: Int
        ): Intent = Intent(context, SuccessActivity::class.java)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_MESSAGE, message)
            .putExtra(EXTRA_BADGE, badge)
            .putExtra(EXTRA_PRIMARY, primaryLabel)
            .putExtra(EXTRA_TAB, primaryTab)
    }
}
