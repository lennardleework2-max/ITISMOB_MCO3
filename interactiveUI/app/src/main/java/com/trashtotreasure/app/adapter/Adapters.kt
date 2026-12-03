package com.trashtotreasure.app.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.trashtotreasure.app.R
import com.trashtotreasure.app.data.DummyData
import com.trashtotreasure.app.data.Guide
import com.trashtotreasure.app.data.Listing
import com.trashtotreasure.app.data.Reward
import com.trashtotreasure.app.data.Submission
import com.trashtotreasure.app.showStatus

/* RecyclerView adapters. All of them show dummy data from DummyData.kt */

private fun ViewGroup.inflate(layout: Int): View =
    LayoutInflater.from(context).inflate(layout, this, false)

/** Marketplace grid */
class ListingAdapter(
    private var items: List<Listing>,
    private val onClick: (Listing) -> Unit
) : RecyclerView.Adapter<ListingAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.ivIcon)
        val condition: TextView = v.findViewById(R.id.tvCondition)
        val name: TextView = v.findViewById(R.id.tvName)
        val price: TextView = v.findViewById(R.id.tvPrice)
        val location: TextView = v.findViewById(R.id.tvLocation)
    }

    fun update(newItems: List<Listing>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(parent.inflate(R.layout.item_listing))
    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = items[position]
        h.icon.setImageResource(item.iconRes)
        h.condition.text = item.condition
        h.name.text = item.name
        h.price.text = DummyData.peso(item.price)
        h.location.text = item.location
        h.itemView.setOnClickListener { onClick(item) }
    }
}

/** Submitted items (Home + Activity) */
class SubmissionAdapter(
    private var items: List<Submission>,
    private val onClick: (Submission) -> Unit
) : RecyclerView.Adapter<SubmissionAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.ivIcon)
        val name: TextView = v.findViewById(R.id.tvName)
        val meta: TextView = v.findViewById(R.id.tvMeta)
        val status: TextView = v.findViewById(R.id.tvStatus)
        val points: TextView = v.findViewById(R.id.tvPoints)
    }

    fun update(newItems: List<Submission>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(parent.inflate(R.layout.item_submission))
    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val s = items[position]
        h.icon.setImageResource(s.iconRes)
        h.name.text = s.name
        h.meta.text = "${s.route.label} · ${s.date}"
        h.status.showStatus(s.status)
        h.points.text = "+${s.points} pts"
        h.itemView.setOnClickListener { onClick(s) }
    }
}

/** Cart items */
class CartAdapter(
    private val items: MutableList<Listing>,
    private val onRemove: (Int) -> Unit
) : RecyclerView.Adapter<CartAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.ivIcon)
        val name: TextView = v.findViewById(R.id.tvName)
        val meta: TextView = v.findViewById(R.id.tvMeta)
        val price: TextView = v.findViewById(R.id.tvPrice)
        val remove: View = v.findViewById(R.id.btnRemove)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(parent.inflate(R.layout.item_cart))
    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = items[position]
        h.icon.setImageResource(item.iconRes)
        h.name.text = item.name
        h.meta.text = "${item.condition} · ${item.seller}"
        h.price.text = DummyData.peso(item.price)
        h.remove.setOnClickListener { onRemove(h.bindingAdapterPosition) }
    }
}

/** Rewards grid */
class RewardAdapter(
    private val items: List<Reward>,
    private val onClick: (Reward) -> Unit
) : RecyclerView.Adapter<RewardAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.ivIcon)
        val name: TextView = v.findViewById(R.id.tvName)
        val detail: TextView = v.findViewById(R.id.tvDetail)
        val cost: TextView = v.findViewById(R.id.tvCost)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(parent.inflate(R.layout.item_reward))
    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val r = items[position]
        h.icon.setImageResource(r.iconRes)
        h.name.text = r.name
        h.detail.text = r.detail
        h.cost.text = "${r.cost} pts"
        h.itemView.setOnClickListener { onClick(r) }
    }
}

/** Learning guides list */
class GuideAdapter(
    private val items: List<Guide>,
    private val onClick: (Int) -> Unit
) : RecyclerView.Adapter<GuideAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.ivIcon)
        val category: TextView = v.findViewById(R.id.tvCategory)
        val title: TextView = v.findViewById(R.id.tvTitle)
        val meta: TextView = v.findViewById(R.id.tvMeta)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(parent.inflate(R.layout.item_guide))
    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val g = items[position]
        h.icon.setImageResource(if (g.isVideo) R.drawable.ic_play else R.drawable.ic_book)
        h.category.text = g.category
        h.title.text = g.title
        h.meta.text = (if (g.isVideo) "Video" else "Article") + " · ${g.minutes} min"
        h.itemView.setOnClickListener { onClick(position) }
    }
}
