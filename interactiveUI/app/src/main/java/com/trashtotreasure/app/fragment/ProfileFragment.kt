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
import com.trashtotreasure.app.HelpActivity
import com.trashtotreasure.app.LearnActivity
import com.trashtotreasure.app.MainActivity
import com.trashtotreasure.app.R
import com.trashtotreasure.app.RewardsActivity
import com.trashtotreasure.app.WelcomeActivity
import com.trashtotreasure.app.data.DummyData
import com.trashtotreasure.app.dp

/** Profile: eco-impact dashboard, monthly points chart and menu. */
class ProfileFragment : Fragment(R.layout.fragment_profile) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<TextView>(R.id.tvName).text = DummyData.USER_FULL_NAME
        view.findViewById<TextView>(R.id.tvEmail).text = DummyData.USER_EMAIL
        view.findViewById<View>(R.id.btnRedeem).setOnClickListener {
            startActivity(Intent(requireContext(), RewardsActivity::class.java))
        }

        drawChart(view)

        val menu = view.findViewById<LinearLayout>(R.id.menuContainer)
        addMenuRow(menu, R.drawable.ic_gift, "Rewards") {
            startActivity(Intent(requireContext(), RewardsActivity::class.java))
        }
        addMenuRow(menu, R.drawable.ic_book, "Learn") {
            startActivity(Intent(requireContext(), LearnActivity::class.java))
        }
        addMenuRow(menu, R.drawable.ic_help, "Help") {
            startActivity(Intent(requireContext(), HelpActivity::class.java))
        }
        addMenuRow(menu, R.drawable.ic_logout, "Log out") { confirmLogout() }
    }

    override fun onResume() {
        super.onResume()
        view?.findViewById<TextView>(R.id.tvPoints)?.text = String.format("%,d", DummyData.points)
    }

    /** Simple bar chart made of plain Views (no chart library). */
    private fun drawChart(root: View) {
        val ctx = requireContext()
        val bars = root.findViewById<LinearLayout>(R.id.chartBars)
        val labels = root.findViewById<LinearLayout>(R.id.chartLabels)
        val max = DummyData.monthlyPoints.max()

        DummyData.monthlyPoints.forEachIndexed { i, value ->
            val isCurrentMonth = i == DummyData.monthlyPoints.lastIndex

            // one column = value text + bar
            val column = LinearLayout(ctx)
            column.orientation = LinearLayout.VERTICAL
            column.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            column.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)

            val valueText = TextView(ctx)
            valueText.text = value.toString()
            valueText.textSize = 10f

            val bar = View(ctx)
            bar.setBackgroundResource(if (isCurrentMonth) R.drawable.bg_bar_active else R.drawable.bg_bar)
            bar.layoutParams = LinearLayout.LayoutParams(ctx.dp(24), ctx.dp(100) * value / max)

            column.addView(valueText)
            column.addView(bar)
            bars.addView(column)

            val label = TextView(ctx)
            label.text = DummyData.monthLabels[i]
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
                MainActivity.openFresh(requireContext(), WelcomeActivity::class.java)
            }
            .show()
    }
}
