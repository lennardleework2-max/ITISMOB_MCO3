package com.trashtotreasure.app.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.trashtotreasure.app.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One document in submissions/{id}, as shown on Home, Activity and Item Story.
 * Item fields come from Part 2's Draft.toFirestoreMap(); pickup fields are added by Part 3.
 */
data class SubmissionRecord(
    val id: String,
    val userId: String,
    val name: String,
    val category: String,
    val condition: String,
    val isFashion: Boolean,
    val description: String,
    val route: Route,
    val points: Int,
    val price: Double?,
    val photoUrls: List<String>,
    val aiSummary: String,
    val stage: Int,
    val status: String,
    val co2: Double,
    val kg: Double,
    val partner: String,
    val address: String,
    val lat: Double?,
    val lng: Double?,
    val notes: String,
    val pickupAt: Date?,
    val pickupDate: String,
    val pickupTime: String,
    val createdAt: Date?,
    val stageDates: Map<Int, Date>,
    val cancelledAt: Date?,
    val pointsAwarded: Boolean
) {
    val isCancelled: Boolean get() = status.equals(SubmissionStages.STATUS_CANCELLED, ignoreCase = true)
    val isCompleted: Boolean get() = !isCancelled && stage >= SubmissionStages.COMPLETED
    val canCancel: Boolean get() = SubmissionStages.canCancel(stage, status)
    val iconRes: Int get() = if (isFashion) R.drawable.ic_shirt else R.drawable.ic_phone
    val categoryLabel: String get() = (if (isFashion) "Fashion · " else "Electronics · ") + category
    val createdLabel: String get() = createdAt?.let { shortDate(it) } ?: "Today"

    companion object {
        private val SHORT = SimpleDateFormat("MMM d", Locale.ENGLISH)
        fun shortDate(date: Date): String = SHORT.format(date)

        /** Builds a record from a Firestore document (missing fields get safe defaults). */
        fun from(doc: DocumentSnapshot): SubmissionRecord? {
            if (!doc.exists()) return null
            val stage = (doc.getLong("stage") ?: 0L).toInt()
            val route = runCatching { Route.valueOf(doc.getString("route") ?: "") }.getOrDefault(Route.RECYCLE)
            @Suppress("UNCHECKED_CAST")
            val photos = (doc.get("photoUrls") as? List<Any?>)?.filterIsInstance<String>().orEmpty()
            @Suppress("UNCHECKED_CAST")
            val ai = doc.get("aiResult") as? Map<String, Any?>
            @Suppress("UNCHECKED_CAST")
            val rawStageDates = doc.get("stageDates") as? Map<String, Any?>
            val stageDates = rawStageDates.orEmpty().mapNotNull { (key, value) ->
                val n = key.toIntOrNull() ?: return@mapNotNull null
                val date = (value as? Timestamp)?.toDate() ?: return@mapNotNull null
                n to date
            }.toMap()

            return SubmissionRecord(
                id = doc.id,
                userId = doc.getString("userId") ?: "",
                name = doc.getString("name") ?: "Item",
                category = doc.getString("category") ?: "",
                condition = doc.getString("condition") ?: "",
                isFashion = doc.getBoolean("isFashion") ?: false,
                description = doc.getString("description") ?: "",
                route = route,
                points = (doc.getLong("points") ?: route.points.toLong()).toInt(),
                price = doc.getDouble("price"),
                photoUrls = photos,
                aiSummary = ai?.get("summary") as? String ?: "Passed the AI check",
                stage = stage,
                // Derived from stage, so editing only "stage" in the Firestore console is enough
                status = if (doc.getString("status").equals(SubmissionStages.STATUS_CANCELLED, ignoreCase = true))
                    SubmissionStages.STATUS_CANCELLED else SubmissionStages.statusFor(stage),
                co2 = doc.getDouble("co2") ?: 0.0,
                kg = doc.getDouble("kg") ?: 0.0,
                partner = doc.getString("partner") ?: ImpactEstimate.partnerFor(route),
                address = doc.getString("address") ?: "",
                lat = doc.getDouble("lat"),
                lng = doc.getDouble("lng"),
                notes = doc.getString("notes") ?: "",
                pickupAt = doc.getTimestamp("pickupAt")?.toDate(),
                pickupDate = doc.getString("pickupDate") ?: "",
                pickupTime = doc.getString("pickupTime") ?: "",
                createdAt = doc.getTimestamp("createdAt")?.toDate(),
                stageDates = stageDates,
                cancelledAt = doc.getTimestamp("cancelledAt")?.toDate(),
                pointsAwarded = doc.getBoolean("pointsAwarded") ?: false
            )
        }
    }
}

/** Pickup details chosen on SchedulePickupActivity. */
data class PickupInfo(
    val dateLabel: String,  // "Thu, Dec 4"
    val timeLabel: String,  // "9:00 – 11:00 AM"
    val start: Date,        // slot start, for sorting and the reminder
    val address: String,
    val lat: Double?,
    val lng: Double?,
    val area: String,
    val notes: String
)

/**
 * All Firestore calls for submissions/{id}.
 *
 * Fields: userId, name, category, condition, isFashion, type, description, route, points, price,
 * photoUrls, aiResult, suggestedRoute (from Part 2's Draft) + stage (0-4), status, co2, kg,
 * partner, address, lat, lng, area, notes, pickupAt, pickupDate, pickupTime, createdAt,
 * updatedAt, stageDates {"0": ts, "1": ts, ...}, cancelledAt, pointsAwarded.
 */
object SubmissionRepository {

    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    private fun col() = db.collection(ImpactRepository.SUBMISSIONS)

    /**
     * Saves the Draft + pickup data as submissions/{Draft.id}. Uses set(), so retrying after
     * a timeout writes the same document again instead of making a duplicate.
     */
    fun create(pickup: PickupInfo, onDone: (id: String?, error: String?) -> Unit) {
        val uid = UserRepository.currentUid ?: return onDone(null, "Please log in again.")
        if (!Draft.isReadyForPickup()) return onDone(null, "This item hasn't passed the AI check yet.")

        val now = Timestamp.now()
        val (co2, kg) = ImpactEstimate.forItem(Draft.isFashion, Draft.category)
        val data = HashMap<String, Any?>(Draft.toFirestoreMap())
        data.putAll(
            mapOf(
                "userId" to uid,
                "stage" to SubmissionStages.SCHEDULED,
                "status" to SubmissionStages.statusFor(SubmissionStages.SCHEDULED),
                "co2" to co2,
                "kg" to kg,
                "partner" to ImpactEstimate.partnerFor(Draft.route),
                "address" to pickup.address,
                "lat" to pickup.lat,
                "lng" to pickup.lng,
                "area" to pickup.area,
                "notes" to pickup.notes,
                "pickupAt" to Timestamp(pickup.start),
                "pickupDate" to pickup.dateLabel,
                "pickupTime" to pickup.timeLabel,
                "createdAt" to now,
                "updatedAt" to now,
                "stageDates" to mapOf("0" to now, "1" to now),
                "pointsAwarded" to false
            )
        )
        val id = Draft.id
        col().document(id).set(data)
            .addOnSuccessListener { onDone(id, null) }
            .addOnFailureListener { e -> onDone(null, friendly(e)) }
    }

    /** Live list of the user's submissions, newest first. Sorted here, so no Firestore index is needed. */
    fun listenToMine(uid: String, onChange: (List<SubmissionRecord>?, String?) -> Unit): ListenerRegistration =
        col().whereEqualTo("userId", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onChange(null, friendly(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty()
                    .mapNotNull { SubmissionRecord.from(it) }
                    .sortedByDescending { it.createdAt ?: Date(Long.MAX_VALUE) } // pending writes first
                onChange(list, null)
            }

    /** Live single submission for Item Story. */
    fun listen(id: String, onChange: (SubmissionRecord?, String?) -> Unit): ListenerRegistration =
        col().document(id).addSnapshotListener { snapshot, error ->
            if (error != null) onChange(null, friendly(error))
            else onChange(snapshot?.let { SubmissionRecord.from(it) }, if (snapshot?.exists() == false) "Item not found" else null)
        }

    /** Cancels a pending pickup (keeps the document, sets status "Cancelled"). */
    fun cancel(id: String, onDone: (String?) -> Unit) {
        val ref = col().document(id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val stage = (snap.getLong("stage") ?: 0L).toInt()
            if (!SubmissionStages.canCancel(stage, snap.getString("status"))) {
                throw FirebaseFirestoreException(
                    "This item was already picked up, so it can't be cancelled.",
                    FirebaseFirestoreException.Code.FAILED_PRECONDITION
                )
            }
            val now = Timestamp.now()
            tx.update(ref, mapOf(
                "status" to SubmissionStages.STATUS_CANCELLED,
                "cancelledAt" to now,
                "updatedAt" to now
            ))
            null
        }
            .addOnSuccessListener { onDone(null) }
            .addOnFailureListener { e -> onDone(friendly(e)) }
    }

    /**
     * ADMIN / DEMO: moves the item to the next stage. When it reaches Completed (4) the
     * eco-points are given once (pointsAwarded is flipped inside the same transaction).
     * onDone gets (newStage, null) or (null, error).
     */
    fun advanceStage(id: String, onDone: (Int?, String?) -> Unit) {
        val uid = UserRepository.currentUid ?: return onDone(null, "Please log in again.")
        val ref = col().document(id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (snap.getString("status") == SubmissionStages.STATUS_CANCELLED) {
                throw FirebaseFirestoreException("This pickup was cancelled.", FirebaseFirestoreException.Code.FAILED_PRECONDITION)
            }
            val stage = (snap.getLong("stage") ?: 0L).toInt()
            if (stage >= SubmissionStages.COMPLETED) {
                throw FirebaseFirestoreException("This item is already completed.", FirebaseFirestoreException.Code.FAILED_PRECONDITION)
            }
            val next = stage + 1
            val now = Timestamp.now()
            val award = next == SubmissionStages.COMPLETED && snap.getBoolean("pointsAwarded") != true
            val updates = mutableMapOf<String, Any>(
                "stage" to next,
                "status" to SubmissionStages.statusFor(next),
                "updatedAt" to now,
                "stageDates.$next" to now
            )
            if (award) updates["pointsAwarded"] = true
            tx.update(ref, updates)
            Triple(next, award, (snap.getLong("points") ?: 0L))
        }
            .addOnSuccessListener { (next, award, points) ->
                if (award) {
                    PointsRepository.addPoints(uid, points, PointsRules.REASON_SUBMISSION, id) { error ->
                        onDone(next, error)
                    }
                } else onDone(next, null)
            }
            .addOnFailureListener { e -> onDone(null, friendly(e)) }
    }

    /**
     * Gives the points for an item that reached Completed some other way (e.g. stage edited
     * to 4 in the Firestore console). Safe to call many times: the flag is flipped in a
     * transaction first, so points are only added once.
     */
    fun awardPointsIfNeeded(id: String) {
        val uid = UserRepository.currentUid ?: return
        val ref = col().document(id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val done = (snap.getLong("stage") ?: 0L) >= SubmissionStages.COMPLETED &&
                snap.getString("status") != SubmissionStages.STATUS_CANCELLED &&
                snap.getBoolean("pointsAwarded") != true &&
                snap.getString("userId") == uid
            if (!done) return@runTransaction 0L
            tx.update(ref, mapOf("pointsAwarded" to true, "status" to SubmissionStages.statusFor(SubmissionStages.COMPLETED)))
            snap.getLong("points") ?: 0L
        }.addOnSuccessListener { points ->
            if (points > 0) PointsRepository.addPoints(uid, points, PointsRules.REASON_SUBMISSION, id)
        }
    }

    private fun friendly(e: Exception): String = when {
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Not allowed. Check that you're logged in and the Firestore rules are published."
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "No connection. Check your internet and try again."
        else -> e.localizedMessage ?: "Something went wrong. Try again."
    }
}
