package com.trashtotreasure.app.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.trashtotreasure.app.R
import com.trashtotreasure.app.data.CartItem
import com.trashtotreasure.app.data.Guide
import com.trashtotreasure.app.data.Listing
import com.trashtotreasure.app.data.Reward
import com.trashtotreasure.app.data.Submission
import com.trashtotreasure.app.data.listingIcon
import com.trashtotreasure.app.data.peso
import com.trashtotreasure.app.dp
import com.trashtotreasure.app.showStatus

private fun ViewGroup.inflate(layout: Int): View =
    LayoutInflater.from(context).inflate(layout, this, false)

fun ImageView.loadListingImage(url: String?, category: String) {
    val icon = listingIcon(category)
    load(url) {
        if (url?.startsWith("https://upload.wikimedia.org/") == true) {
            addHeader("User-Agent", "TrashToTreasure/2.0 (ITISMOB Android marketplace demo)")
        }
        placeholder(icon)
        fallback(icon)
        error(icon)
    }
}

class ListingAdapter(
    private val horizontal: Boolean = false,
    private val onClick: (Listing) -> Unit
) : RecyclerView.Adapter<ListingAdapter.VH>() {

    private var items: List<Listing> = emptyList()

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

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val card = parent.inflate(R.layout.item_listing)
        if (horizontal) card.layoutParams.width = parent.context.dp(164)
        return VH(card)
    }
    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = items[position]
        h.icon.loadListingImage(item.imageUrl, item.category)
        h.condition.text = item.condition
        h.name.text = item.name
        h.price.text = peso(item.price)
        h.location.text = item.location
        h.itemView.setOnClickListener { onClick(item) }
    }
}

class FeaturedListingsAdapter(private val onClick: (Listing) -> Unit) :
    RecyclerView.Adapter<FeaturedListingsAdapter.VH>() {

    private var items: List<Listing> = emptyList()

    class VH(view: View, onClick: (Listing) -> Unit) : RecyclerView.ViewHolder(view) {
        val listings = ListingAdapter(horizontal = true, onClick = onClick)

        init {
            view.findViewById<RecyclerView>(R.id.rvFeatured).apply {
                layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
                adapter = listings
            }
        }
    }

    fun update(newItems: List<Listing>) {
        val hadItems = items.isNotEmpty()
        items = newItems
        when {
            !hadItems && items.isNotEmpty() -> notifyItemInserted(0)
            hadItems && items.isEmpty() -> notifyItemRemoved(0)
            hadItems -> notifyItemChanged(0)
        }
    }

    override fun getItemCount() = if (items.isEmpty()) 0 else 1
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(parent.inflate(R.layout.item_featured_listings), onClick)

    override fun onBindViewHolder(holder: VH, position: Int) = holder.listings.update(items)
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
    private val onRemove: (CartItem) -> Unit
) : RecyclerView.Adapter<CartAdapter.VH>() {

    private var items: List<CartItem> = emptyList()

    fun update(newItems: List<CartItem>) {
        items = newItems
        notifyDataSetChanged()
    }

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
        h.icon.loadListingImage(item.imageUrl, item.category)
        h.name.text = item.name
        h.meta.text = "${item.condition} · ${item.seller}"
        h.price.text = peso(item.price)
        h.remove.setOnClickListener { onRemove(item) }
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
    private val onClick: (Guide) -> Unit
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
        h.itemView.setOnClickListener { onClick(g) }
    }
}
