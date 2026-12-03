package com.trashtotreasure.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.trashtotreasure.app.data.Comment
import com.trashtotreasure.app.data.DummyData

/** Educational video / article with a comment section. */
class ArticleActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_article)

        val guide = DummyData.guides[intent.getIntExtra(EXTRA_INDEX, 0)]
        setupTopBar(if (guide.isVideo) "Video" else "Article")

        findViewById<ImageView>(R.id.ivHeroIcon)
            .setImageResource(if (guide.isVideo) R.drawable.ic_play else R.drawable.ic_book)
        findViewById<View>(R.id.btnPlay).setOnClickListener {
            if (guide.isVideo) toast("Video will play here in the final app")
        }
        findViewById<TextView>(R.id.tvCategory).text = guide.category
        findViewById<TextView>(R.id.tvTitle).text = guide.title
        findViewById<TextView>(R.id.tvMeta).text = (if (guide.isVideo) "Video" else "Article") + " · ${guide.minutes} min"
        findViewById<TextView>(R.id.tvBody).text = guide.body

        showComments()

        val input = findViewById<EditText>(R.id.etComment)
        findViewById<View>(R.id.btnSend).setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isNotEmpty()) {
                DummyData.comments.add(0, Comment("You", text, "now"))
                input.setText("")
                showComments()
            }
        }
    }

    private fun showComments() {
        val container = findViewById<LinearLayout>(R.id.commentsContainer)
        container.removeAllViews()
        findViewById<TextView>(R.id.tvCommentsTitle).text = "Comments (${DummyData.comments.size})"
        for (c in DummyData.comments) {
            val row = layoutInflater.inflate(R.layout.item_comment, container, false)
            row.findViewById<TextView>(R.id.tvAvatar).text = c.name.take(1)
            row.findViewById<TextView>(R.id.tvName).text = c.name
            row.findViewById<TextView>(R.id.tvTime).text = c.time
            row.findViewById<TextView>(R.id.tvText).text = c.text
            container.addView(row)
        }
    }

    companion object {
        private const val EXTRA_INDEX = "guide_index"
        fun intent(context: Context, index: Int) =
            Intent(context, ArticleActivity::class.java).putExtra(EXTRA_INDEX, index)
    }
}
