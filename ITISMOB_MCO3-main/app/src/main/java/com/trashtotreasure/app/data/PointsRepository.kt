package com.trashtotreasure.app.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import java.util.Date

/**
 * Every eco-points change goes through here so the balance in users/{uid}.points
 * and the history in users/{uid}/pointsLog always match.
 *
 * HOW OTHER PARTS USE THIS (Parts 3 and 4):
 *   PointsRepository.addPoints(uid, 80, PointsRules.REASON_SUBMISSION, submissionId)
 *   PointsRepository.addPoints(uid, 20, PointsRules.REASON_PURCHASE, orderId) { error -> ... }
 */
object PointsRepository {

    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    private fun userRef(uid: String) = db.collection(UserRepository.USERS).document(uid)

    /** One pointsLog document. Shared with UserRepository.register for the welcome bonus. */
    fun logEntry(amount: Long, reason: String, refId: String?, balanceAfter: Long, at: Timestamp) = mapOf(
        "amount" to amount,
        "reason" to reason,
        "refId" to refId,
        "balanceAfter" to balanceAfter,
        // Client time (not serverTimestamp) so the chart can place the entry right away
        "createdAt" to at
    )

    /**
     * Adds (or, with a negative amount, removes) points in a Firestore TRANSACTION:
     * it reads the current balance, writes the new one and adds a pointsLog entry together,
     * so two quick calls can never overwrite each other.
     *
     * @param refId what caused it (submission id, order id, referral uid...). Can be null.
     * @param onDone gets null on success or an error message. Optional.
     */
    fun addPoints(
        uid: String,
        amount: Long,
        reason: String,
        refId: String?,
        onDone: (String?) -> Unit = {}
    ) {
        db.runTransaction { tx ->
            addPoints(tx, uid, amount, reason, refId)
            null
        }
            .addOnSuccessListener { onDone(null) }
            .addOnFailureListener { e -> onDone(e.localizedMessage ?: "Couldn't update points") }
    }

    /** Allows checkout to save the award and the order in the same transaction. */
    internal fun addPoints(
        tx: Transaction,
        uid: String,
        amount: Long,
        reason: String,
        refId: String?,
        entryId: String? = null
    ) {
        val user = userRef(uid)
        val current = tx.get(user).getLong("points") ?: 0L
        val newBalance = current + amount
        if (newBalance < 0) {
            throw FirebaseFirestoreException(
                "Not enough points", FirebaseFirestoreException.Code.FAILED_PRECONDITION
            )
        }
        val log = user.collection(UserRepository.POINTS_LOG)
        val entry = if (entryId == null) log.document() else log.document(entryId)
        tx.update(user, "points", newBalance)
        tx.set(entry, logEntry(amount, reason, refId, newBalance, Timestamp.now()))
    }

    /**
     * Redeems a reward in ONE transaction: checks the balance, deducts the cost,
     * saves users/{uid}/redemptions/{id} with a demo voucher code and logs it.
     * onDone gets (voucherCode, null) on success or (null, errorMessage).
     */
    fun redeem(uid: String, rewardId: String, reward: Reward, onDone: (String?, String?) -> Unit) {
        val user = userRef(uid)
        val redemption = user.collection(UserRepository.REDEMPTIONS).document()
        val code = Codes.voucherCode()
        val cost = reward.cost.toLong()

        db.runTransaction { tx ->
            val current = tx.get(user).getLong("points") ?: 0L
            if (current < cost) {
                throw FirebaseFirestoreException(
                    "You need ${cost - current} more points", FirebaseFirestoreException.Code.FAILED_PRECONDITION
                )
            }
            val now = Timestamp.now()
            tx.update(user, "points", current - cost)
            tx.set(redemption, mapOf(
                "rewardId" to rewardId,
                "rewardName" to reward.name,
                "cost" to cost,
                "code" to code,
                "createdAt" to now
            ))
            tx.set(user.collection(UserRepository.POINTS_LOG).document(),
                logEntry(-cost, PointsRules.REASON_REDEEM, redemption.id, current - cost, now))
            null
        }
            .addOnSuccessListener { onDone(code, null) }
            .addOnFailureListener { e -> onDone(null, e.localizedMessage ?: "Couldn't redeem. Try again.") }
    }

    /**
     * Gives the inviter their bonus for every friend who registered with their code.
     * Called when Home opens. Each referral is marked claimed inside the same
     * transaction, so a bonus can never be given twice.
     */
    fun claimReferralBonuses(uid: String, onClaimed: (count: Int) -> Unit = {}) {
        db.collection(UserRepository.REFERRALS)
            .whereEqualTo("referrerUid", uid)
            .whereEqualTo("claimed", false)
            .get()
            .addOnSuccessListener { result ->
                for (doc in result.documents) {
                    val referralRef = doc.reference
                    val user = userRef(uid)
                    db.runTransaction { tx ->
                        val referral = tx.get(referralRef)
                        if (referral.getBoolean("claimed") == true) return@runTransaction false
                        val current = tx.get(user).getLong("points") ?: 0L
                        val newBalance = current + PointsRules.REFERRAL_BONUS
                        val now = Timestamp.now()
                        tx.update(referralRef, mapOf("claimed" to true, "claimedAt" to now))
                        tx.update(user, "points", newBalance)
                        tx.set(user.collection(UserRepository.POINTS_LOG).document(),
                            logEntry(PointsRules.REFERRAL_BONUS, PointsRules.REASON_REFERRAL,
                                referral.getString("newUid"), newBalance, now))
                        true
                    }.addOnSuccessListener { claimed -> if (claimed == true) onClaimed(1) }
                }
            }
    }

    /** Live monthly bars for the Profile chart (last 6 months, points earned only). */
    fun listenToMonthlyPoints(uid: String, onChange: (List<ChartMath.Bar>) -> Unit): ListenerRegistration {
        val start = ChartMath.windowStart(Date())
        return userRef(uid).collection(UserRepository.POINTS_LOG)
            .whereGreaterThanOrEqualTo("createdAt", Timestamp(start))
            .addSnapshotListener { snapshot, _ ->
                val entries = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val date = doc.getTimestamp("createdAt")?.toDate() ?: return@mapNotNull null
                    date to (doc.getLong("amount") ?: 0L)
                }
                onChange(ChartMath.monthlyBars(entries, Date()))
            }
    }

    /** One past redemption, for the history list on the Rewards screen. */
    data class Redemption(val rewardName: String, val cost: Long, val code: String, val date: Date?)

    /** Live list of the user's redemptions, newest first. */
    fun listenToRedemptions(uid: String, onChange: (List<Redemption>) -> Unit): ListenerRegistration =
        userRef(uid).collection(UserRepository.REDEMPTIONS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, _ ->
                onChange(snapshot?.documents.orEmpty().map { doc ->
                    Redemption(
                        rewardName = doc.getString("rewardName") ?: "Reward",
                        cost = doc.getLong("cost") ?: 0L,
                        code = doc.getString("code") ?: "",
                        date = doc.getTimestamp("createdAt")?.toDate()
                    )
                })
            }
}
