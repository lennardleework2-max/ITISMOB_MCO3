package com.trashtotreasure.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Eco-impact totals (CO2 saved, items) for Home and Profile.
 * They are worked out from the user's documents in the "submissions" collection,
 * which Part 3 saves. Fields read: userId, stage (0-4), status, co2.
 * Until Part 3 saves real submissions, the totals simply show 0.
 */
object ImpactRepository {

    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    const val SUBMISSIONS = "submissions"

    fun listenToImpact(uid: String, onChange: (ImpactMath.Impact) -> Unit): ListenerRegistration =
        db.collection(SUBMISSIONS)
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snapshot, _ ->
                val items = snapshot?.documents.orEmpty().map { doc ->
                    ImpactMath.SubmissionInfo(
                        stage = (doc.getLong("stage") ?: 0L).toInt(),
                        status = doc.getString("status"),
                        co2 = doc.getDouble("co2") ?: 0.0
                    )
                }
                onChange(ImpactMath.summarize(items))
            }
}
