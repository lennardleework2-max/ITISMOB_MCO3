package com.trashtotreasure.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.trashtotreasure.app.ai.AiResult
import com.trashtotreasure.app.ai.AiRules
import java.io.File

/**
 * The item being submitted while the user goes through the 4 submit screens.
 *
 * HAND-OFF TO PART 3 (agreed fields). When SchedulePickupActivity opens, Draft holds:
 *   id           Firestore id reserved for submissions/{id} (also the Storage folder name)
 *   name, category, condition, isFashion, description
 *   route        the route the user picked (Route enum)
 *   price        asking price in PHP, only when route == RESALE (otherwise null)
 *   photoUrls    Firebase Storage download URLs (2 or 3)
 *   aiResult     result of the AI check (always "passed" by the time Part 3 sees it)
 *
 * Part 3 saves it with: Draft.toFirestoreMap() + its own pickup fields, then calls Draft.reset().
 */
object Draft {
    const val MAX_PHOTOS = 3
    const val MIN_PHOTOS = 2

    var id = ""
    var name = ""
    var category = ""
    var condition = "Good"
    var isFashion = false
    var description = ""
    var route = Route.RECYCLE
    var price: Double? = null

    /** Local JPEG paths for the 3 photo slots (null = empty slot). */
    val localPhotos = arrayOfNulls<String>(MAX_PHOTOS)

    /** Slots the AI check flagged as blurry, so the submit screen can mark them. */
    val retakeSlots = mutableSetOf<Int>()

    /** Firebase Storage download URLs, filled by ValidationActivity after the AI check passes. */
    var photoUrls: List<String> = emptyList()

    /** Result of the AI check (ML Kit labels + blur check). */
    var aiResult: AiResult? = null

    /** checkKey() at the time aiResult was made; a different type/category needs a new check. */
    var aiCheckedFor = ""

    fun checkKey() = "$isFashion|$category"

    /** Starts a brand-new draft. Deletes photos left over from an abandoned draft. */
    fun reset() {
        localPhotos.forEach { path -> path?.let { File(it).delete() } }
        localPhotos.fill(null)
        retakeSlots.clear()
        id = FirebaseFirestore.getInstance().collection(ImpactRepository.SUBMISSIONS).document().id
        name = ""
        category = ""
        condition = "Good"
        isFashion = false
        description = ""
        route = Route.RECYCLE
        price = null
        photoUrls = emptyList()
        aiResult = null
        aiCheckedFor = ""
    }

    /** Photos that exist, in slot order. */
    fun photoFiles(): List<File> = photoSlots().map { File(localPhotos[it]!!) }

    /** Slot numbers (0-2) that hold a photo, in order. Index i here = photo i in the AI result. */
    fun photoSlots(): List<Int> =
        localPhotos.indices.filter { localPhotos[it] != null && File(localPhotos[it]!!).exists() }

    /** Call whenever a photo is added, retaken or removed: the old check and uploads no longer apply. */
    fun onPhotosChanged() {
        aiResult = null
        photoUrls = emptyList()
    }

    /** Suggested route from the condition AND the AI result (see AiRules.suggestRoute). */
    fun suggestedRoute(): Route = AiRules.suggestRoute(condition, isFashion, aiResult)

    /** One sentence explaining the suggestion, shown on the AI check and route screens. */
    fun suggestionReason(): String = AiRules.suggestionReason(condition, isFashion, aiResult)

    /** True when Part 3 can book a pickup for this draft. */
    fun isReadyForPickup(): Boolean =
        id.isNotEmpty() && name.isNotBlank() && photoUrls.size >= MIN_PHOTOS && aiResult?.passed == true

    /** The item fields of submissions/{id}. Part 3 adds userId, stage, status, pickup data, etc. */
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "name" to name,
        "category" to category,
        "condition" to condition,
        "isFashion" to isFashion,
        "type" to if (isFashion) "fashion" else "ewaste",
        "description" to description,
        "route" to route.name,
        "points" to route.points,
        "price" to if (route == Route.RESALE) price else null,
        "photoUrls" to photoUrls,
        "aiResult" to aiResult?.toMap(),
        "suggestedRoute" to suggestedRoute().name
    )
}
