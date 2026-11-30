package com.trashtotreasure.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import com.trashtotreasure.app.adapter.RewardAdapter
import com.trashtotreasure.app.data.PointsRepository
import com.trashtotreasure.app.data.RewardsRepository
import com.trashtotreasure.app.data.UserRepository
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Eco-points & rewards: live balance, referral code, rewards catalog from Firestore,
 * redeeming (simulated: deducts points and shows a demo voucher code) and history.
 * Per adviser feedback, nothing here connects to GCash or any real pay channel.
 */
class RewardsActivity : AppCompatActivity() {

    private lateinit var pointsView: TextView
    private var points = 0L
    private var referralCode = ""
    private val listeners = mutableListOf<ListenerRegistration>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rewards)
        setupTopBar("Rewards")

        val uid = UserRepository.currentUid
        if (uid == null) { // session expired: send the user back to log in
            MainActivity.openFresh(this, WelcomeActivity::class.java)
            return
        }

        pointsView = findViewById(R.id.tvPoints)
        val codeView = findViewById<TextView>(R.id.tvCode)

        // Balance + referral code stay in sync with users/{uid}
        UserRepository.listenToCurrentUser { user ->
            if (user == null) return@listenToCurrentUser
            points = user.points
            referralCode = user.referralCode
            pointsView.text = String.format("%,d", points)
            codeView.text = referralCode
        }?.let { listeners.add(it) }

        findViewById<View>(R.id.btnCopy).setOnClickListener {
            if (referralCode.isEmpty()) return@setOnClickListener
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Referral code", referralCode))
            toast("Referral code copied")
        }

        // Rewards catalog from Firestore (seeded with defaults the first time)
        val rv = findViewById<RecyclerView>(R.id.rvRewards)
        rv.layoutManager = GridLayoutManager(this, 2)
        RewardsRepository.loadRewards { options ->
            rv.adapter = RewardAdapter(options.map { it.reward }) { reward ->
                val option = options.first { it.reward == reward }
                confirmRedeem(uid, option)
            }
        }

        listeners.add(PointsRepository.listenToRedemptions(uid) { showHistory(it) })
    }

    override fun onDestroy() {
        super.onDestroy()
        listeners.forEach { it.remove() }
    }

    private fun confirmRedeem(uid: String, option: RewardsRepository.RewardOption) {
        val reward = option.reward
        if (points < reward.cost) {
            toast("You need ${reward.cost - points} more points")
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Redeem ${reward.name}?")
            .setMessage("This uses ${reward.cost} of your ${String.format("%,d", points)} eco-points.\n\nYou'll get a demo voucher code (not a real payout).")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Redeem") { _, _ ->
                PointsRepository.redeem(uid, option.id, reward) { code, error ->
                    if (code != null) showVoucher(reward.name, code) else toast(error ?: "Couldn't redeem")
                }
            }
            .show()
    }

    private fun showVoucher(rewardName: String, code: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Redeemed!")
            .setMessage("$rewardName\n\nYour voucher code:\n$code\n\n(Demo code for this school project.)")
            .setNeutralButton("Copy code") { _, _ ->
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Voucher code", code))
                toast("Voucher code copied")
            }
            .setPositiveButton("Done", null)
            .show()
    }

    /** Fills the "My redemptions" list. Rows are simple two-line text views. */
    private fun showHistory(items: List<PointsRepository.Redemption>) {
        val container = findViewById<LinearLayout>(R.id.redemptionsContainer)
        findViewById<View>(R.id.tvNoRedemptions).visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        container.removeAllViews()
        val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH)
        for (item in items) {
            val row = TextView(this)
            val date = item.date?.let { dateFormat.format(it) } ?: "Just now"
            row.text = "${item.rewardName}  ·  −${item.cost} pts\n${item.code}  ·  $date"
            row.setTextColor(color(R.color.ink))
            row.textSize = 13f
            row.setLineSpacing(0f, 1.2f)
            row.setBackgroundResource(R.drawable.bg_card)
            row.setPadding(dp(14), dp(12), dp(14), dp(12))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.topMargin = dp(8)
            container.addView(row, params)
        }
    }
}
