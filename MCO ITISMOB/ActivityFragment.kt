package com.trashtotreasure.app.fragment

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.firebase.firestore.ListenerRegistration
import com.trashtotreasure.app.ItemStoryActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.adapter.SubmissionRecordAdapter
import com.trashtotreasure.app.data.SubmissionRecord
import com.trashtotreasure.app.data.SubmissionRepository
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.notify.StatusCheckWorker
import com.trashtotreasure.app.notify.StatusNotifier

/** The user's submissions, live from Firestore, filterable by status. */
class ActivityFragment : Fragment(R.layout.fragment_activity) {

    private lateinit var adapter: SubmissionRecordAdapter
    private var all: List<SubmissionRecord> = emptyList()
    private var filter = "All"
    private var loaded = false
    private var listener: ListenerRegistration? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = SubmissionRecordAdapter(emptyList()) { item ->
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

        val uid = UserRepository.currentUid
        if (uid == null) {
            showMessage("Log in to see your items.")
            return
        }
        listener = SubmissionRepository.listenToMine(uid) { list, error ->
            val context = context ?: return@listenToMine
            if (this.view == null) return@listenToMine
            loaded = true
            if (list == null) {
                showMessage(error ?: "Couldn't load your items.")
                return@listenToMine
            }
            all = list
            StatusNotifier.process(context, list) // notify about stage changes, award points if completed
            refresh()
        }
        StatusCheckWorker.schedule(requireContext()) // keeps checking while the app is closed
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
        listener = null
    }

    private fun refresh() {
        val view = view ?: return
        view.findViewById<View>(R.id.progress).visibility = if (loaded) View.GONE else View.VISIBLE
        if (!loaded) return
        val list = if (filter == "All") all else all.filter { it.status == filter }
        adapter.update(list)
        view.findViewById<View>(R.id.emptyState).visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        view.findViewById<TextView>(R.id.tvEmpty).text =
            if (all.isEmpty()) "Nothing here yet. Submit your first item!" else "No ${filter.lowercase()} items."
    }

    private fun showMessage(message: String) {
        val view = view ?: return
        view.findViewById<View>(R.id.progress).visibility = View.GONE
        adapter.update(emptyList())
        view.findViewById<View>(R.id.emptyState).visibility = View.VISIBLE
        view.findViewById<TextView>(R.id.tvEmpty).text = message
    }
}
