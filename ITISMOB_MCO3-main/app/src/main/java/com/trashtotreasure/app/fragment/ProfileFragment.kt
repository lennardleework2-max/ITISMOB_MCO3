package com.trashtotreasure.app.fragment

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import com.trashtotreasure.app.HelpActivity
import com.trashtotreasure.app.LearnActivity
import com.trashtotreasure.app.MainActivity
import com.trashtotreasure.app.OrderHistoryActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.RewardsActivity
import com.trashtotreasure.app.WelcomeActivity
import com.trashtotreasure.app.data.ChartMath
import com.trashtotreasure.app.data.ImpactMath
import com.trashtotreasure.app.data.ImpactRepository
import com.trashtotreasure.app.data.PointsRepository
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.dp

/** Profile: account info, eco-impact dashboard, monthly points chart and menu. */
class ProfileFragment : Fragment(R.layout.fragment_profile) {

    /** Live Firestore connections; removed in onDestroyView. */
    private val listeners = mutableListOf<ListenerRegistration>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Menu works even if the user data hasn't loaded yet
        val menu = view.findViewById<LinearLayout>(R.id.menuContainer)
        addMenuRow(menu, R.drawable.ic_gift, "Rewards") {
            startActivity(Intent(requireContext(), RewardsActivity::class.java))
        }
        addMenuRow(menu, R.drawable.ic_cart, "Order history") {
            startActivity(Intent(requireContext(), OrderHistoryActivity::class.java))
        }
        addMenuRow(menu, R.drawable.ic_book, "Learn") {
            startActivity(Intent(requireContext(), LearnActivity::class.java))
        }
        addMenuRow(menu, R.drawable.ic_help, "Help") {
            startActivity(Intent(requireContext(), HelpActivity::class.java))
        }
        addMenuRow(menu, R.drawable.ic_logout, "Log out") { confirmLogout() }

        view.findViewById<View>(R.id.btnRedeem).setOnClickListener {
            startActivity(Intent(requireContext(), RewardsActivity::class.java))
        }

        val uid = UserRepository.currentUid ?: return

        // Header: the logged-in user's Firestore document
        UserRepository.listenToCurrentUser { user ->
            if (user == null || this.view == null) return@listenToCurrentUser
            view.findViewById<TextView>(R.id.tvName).text = user.username
            view.findViewById<TextView>(R.id.tvEmail).text = user.email
            view.findViewById<TextView>(R.id.tvAvatar).text = user.username.take(2).uppercase()
            view.findViewById<TextView>(R.id.tvPoints).text = String.format("%,d", user.points)
        }?.let { listeners.add(it) }

        // Stats: worked out from the user's submissions
        listeners.add(ImpactRepository.listenToImpact(uid) { impact ->
            if (this.view == null) return@listenToImpact
            view.findViewById<TextView>(R.id.tvCo2).text = ImpactMath.formatKg(impact.co2SavedKg)
            view.findViewById<TextView>(R.id.tvItems).text = ImpactMath.formatItems(impact.submitted)
        })

        // Chart: points earned per month, from users/{uid}/pointsLog
        listeners.add(PointsRepository.listenToMonthlyPoints(uid) { bars ->
            if (this.view == null) return@listenToMonthlyPoints
            drawChart(view, bars)
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listeners.forEach { it.remove() }
        listeners.clear()
    }

    /** Simple bar chart made of plain Views (no chart library). Redrawn whenever points change. */
    private fun drawChart(root: View, data: List<ChartMath.Bar>) {
        val ctx = requireContext()
        val bars = root.findViewById<LinearLayout>(R.id.chartBars)
        val labels = root.findViewById<LinearLayout>(R.id.chartLabels)
        bars.removeAllViews()
        labels.removeAllViews()

        // coerceAtLeast(1) avoids dividing by zero when no points were earned yet
        val max = (data.maxOfOrNull { it.points } ?: 0L).coerceAtLeast(1L)

        data.forEachIndexed { i, bar ->
            val isCurrentMonth = i == data.lastIndex

            // one column = value text + bar
            val column = LinearLayout(ctx)
            column.orientation = LinearLayout.VERTICAL
            column.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            column.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)

            val valueText = TextView(ctx)
            valueText.text = bar.points.toString()
            valueText.textSize = 10f

            // Empty months still get a thin 2dp bar so the chart doesn't look broken
            val height = (ctx.dp(100) * bar.points / max).toInt().coerceAtLeast(ctx.dp(2))
            val barView = View(ctx)
            barView.setBackgroundResource(if (isCurrentMonth) R.drawable.bg_bar_active else R.drawable.bg_bar)
            barView.layoutParams = LinearLayout.LayoutParams(ctx.dp(24), height)

            column.addView(valueText)
            column.addView(barView)
            bars.addView(column)

            val label = TextView(ctx)
            label.text = bar.label
            label.textSize = 11f
            label.gravity = Gravity.CENTER
            label.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            labels.addView(label)
        }
    }

    private fun addMenuRow(container: LinearLayout, icon: Int, title: String, onClick: () -> Unit) {
        val row = layoutInflater.inflate(R.layout.item_menu, container, false)
        row.findViewById<ImageView>(R.id.ivIcon).setImageResource(icon)
        row.findViewById<TextView>(R.id.tvTitle).text = title
        row.setOnClickListener { onClick() }
        container.addView(row)
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Log out?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Log out") { _, _ ->
                UserRepository.logout() // clears the saved Firebase session
                MainActivity.openFresh(requireContext(), WelcomeActivity::class.java)
            }
            .show()
    }
}
