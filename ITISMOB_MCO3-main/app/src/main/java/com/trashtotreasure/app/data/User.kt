package com.trashtotreasure.app.data

/**
 * One document in the Firestore "users" collection (users/{uid}).
 * Default values are required so Firestore can rebuild the object with toObject().
 */
data class User(
    val uid: String = "",
    val username: String = "",
    val email: String = "",
    val points: Long = 0,
    val referralCode: String = "",
    val referredBy: String? = null,
    val address: String = "",
    val createdAt: com.google.firebase.Timestamp? = null
)
