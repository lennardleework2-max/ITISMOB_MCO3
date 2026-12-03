package com.trashtotreasure.app.adapter

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.dispose
import coil.load
import com.trashtotreasure.app.R
import com.trashtotreasure.app.color
import com.trashtotreasure.app.data.SubmissionRecord
import com.trashtotreasure.app.showStatus

/** Submitted items from Firestore (Home "Recent items" + Activity tab). */
class SubmissionRecordAdapter(
    private var items: List<SubmissionRecord>,
    private val onClick: (SubmissionRecord) -> Unit
) : RecyclerView.Adapter<SubmissionRecordAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val thumb: View = v.findViewById(R.id.thumb)
        val icon: ImageView = v.findViewById(R.id.ivIcon)
        val photo: ImageView = v.findViewById(R.id.ivPhoto)
        val name: TextView = v.findViewById(R.id.tvName)
        val meta: TextView = v.findViewById(R.id.tvMeta)
        val status: TextView = v.findViewById(R.id.tvStatus)
        val points: TextView = v.findViewById(R.id.tvPoints)
    }

    fun update(newItems: List<SubmissionRecord>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_submission, parent, false)
        return VH(view).also { it.thumb.clipToOutline = true }
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val s = items[position]
        h.icon.setImageResource(s.iconRes)
        h.photo.showFirstPhoto(s.photoUrls)
        h.name.text = s.name
        h.meta.text = "${s.route.label} · ${s.createdLabel}"
        h.status.showSubmissionStatus(s.status)
        h.points.text = if (s.isCompleted) "+${s.points} pts earned" else "+${s.points} pts"
        h.itemView.setOnClickListener { onClick(s) }
    }
}

/** Shows the first photo over the category icon, or hides itself when there is none. */
fun ImageView.showFirstPhoto(urls: List<String>) {
    val url = urls.firstOrNull()
    if (url == null) {
        dispose()
        setImageDrawable(null)
        visibility = View.GONE
    } else {
        visibility = View.VISIBLE
        load(url) { crossfade(true) }
    }
}

/** Status pill: amber Pending, red Cancelled, green otherwise. */
fun TextView.showSubmissionStatus(status: String) {
    showStatus(status)
    if (status == "Cancelled") {
        setTextColor(context.color(R.color.error))
        backgroundTintList = ColorStateList.valueOf(context.color(R.color.amber_soft))
    }
}
