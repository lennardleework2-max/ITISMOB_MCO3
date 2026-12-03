package com.trashtotreasure.app

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat

/* Small helpers shared by all screens. */

/** Sets the title of the top bar and makes the back arrow close the screen. */
fun Activity.setupTopBar(title: String, step: String? = null) {
    findViewById<TextView>(R.id.tvTopTitle).text = title
    findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
    if (step != null) {
        val stepView = findViewById<TextView>(R.id.tvTopStep)
        stepView.text = step
        stepView.visibility = View.VISIBLE
    }
}

fun Context.toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

fun Context.color(res: Int): Int = ContextCompat.getColor(this, res)

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

/** Status pill: amber for Pending, green for everything else. */
fun TextView.showStatus(status: String) {
    text = status
    val pending = status == "Pending"
    setTextColor(context.color(if (pending) R.color.amber else R.color.primary))
    backgroundTintList = ColorStateList.valueOf(context.color(if (pending) R.color.amber_soft else R.color.mint))
}
