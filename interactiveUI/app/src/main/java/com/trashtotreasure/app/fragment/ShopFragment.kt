package com.trashtotreasure.app.fragment

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.trashtotreasure.app.CartActivity
import com.trashtotreasure.app.ProductDetailActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.adapter.ListingAdapter
import com.trashtotreasure.app.data.DummyData

class ShopFragment : Fragment(R.layout.fragment_shop) {

    private lateinit var adapter: ListingAdapter
    private var category = "All"
    private var search = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ListingAdapter(DummyData.listings) { item ->
            startActivity(ProductDetailActivity.intent(requireContext(), item.id))
        }
        val rv = view.findViewById<RecyclerView>(R.id.rvListings)
        rv.layoutManager = GridLayoutManager(requireContext(), 2)
        rv.adapter = adapter

        // Category chips
        view.findViewById<ChipGroup>(R.id.chipsCategory).setOnCheckedStateChangeListener { group, ids ->
            if (ids.isNotEmpty()) {
                category = group.findViewById<Chip>(ids[0]).text.toString()
                filter()
            }
        }

        // Search box
        view.findViewById<EditText>(R.id.etSearch).doAfterTextChanged { text ->
            search = text.toString().trim()
            filter()
        }

        view.findViewById<View>(R.id.btnCart).setOnClickListener {
            startActivity(Intent(requireContext(), CartActivity::class.java))
        }
    }

    private fun filter() {
        val result = DummyData.listings.filter {
            (category == "All" || it.category == category) &&
                it.name.contains(search, ignoreCase = true)
        }
        adapter.update(result)
        view?.findViewById<View>(R.id.tvEmpty)?.visibility = if (result.isEmpty()) View.VISIBLE else View.GONE
    }
}
