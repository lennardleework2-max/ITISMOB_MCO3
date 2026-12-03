package com.trashtotreasure.app

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.trashtotreasure.app.adapter.GuideAdapter
import com.trashtotreasure.app.data.DummyData

/** List of guides and videos about e-waste, fashion and upcycling. */
class LearnActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_learn)
        setupTopBar("Learn")

        findViewById<View>(R.id.featured).setOnClickListener {
            startActivity(ArticleActivity.intent(this, 0))
        }

        val rv = findViewById<RecyclerView>(R.id.rvGuides)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = GuideAdapter(DummyData.guides) { index ->
            startActivity(ArticleActivity.intent(this, index))
        }
    }
}
