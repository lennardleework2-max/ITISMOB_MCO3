package com.trashtotreasure.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.trashtotreasure.app.data.CatalogRepository
import com.trashtotreasure.app.data.Guide
import com.trashtotreasure.app.data.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.DateFormat

class ArticleActivity : AppCompatActivity() {

    private var commentsListener: ListenerRegistration? = null
    private val commentDate = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_article)
        setupTopBar("Learn")
        val status = findViewById<TextView>(R.id.tvArticleStatus)
        val id = intent.getStringExtra(EXTRA_ID)
        lifecycleScope.launch {
            try {
                val guide = id?.let { CatalogRepository.guide(it) }
                if (guide == null) {
                    status.text = "This guide is unavailable."
                    return@launch
                }
                bind(guide)
                status.visibility = View.GONE
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status.text = "Couldn't load this guide."
            }
        }
    }

    override fun onDestroy() {
        commentsListener?.remove()
        super.onDestroy()
    }

    private fun bind(guide: Guide) {
        findViewById<TextView>(R.id.tvTopTitle).text = if (guide.isVideo) "Video" else "Article"
        findViewById<View>(R.id.articleContent).visibility = View.VISIBLE
        findViewById<View>(R.id.commentComposer).visibility = View.VISIBLE
        val play = findViewById<View>(R.id.btnPlay)
        findViewById<ImageView>(R.id.ivHeroIcon).setImageResource(
            if (guide.isVideo) R.drawable.ic_play else R.drawable.ic_book
        )
        play.isClickable = guide.isVideo
        play.isFocusable = guide.isVideo
        play.contentDescription = if (guide.isVideo) "Play on YouTube" else null
        guide.videoUrl?.takeIf { guide.isVideo }?.let { url ->
            play.setOnClickListener { openVideo(url) }
        }
        findViewById<TextView>(R.id.tvCategory).text = guide.category
        findViewById<TextView>(R.id.tvTitle).text = guide.title
        findViewById<TextView>(R.id.tvMeta).text = (if (guide.isVideo) "Video" else "Article") + " · ${guide.minutes} min"
        findViewById<TextView>(R.id.tvBody).text = guide.body

        val heading = findViewById<TextView>(R.id.tvCommentsTitle)
        commentsListener = CatalogRepository.comments(guide.id)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    heading.text = "Couldn't load comments."
                } else if (snapshot != null) {
                    heading.text = "Comments (${snapshot.size()})"
                    showComments(snapshot.documents)
                }
            }
        findViewById<View>(R.id.btnSend).setOnClickListener { postComment(guide.id) }
    }

    private fun openVideo(url: String) {
        val uri = Uri.parse(url)
        if (uri.scheme != "https" || uri.host !in setOf("www.youtube.com", "youtube.com", "youtu.be", "m.youtube.com")) {
            toast("This video link is unavailable.")
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            toast("Install YouTube or a browser to open this video.")
        }
    }

    private fun postComment(guideId: String) {
        val uid = UserRepository.currentUid ?: return
        val input = findViewById<EditText>(R.id.etComment)
        val text = input.text.toString().trim()
        if (text.isEmpty()) {
            input.error = "Enter a comment"
            return
        }
        val send = findViewById<View>(R.id.btnSend)
        send.isEnabled = false
        lifecycleScope.launch {
            try {
                val db = FirebaseFirestore.getInstance()
                val user = db.collection(UserRepository.USERS).document(uid)
                val comment = CatalogRepository.comments(guideId).document()
                db.runTransaction { tx ->
                    val name = tx.get(user).getString("username")
                    check(!name.isNullOrBlank()) { "Your profile is unavailable." }
                    tx.set(comment, mapOf(
                        "userId" to uid,
                        "username" to name,
                        "text" to text,
                        "createdAt" to FieldValue.serverTimestamp()
                    ))
                    Unit
                }.await()
                if (input.text.toString().trim() == text) input.setText("")
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                toast("Couldn't post your comment. Try again.")
            } finally {
                send.isEnabled = true
            }
        }
    }

    private fun showComments(documents: List<DocumentSnapshot>) {
        val container = findViewById<LinearLayout>(R.id.commentsContainer)
        container.removeAllViews()
        for (doc in documents) {
            val name = doc.getString("username") ?: "Member"
            val row = layoutInflater.inflate(R.layout.item_comment, container, false)
            row.findViewById<TextView>(R.id.tvAvatar).text = name.take(1).uppercase()
            row.findViewById<TextView>(R.id.tvName).text = name
            row.findViewById<TextView>(R.id.tvTime).text =
                doc.getTimestamp("createdAt")?.toDate()?.let { commentDate.format(it) }.orEmpty()
            row.findViewById<TextView>(R.id.tvText).text = doc.getString("text").orEmpty()
            container.addView(row)
        }
    }

    companion object {
        private const val EXTRA_ID = "guide_id"

        fun intent(context: Context, id: String) =
            Intent(context, ArticleActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
