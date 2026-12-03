package com.trashtotreasure.app.fragment

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.trashtotreasure.app.ItemStoryActivity
import com.trashtotreasure.app.MainActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.RewardsActivity
import com.trashtotreasure.app.SubmitItemActivity
import com.trashtotreasure.app.adapter.SubmissionAdapter
import com.trashtotreasure.app.data.DummyData

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var adapter: SubmissionAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<TextView>(R.id.tvGreeting).text = DummyData.USER_NAME

        view.findViewById<View>(R.id.btnRedeem).setOnClickListener {
            startActivity(Intent(requireContext(), RewardsActivity::class.java))
        }
        view.findViewById<View>(R.id.btnSubmit).setOnClickListener {
            startActivity(Intent(requireContext(), SubmitItemActivity::class.java))
        }
        view.findViewById<View>(R.id.tvSeeAll).setOnClickListener {
            (activity as MainActivity).selectTab(R.id.nav_activity)
        }

        // Show the 3 most recent submissions
        val rv = view.findViewById<RecyclerView>(R.id.rvRecent)
        rv.layoutManager = LinearLayoutManager(requireContext())
        adapter = SubmissionAdapter(DummyData.submissions.take(3)) { item ->
            startActivity(ItemStoryActivity.intent(requireContext(), item.id))
        }
        rv.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        // Refresh in case points were redeemed or a pickup was added / cancelled
        view?.findViewById<TextView>(R.id.tvPoints)?.text = String.format("%,d", DummyData.points)
        adapter.update(DummyData.submissions.take(3))
    }
}
