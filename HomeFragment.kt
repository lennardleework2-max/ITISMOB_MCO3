package com.trashtotreasure.app.fragment

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.ListenerRegistration
import com.trashtotreasure.app.ItemStoryActivity
import com.trashtotreasure.app.MainActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.RewardsActivity
import com.trashtotreasure.app.SubmitItemActivity
import com.trashtotreasure.app.adapter.SubmissionRecordAdapter
import com.trashtotreasure.app.data.ImpactMath
import com.trashtotreasure.app.data.ImpactRepository
import com.trashtotreasure.app.data.PointsRepository
import com.trashtotreasure.app.data.PointsRules
import com.trashtotreasure.app.data.SubmissionRepository
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.notify.StatusNotifier
import com.trashtotreasure.app.toast

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var adapter: SubmissionRecordAdapter

    /** Live Firestore connections; removed in onDestroyView to avoid leaks. */
    private val listeners = mutableListOf<ListenerRegistration>()
    private var checkedReferralCode = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val uid = UserRepository.currentUid ?: return

        // Part 1: name + points from users/{uid}, refreshed automatically when they change
        UserRepository.listenToCurrentUser { user ->
            if (user == null || this.view == null) return@listenToCurrentUser
            view.findViewById<TextView>(R.id.tvGreeting).text = user.username
            view.findViewById<TextView>(R.id.tvPoints).text = String.format("%,d", user.points)
            if (!checkedReferralCode) { // once per screen: fixes accounts made before referral codes
                checkedReferralCode = true
                UserRepository.ensureReferralCodeRegistered(user)
            }
        }?.let { listeners.add(it) }

        // Part 1: impact totals worked out from the user's submissions
        listeners.add(ImpactRepository.listenToImpact(uid) { impact ->
            if (this.view == null) return@listenToImpact
            view.findViewById<TextView>(R.id.tvCo2).text = ImpactMath.formatKg(impact.co2SavedKg)
            view.findViewById<TextView>(R.id.tvItems).text = ImpactMath.formatItems(impact.completed)
        })

        // Part 1: collect bonuses for friends who registered with this user's code
        PointsRepository.claimReferralBonuses(uid) {
            context?.toast("A friend joined with your code! +${PointsRules.REFERRAL_BONUS} eco-points")
        }

        view.findViewById<View>(R.id.btnRedeem).setOnClickListener {
            startActivity(Intent(requireContext(), RewardsActivity::class.java))
        }
        view.findViewById<View>(R.id.btnSubmit).setOnClickListener {
            startActivity(Intent(requireContext(), SubmitItemActivity::class.java))
        }
        view.findViewById<View>(R.id.tvSeeAll).setOnClickListener {
            (activity as MainActivity).selectTab(R.id.nav_activity)
        }

        // Part 3: recent items, live from Firestore (the 3 newest submissions)
        val rv = view.findViewById<RecyclerView>(R.id.rvRecent)
        rv.layoutManager = LinearLayoutManager(requireContext())
        adapter = SubmissionRecordAdapter(emptyList()) { item ->
            startActivity(ItemStoryActivity.intent(requireContext(), item.id))
        }
        rv.adapter = adapter
        listeners.add(SubmissionRepository.listenToMine(uid) { list, _ ->
            val context = context ?: return@listenToMine
            if (this.view == null || list == null) return@listenToMine
            adapter.update(list.take(3))
            StatusNotifier.process(context, list) // notify about stage changes, award points if completed
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listeners.forEach { it.remove() }
        listeners.clear()
    }
}
