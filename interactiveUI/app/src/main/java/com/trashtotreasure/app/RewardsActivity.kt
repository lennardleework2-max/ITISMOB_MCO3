package com.trashtotreasure.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.trashtotreasure.app.adapter.RewardAdapter
import com.trashtotreasure.app.data.DummyData
import com.trashtotreasure.app.data.Reward

/**
 * Eco-points & rewards.
 * Per adviser feedback, points are SIMULATED and not connected to GCash or any pay channel.
 */
class RewardsActivity : AppCompatActivity() {

    private lateinit var pointsView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rewards)
        setupTopBar("Rewards")

        pointsView = findViewById(R.id.tvPoints)
        updatePoints()

        findViewById<TextView>(R.id.tvCode).text = DummyData.REFERRAL_CODE
        findViewById<View>(R.id.btnCopy).setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Referral code", DummyData.REFERRAL_CODE))
            toast("Referral code copied")
        }

        val rv = findViewById<RecyclerView>(R.id.rvRewards)
        rv.layoutManager = GridLayoutManager(this, 2)
        rv.adapter = RewardAdapter(DummyData.rewards) { reward -> confirmRedeem(reward) }
    }

    private fun confirmRedeem(reward: Reward) {
        if (DummyData.points < reward.cost) {
            toast("You need ${reward.cost - DummyData.points} more points")
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Redeem ${reward.name}?")
            .setMessage("This uses ${reward.cost} of your ${DummyData.points} eco-points.\n\nPrototype only: no real voucher or payout is issued.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Redeem") { _, _ ->
                DummyData.points -= reward.cost
                updatePoints()
                toast("Redeemed! (simulated)")
            }
            .show()
    }

    private fun updatePoints() {
        pointsView.text = String.format("%,d", DummyData.points)
    }
}
