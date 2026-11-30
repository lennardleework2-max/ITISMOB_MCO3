package com.trashtotreasure.app.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * All account-related Firebase calls live here so Activities stay simple.
 * Auth stores the email + password; Firestore stores everything else in users/{uid}.
 *
 * Firestore layout used by Part 1:
 *   users/{uid}                    profile + points balance
 *   users/{uid}/pointsLog/{id}     every points change (chart + history)
 *   users/{uid}/redemptions/{id}   rewards the user redeemed
 *   referralCodes/{CODE}           { uid }  lets a new user look up who invited them
 *   referrals/{newUid}             { referrerUid, newUid, claimed }  bonus the inviter still has to collect
 */
object UserRepository {

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    /** Collection names. Other parts read these too, so keep them in one place. */
    const val USERS = "users"
    const val POINTS_LOG = "pointsLog"
    const val REDEMPTIONS = "redemptions"
    const val REFERRAL_CODES = "referralCodes"
    const val REFERRALS = "referrals"

    /** uid of whoever is logged in, or null if nobody is. */
    val currentUid: String? get() = auth.currentUser?.uid

    fun isLoggedIn(): Boolean = auth.currentUser != null

    /**
     * Checks a friend's referral code BEFORE the account is created, so a typo doesn't
     * cost the user their bonus. onResult gets the friend's uid, or null if the code doesn't exist.
     */
    fun findReferrer(code: String, onResult: (uid: String?, error: String?) -> Unit) {
        db.collection(REFERRAL_CODES).document(code).get()
            .addOnSuccessListener { doc -> onResult(doc.getString("uid"), null) }
            .addOnFailureListener { e -> onResult(null, e.localizedMessage ?: "Couldn't check the referral code") }
    }

    /**
     * Creates the Auth account, then writes the profile in ONE batch (all-or-nothing):
     *  - users/{uid}
     *  - referralCodes/{myCode} so friends can use this user's code later
     *  - if invited: referrals/{uid} + the new user's welcome bonus in pointsLog
     * onDone(null) means success; otherwise it gets a message to show the user.
     */
    fun register(
        username: String,
        email: String,
        password: String,
        referrerUid: String?,
        onDone: (String?) -> Unit
    ) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user!!.uid
                val now = Timestamp.now()
                val myCode = Codes.referralCode(username, uid)
                val startingPoints = if (referrerUid != null) PointsRules.REFERRAL_BONUS else 0L

                val user = User(
                    uid = uid,
                    username = username,
                    email = email,
                    points = startingPoints,
                    referralCode = myCode,
                    referredBy = referrerUid,
                    createdAt = now
                )

                val userRef = db.collection(USERS).document(uid)
                val batch = db.batch()
                batch.set(userRef, user)
                batch.set(db.collection(REFERRAL_CODES).document(myCode), mapOf("uid" to uid))

                if (referrerUid != null) {
                    // The inviter collects their bonus next time they open the app
                    // (see PointsRepository.claimReferralBonuses), because security rules
                    // don't let one user change another user's points.
                    batch.set(
                        db.collection(REFERRALS).document(uid),
                        mapOf(
                            "referrerUid" to referrerUid,
                            "newUid" to uid,
                            "claimed" to false,
                            "createdAt" to now
                        )
                    )
                    batch.set(
                        userRef.collection(POINTS_LOG).document(),
                        PointsRepository.logEntry(
                            PointsRules.REFERRAL_BONUS, PointsRules.REASON_REFERRAL,
                            referrerUid, startingPoints, now
                        )
                    )
                }

                batch.commit()
                    .addOnSuccessListener { onDone(null) }
                    .addOnFailureListener { e ->
                        // The account exists but the profile didn't save; remove the
                        // account so the user can simply try registering again.
                        result.user?.delete()
                        onDone("Couldn't save your profile: ${e.localizedMessage}")
                    }
            }
            .addOnFailureListener { e -> onDone(friendlyError(e)) }
    }

    fun login(email: String, password: String, onDone: (String?) -> Unit) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { onDone(null) }
            .addOnFailureListener { e -> onDone(friendlyError(e)) }
    }

    fun sendPasswordReset(email: String, onDone: (String?) -> Unit) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener { onDone(null) }
            .addOnFailureListener { e -> onDone(friendlyError(e)) }
    }

    fun logout() = auth.signOut()

    /**
     * Listens to the logged-in user's document. onChange runs now and again every
     * time the document changes (e.g. points go up), so screens stay up to date.
     * Call remove() on the returned registration when the screen is closed.
     */
    fun listenToCurrentUser(onChange: (User?) -> Unit): ListenerRegistration? {
        val uid = currentUid ?: return null
        return db.collection(USERS).document(uid)
            .addSnapshotListener { snapshot, _ ->
                onChange(snapshot?.toObject(User::class.java))
            }
    }

    /**
     * Accounts made before referral codes existed have no referralCodes/{code} entry,
     * so nobody could use their code. This adds it if it's missing. Safe to call often.
     */
    fun ensureReferralCodeRegistered(user: User) {
        if (user.uid.isEmpty() || user.referralCode.isEmpty()) return
        val ref = db.collection(REFERRAL_CODES).document(user.referralCode)
        ref.get().addOnSuccessListener { doc ->
            if (!doc.exists()) ref.set(mapOf("uid" to user.uid))
        }
    }

    /** Turns Firebase exceptions into short messages a user understands. */
    private fun friendlyError(e: Exception): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "Password is too weak. Use at least ${Validation.MIN_PASSWORD} characters."
        is FirebaseAuthUserCollisionException -> "An account with this email already exists."
        is FirebaseAuthInvalidUserException -> "No account found with this email."
        is FirebaseAuthInvalidCredentialsException -> "Wrong email or password."
        else -> e.localizedMessage ?: "Something went wrong. Check your internet and try again."
    }
}
