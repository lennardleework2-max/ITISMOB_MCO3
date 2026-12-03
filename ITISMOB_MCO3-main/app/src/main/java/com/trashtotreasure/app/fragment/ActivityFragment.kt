package com.trashtotreasure.app.fragment

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.trashtotreasure.app.ItemStoryActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.adapter.SubmissionAdapter
import com.trashtotreasure.app.data.DummyData

/** List of submitted items, filterable by status. */
class ActivityFragment : Fragment(R.layout.fragment_activity) {

    private lateinit var adapter: SubmissionAdapter
    private var filter = "All"

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = SubmissionAdapter(DummyData.submissions) { item ->
            startActivity(ItemStoryActivity.intent(requireContext(), item.id))
        }
        val rv = view.findViewById<RecyclerView>(R.id.rvSubmissions)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        view.findViewById<ChipGroup>(R.id.chipsStatus).setOnCheckedStateChangeListener { group, ids ->
            if (ids.isNotEmpty()) {
                filter = group.findViewById<Chip>(ids[0]).text.toString()
                refresh()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh() // shows newly booked or cancelled pickups
    }

    private fun refresh() {
        val list = DummyData.submissions.filter { filter == "All" || it.status == filter }
        adapter.update(list)
        view?.findViewById<View>(R.id.emptyState)?.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }
}
