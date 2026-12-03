package com.trashtotreasure.app.data

import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/*
 * Plain Kotlin logic with NO Android or Firebase code, so it can be unit tested
 * (see app/src/test/.../AppLogicTest.kt). Screens and repositories call these.
 */

/** Eco-points rules shared by the whole app. */
object PointsRules {
    /** Both the new user and the friend who invited them get this many points. */
    const val REFERRAL_BONUS = 100L

    /** Reasons saved in users/{uid}/pointsLog. Parts 3 and 4 use these too. */
    const val REASON_SUBMISSION = "submission"
    const val REASON_PURCHASE = "purchase"
    const val REASON_REFERRAL = "referral"
    const val REASON_REDEEM = "redeem"
}

/** Input checks for Register / Login. Each returns an error message, or null if OK. */
object Validation {
    private val USERNAME = Regex("^[A-Za-z0-9_.]+$")
    private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    const val MIN_PASSWORD = 8 // matches the "At least 8 characters" hint on the Register screen

    fun usernameError(username: String): String? = when {
        username.length < 3 -> "Username must be at least 3 characters"
        username.length > 20 -> "Username must be 20 characters or less"
        !USERNAME.matches(username) -> "Use only letters, numbers, _ or ."
        else -> null
    }

    fun emailError(email: String): String? =
        if (EMAIL.matches(email)) null else "Enter a valid email"

    fun passwordError(password: String): String? =
        if (password.length < MIN_PASSWORD) "Password must be at least $MIN_PASSWORD characters" else null
}

/** Referral and voucher codes. */
object Codes {
    // No 0/O or 1/I/L so codes are easy to read out loud
    private const val VOUCHER_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    /** e.g. "LENNARD-4F2A": first 8 letters/digits of the username + last 4 characters of the uid. */
    fun referralCode(username: String, uid: String): String {
        val name = username.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }.take(8).ifEmpty { "T2T" }
        return "$name-${uid.takeLast(4).uppercase(Locale.ROOT)}"
    }

    /** Cleans what the user typed: trims spaces and makes it uppercase ("  lennard-4f2a " -> "LENNARD-4F2A"). */
    fun normalizeReferral(input: String): String = input.trim().uppercase(Locale.ROOT)

    /** Fake voucher code shown after redeeming, e.g. "T2T-7KQ9-XM4P". */
    fun voucherCode(random: Random = Random.Default): String {
        fun block() = (1..4).map { VOUCHER_CHARS[random.nextInt(VOUCHER_CHARS.length)] }.joinToString("")
        return "T2T-${block()}-${block()}"
    }
}

/** Groups points by month for the Profile bar chart. */
object ChartMath {

    /** One bar: its label ("Nov") and the points earned that month. */
    data class Bar(val label: String, val points: Long)

    /** First instant of the month that is [months]-1 months before [now] (where the chart starts). */
    fun windowStart(now: Date, months: Int = 6): Date {
        val cal = Calendar.getInstance()
        cal.time = now
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.MONTH, -(months - 1))
        return cal.time
    }

    /**
     * Turns pointsLog entries (date, amount) into [months] bars ending with the current month.
     * Only points EARNED count; redemptions (negative amounts) are ignored.
     */
    fun monthlyBars(entries: List<Pair<Date, Long>>, now: Date, months: Int = 6): List<Bar> {
        val cal = Calendar.getInstance()
        cal.time = windowStart(now, months)
        val keys = mutableListOf<Int>()
        val labels = mutableListOf<String>()
        repeat(months) {
            keys.add(cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH))
            labels.add(cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.ENGLISH) ?: "")
            cal.add(Calendar.MONTH, 1)
        }
        val totals = LongArray(months)
        for ((date, amount) in entries) {
            if (amount <= 0) continue
            cal.time = date
            val index = keys.indexOf(cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH))
            if (index >= 0) totals[index] += amount
        }
        return labels.indices.map { Bar(labels[it], totals[it]) }
    }
}

/** Eco-impact totals for Home and Profile, worked out from the user's submissions. */
object ImpactMath {

    /** The few submission fields the totals need (Part 3 saves the full submission). */
    data class SubmissionInfo(val stage: Int, val status: String?, val co2: Double)

    data class Impact(
        val submitted: Int,     // all items the user sent in, except cancelled ones
        val completed: Int,     // items fully processed ("given a second life")
        val co2SavedKg: Double  // CO2 saved by completed items
    )

    const val STAGE_COMPLETED = 4

    fun summarize(items: List<SubmissionInfo>): Impact {
        val active = items.filter { !it.status.equals("Cancelled", ignoreCase = true) }
        val done = active.filter { it.stage >= STAGE_COMPLETED }
        return Impact(active.size, done.size, done.sumOf { it.co2 })
    }

    /** "15.6 kg", "0 kg", "3 kg" (one decimal, but no ".0"). */
    fun formatKg(kg: Double): String {
        val rounded = Math.round(kg * 10) / 10.0
        val text = if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
        return "$text kg"
    }

    fun formatItems(count: Int): String = if (count == 1) "1 item" else "$count items"
}
