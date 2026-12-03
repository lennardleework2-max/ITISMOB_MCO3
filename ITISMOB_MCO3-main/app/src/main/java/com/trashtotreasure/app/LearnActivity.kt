package com.trashtotreasure.app

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.trashtotreasure.app.adapter.GuideAdapter
import com.trashtotreasure.app.data.CatalogRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class LearnActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_learn)
        setupTopBar("Learn")

        val feature = findViewById<View>(R.id.featured)
        val status = findViewById<TextView>(R.id.tvGuideStatus)
        val list = findViewById<RecyclerView>(R.id.rvGuides)
        list.layoutManager = LinearLayoutManager(this)
        lifecycleScope.launch {
            try {
                val guides = CatalogRepository.guides()
                if (guides.isEmpty()) {
                    status.text = "No guides are available yet."
                    return@launch
                }
                val featured = guides.firstOrNull { it.featured }
                if (featured != null) {
                    feature.visibility = View.VISIBLE
                    findViewById<TextView>(R.id.tvFeaturedCategory).text = featured.category
                    findViewById<TextView>(R.id.tvFeaturedTitle).text = featured.title
                    findViewById<ImageView>(R.id.ivFeatured).setImageResource(
                        if (featured.isVideo) R.drawable.ic_play else R.drawable.ic_book
                    )
                    feature.setOnClickListener {
                        startActivity(ArticleActivity.intent(this@LearnActivity, featured.id))
                    }
                }
                list.adapter = GuideAdapter(guides.filter { it.id != featured?.id }) { guide ->
                    startActivity(ArticleActivity.intent(this@LearnActivity, guide.id))
                }
                status.visibility = View.GONE
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status.text = "Couldn't load guides. Reopen Learn to try again."
            }
        }
    }
}
