package com.trashtotreasure.app.ai

import com.trashtotreasure.app.data.Route

/*
 * Rules for the AI check. Plain Kotlin (no Android / ML Kit classes) so it can be
 * unit tested in app/src/test/.../AiRulesTest.kt.
 *
 * PhotoChecker gets the raw ML Kit labels and blur scores; AiRules.evaluate() turns
 * them into pass / warn / fail checks.
 */

/** One ML Kit label, e.g. ("Mobile phone", 0.82). */
data class AiLabel(val text: String, val confidence: Float)

enum class CheckStatus { PASS, WARN, FAIL }

/** One row on the AI check screen. */
data class CheckResult(val title: String, val status: CheckStatus, val detail: String)

data class AiResult(
    val checks: List<CheckResult>,
    /** Best labels across all photos, highest confidence first. */
    val labels: List<AiLabel>,
    /** Laplacian variance per photo (higher = sharper). */
    val blurScores: List<Double>,
    /** Indexes (into the photo list) of photos that are too blurry. */
    val blurryPhotos: List<Int>,
    /** "ewaste", "fashion" or null if the AI couldn't tell. */
    val detectedType: String?
) {
    /** No check failed: the user may continue. */
    val passed: Boolean get() = checks.none { it.status == CheckStatus.FAIL }

    /** Every check passed with no warnings. */
    val allPass: Boolean get() = checks.all { it.status == CheckStatus.PASS }

    val summary: String
        get() = when {
            !passed -> "Needs new photos"
            allPass -> "Passed the AI check"
            else -> "Passed the AI check with notes"
        }

    /** Saved in submissions/{id}.aiResult */
    fun toMap(): Map<String, Any?> = mapOf(
        "passed" to passed,
        "allPass" to allPass,
        "summary" to summary,
        "detectedType" to detectedType,
        "labels" to labels.take(10).map { it.text },
        "blurScores" to blurScores.map { Math.round(it * 10) / 10.0 },
        "checks" to checks.map { mapOf("title" to it.title, "status" to it.status.name, "detail" to it.detail) }
    )
}

object AiRules {

    val EWASTE_CATEGORIES = listOf("Phone", "Laptop", "Tablet", "Audio", "Chargers & cables", "Other")
    val FASHION_CATEGORIES = listOf("Tops", "Pants", "Dresses", "Jackets", "Shoes", "Other")

    /** A label counts as a match from this confidence up. */
    const val MATCH_CONFIDENCE = 0.5f

    /** A label this confident is strong evidence (used to fail a wrong item type). */
    const val STRONG_CONFIDENCE = 0.7f

    /** Laplacian variance (on a 512px image) below this = blurry, ask for a retake. */
    const val BLUR_FAIL = 40.0

    /** Below this = a bit soft, warn only. */
    const val BLUR_WARN = 90.0

    /** Words ML Kit's base model uses for each category (matched as whole words, any case). */
    private val CATEGORY_KEYWORDS = mapOf(
        "Phone" to listOf("mobile phone", "phone", "smartphone", "cell phone", "telephone", "communication device"),
        "Laptop" to listOf("laptop", "computer", "netbook", "keyboard", "personal computer"),
        "Tablet" to listOf("tablet", "tablet computer", "ipad", "touchscreen"),
        "Audio" to listOf("headphones", "headset", "earphones", "earbuds", "speaker", "loudspeaker", "audio", "microphone", "radio"),
        "Chargers & cables" to listOf("cable", "wire", "charger", "plug", "adapter", "cord", "electrical supply"),
        "Tops" to listOf("shirt", "t-shirt", "top", "blouse", "sleeve", "jersey", "sweater", "sweatshirt", "polo"),
        "Pants" to listOf("jeans", "denim", "pants", "trousers", "shorts"),
        "Dresses" to listOf("dress", "gown", "skirt"),
        "Jackets" to listOf("jacket", "coat", "outerwear", "hoodie", "blazer"),
        "Shoes" to listOf("shoe", "shoes", "sneakers", "sneaker", "boot", "boots", "footwear", "sandal", "heel")
    )

    private val EWASTE_GENERIC = listOf(
        "electronics", "electronic", "electronic device", "gadget", "computer", "screen", "display",
        "device", "circuit", "appliance", "camera", "television", "monitor", "remote control",
        "technology", "mobile device", "output device", "input device"
    )

    private val FASHION_GENERIC = listOf(
        "clothing", "textile", "fabric", "apparel", "fashion", "garment", "denim", "jersey", "bag",
        "handbag", "hat", "cap", "scarf", "wool", "linen", "leather", "outerwear"
    )

    fun categoriesFor(isFashion: Boolean) = if (isFashion) FASHION_CATEGORIES else EWASTE_CATEGORIES

    private fun typeName(isFashion: Boolean) = if (isFashion) "clothing or shoes" else "an electronic item"

    fun keywordsForType(isFashion: Boolean): List<String> {
        val generic = if (isFashion) FASHION_GENERIC else EWASTE_GENERIC
        return generic + categoriesFor(isFashion).flatMap { CATEGORY_KEYWORDS[it].orEmpty() }
    }

    /** True if the label contains any keyword as a whole word ("Mobile phone" matches "phone"). */
    fun matches(label: String, keywords: List<String>): Boolean {
        val text = label.lowercase()
        return keywords.any { kw ->
            Regex("(?<![\\p{L}])" + Regex.escape(kw.lowercase()) + "(?![\\p{L}])").containsMatchIn(text)
        }
    }

    /** Best matching label (or null) among [labels] for these keywords. */
    private fun bestMatch(labels: List<AiLabel>, keywords: List<String>): AiLabel? =
        labels.filter { matches(it.text, keywords) }.maxByOrNull { it.confidence }

    // ---------- individual checks ----------

    fun checkPhotoCount(count: Int): CheckResult =
        if (count >= 2) CheckResult("Photos", CheckStatus.PASS, "$count photos added")
        else CheckResult("Photos", CheckStatus.FAIL, "Add at least 2 photos of the item")

    fun checkClarity(scores: List<Double>): CheckResult {
        val blurry = scores.indices.filter { scores[it] < BLUR_FAIL }
        val soft = scores.indices.filter { scores[it] in BLUR_FAIL..BLUR_WARN }
        fun names(list: List<Int>) = list.joinToString(", ") { "${it + 1}" }
        return when {
            blurry.isNotEmpty() -> CheckResult(
                "Photo clarity", CheckStatus.FAIL,
                (if (blurry.size == 1) "Photo ${names(blurry)} looks" else "Photos ${names(blurry)} look") +
                    " blurry. Retake in good light and hold the phone still."
            )
            soft.isNotEmpty() -> CheckResult(
                "Photo clarity", CheckStatus.WARN,
                (if (soft.size == 1) "Photo ${names(soft)} is" else "Photos ${names(soft)} are") +
                    " a bit soft, but readable."
            )
            else -> CheckResult("Photo clarity", CheckStatus.PASS, "Photos are sharp and clear")
        }
    }

    fun checkType(isFashion: Boolean, labels: List<AiLabel>): CheckResult {
        val mine = bestMatch(labels, keywordsForType(isFashion))
        val other = bestMatch(labels, keywordsForType(!isFashion))
        return when {
            mine != null && mine.confidence >= MATCH_CONFIDENCE -> CheckResult(
                "Item type", CheckStatus.PASS, "Looks like ${typeName(isFashion)} (“${mine.text}”)"
            )
            other != null && other.confidence >= STRONG_CONFIDENCE -> CheckResult(
                "Item type", CheckStatus.FAIL,
                "Photos look like ${typeName(!isFashion)} (“${other.text}”), not ${typeName(isFashion)}. " +
                    "Change the item type or retake the photos."
            )
            else -> CheckResult(
                "Item type", CheckStatus.WARN,
                "Couldn't clearly see ${typeName(isFashion)}. Make sure the item fills the photo."
            )
        }
    }

    fun checkCategory(isFashion: Boolean, category: String, labels: List<AiLabel>): CheckResult {
        if (category == "Other" || CATEGORY_KEYWORDS[category] == null) {
            return CheckResult("Category", CheckStatus.PASS, "Any ${if (isFashion) "fashion" else "e-waste"} item is accepted")
        }
        val mine = bestMatch(labels, CATEGORY_KEYWORDS.getValue(category))
        if (mine != null && mine.confidence >= MATCH_CONFIDENCE) {
            return CheckResult("Category", CheckStatus.PASS, "Looks like: $category (“${mine.text}”)")
        }
        val closest = categoriesFor(isFashion)
            .filter { it != category && CATEGORY_KEYWORDS.containsKey(it) }
            .mapNotNull { cat -> bestMatch(labels, CATEGORY_KEYWORDS.getValue(cat))?.let { cat to it.confidence } }
            .maxByOrNull { it.second }
        return if (closest != null && closest.second >= STRONG_CONFIDENCE) {
            CheckResult("Category", CheckStatus.WARN,
                "Looks more like “${closest.first}”. You can go back and change the category.")
        } else {
            CheckResult("Category", CheckStatus.WARN, "Couldn't confirm “$category” from the photos.")
        }
    }

    /** Merges the labels of all photos, keeping the highest confidence for each label text. */
    fun mergeLabels(labelsPerPhoto: List<List<AiLabel>>): List<AiLabel> =
        labelsPerPhoto.flatten()
            .groupBy { it.text.lowercase() }
            .map { (_, same) -> same.maxBy { it.confidence } }
            .sortedByDescending { it.confidence }

    /** Runs every check. labelsPerPhoto and blurScores have one entry per photo. */
    fun evaluate(
        isFashion: Boolean,
        category: String,
        labelsPerPhoto: List<List<AiLabel>>,
        blurScores: List<Double>
    ): AiResult {
        val labels = mergeLabels(labelsPerPhoto)
        val typeCheck = checkType(isFashion, labels)
        val mineFound = bestMatch(labels, keywordsForType(isFashion))?.confidence ?: 0f
        val otherFound = bestMatch(labels, keywordsForType(!isFashion))?.confidence ?: 0f
        val detected = when {
            mineFound >= MATCH_CONFIDENCE && mineFound >= otherFound -> if (isFashion) "fashion" else "ewaste"
            otherFound >= MATCH_CONFIDENCE -> if (isFashion) "ewaste" else "fashion"
            else -> null
        }
        return AiResult(
            checks = listOf(
                checkPhotoCount(labelsPerPhoto.size),
                checkClarity(blurScores),
                typeCheck,
                checkCategory(isFashion, category, labels)
            ),
            labels = labels,
            blurScores = blurScores,
            blurryPhotos = blurScores.indices.filter { blurScores[it] < BLUR_FAIL },
            detectedType = detected
        )
    }

    // ---------- route suggestion ----------

    /**
     * Suggested route from the condition AND the AI result.
     * Resale needs clear, confirmed photos (buyers see them), so it is only suggested
     * when every check passed. Otherwise a usable item goes to Donate.
     */
    fun suggestRoute(condition: String, isFashion: Boolean, result: AiResult?): Route {
        val confident = result?.allPass == true
        return when (condition) {
            "New", "Like new" -> if (confident) Route.RESALE else Route.DONATE
            "Good" -> if (!isFashion && confident) Route.RESALE else Route.DONATE
            "Fair" -> if (isFashion) Route.UPCYCLE else Route.RECYCLE
            "Broken" -> if (isFashion) Route.UPCYCLE else Route.RECYCLE
            else -> if (isFashion) Route.DONATE else Route.RECYCLE
        }
    }

    fun suggestionReason(condition: String, isFashion: Boolean, result: AiResult?): String {
        val confident = result?.allPass == true
        val cond = condition.lowercase()
        return when (suggestRoute(condition, isFashion, result)) {
            Route.RESALE -> "It's in $cond condition and the photos are clear, so a new owner can buy it."
            Route.DONATE ->
                if (!confident && (condition == "New" || condition == "Like new" || condition == "Good"))
                    "It's still usable, but the AI couldn't confirm every detail, so donating is the safe pick."
                else "It's still usable, so a partner charity can give it to someone who needs it."
            Route.UPCYCLE -> "It's $cond, so makers can turn the fabric into something new."
            Route.RECYCLE -> "It's $cond, so its parts are best recovered by a certified recycler."
        }
    }

    // ---------- blur math ----------

    /**
     * Variance of the Laplacian of a grayscale image (values 0-255, row by row).
     * Sharp photos have strong edges -> high variance; blurry photos -> low variance.
     */
    fun laplacianVariance(gray: IntArray, width: Int, height: Int): Double {
        if (width < 3 || height < 3) return 0.0
        var sum = 0.0
        var sumSq = 0.0
        var n = 0
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val i = row + x
                val lap = (gray[i - width] + gray[i + width] + gray[i - 1] + gray[i + 1] - 4 * gray[i]).toDouble()
                sum += lap
                sumSq += lap * lap
                n++
            }
        }
        val mean = sum / n
        return sumSq / n - mean * mean
    }
}
