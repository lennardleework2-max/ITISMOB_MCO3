package com.trashtotreasure.app

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.trashtotreasure.app.data.DummyData

class HelpActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_help)
        setupTopBar("Help")

        // FAQ rows: tap a question to show / hide the answer
        val container = findViewById<LinearLayout>(R.id.faqContainer)
        for ((question, answer) in DummyData.faqs) {
            val row = layoutInflater.inflate(R.layout.item_faq, container, false)
            val answerView = row.findViewById<TextView>(R.id.tvAnswer)
            row.findViewById<TextView>(R.id.tvQuestion).text = question
            answerView.text = answer
            row.setOnClickListener {
                answerView.visibility =
                    if (answerView.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
            container.addView(row)
        }

        findViewById<View>(R.id.btnContact).setOnClickListener {
            toast("Email us at support@trashtotreasure.ph")
        }
    }
}
