package com.trashtotreasure.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/*
 * Plain Kotlin rules for Part 3 (no Android / Firebase code), so they can be unit tested
 * in app/src/test/.../PickupLogicTest.kt.
 */

/** Pickup dates and time slots. */
object PickupSlots {

    data class TimeSlot(val label: String, val startHour: Int, val endHour: Int)

    /** One date chip: midnight of that day + "Thu, Dec 4". */
    data class PickupDay(val start: Date, val label: String, val isToday: Boolean)

    val TIME_SLOTS = listOf(
        TimeSlot("9:00 – 11:00 AM", 9, 11),
        TimeSlot("11:00 AM – 1:00 PM", 11, 13),
        TimeSlot("1:00 – 3:00 PM", 13, 15),
        TimeSlot("3:00 – 5:00 PM", 15, 17)
    )

    /** Hour of the day-before reminder notification (6:00 PM). */
    const val REMINDER_HOUR = 18

    private fun calendar(tz: TimeZone, at: Date) = Calendar.getInstance(tz).apply { time = at }

    /** Today plus the next [count] - 1 days. */
    fun nextDays(now: Date, count: Int = 7, tz: TimeZone = TimeZone.getDefault()): List<PickupDay> {
        val format = SimpleDateFormat("EEE, MMM d", Locale.ENGLISH).apply { timeZone = tz }
        val cal = calendar(tz, now).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (0 until count).map { i ->
            val day = PickupDay(cal.time, format.format(cal.time), i == 0)
            cal.add(Calendar.DAY_OF_MONTH, 1)
            day
        }
    }

    fun slotStart(day: PickupDay, slot: TimeSlot, tz: TimeZone = TimeZone.getDefault()): Date =
        calendar(tz, day.start).apply { set(Calendar.HOUR_OF_DAY, slot.startHour) }.time

    /** A slot is in the past once its start time has passed. */
    fun isPast(day: PickupDay, slot: TimeSlot, now: Date, tz: TimeZone = TimeZone.getDefault()): Boolean =
        !slotStart(day, slot, tz).after(now)

    fun hasOpenSlot(day: PickupDay, now: Date, tz: TimeZone = TimeZone.getDefault()): Boolean =
        TIME_SLOTS.any { !isPast(day, it, now, tz) }

    /** 6:00 PM the day before the pickup. */
    fun reminderTime(pickupStart: Date, tz: TimeZone = TimeZone.getDefault()): Date =
        calendar(tz, pickupStart).apply {
            add(Calendar.DAY_OF_MONTH, -1)
            set(Calendar.HOUR_OF_DAY, REMINDER_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
}

/** Where pickups are available: Taft/Manila, Quezon City, Makati and Cavite. */
object ServiceArea {

    data class Box(val minLat: Double, val maxLat: Double, val minLng: Double, val maxLng: Double) {
        fun contains(lat: Double, lng: Double) = lat in minLat..maxLat && lng in minLng..maxLng
    }

    enum class Area(val label: String, val keywords: List<String>, val box: Box) {
        MANILA(
            "Taft / Manila",
            listOf("manila", "city of manila", "malate", "ermita", "paco", "sampaloc", "pandacan", "tondo",
                "binondo", "quiapo", "intramuros", "santa mesa", "sta. mesa"),
            Box(14.55, 14.64, 120.95, 121.03)
        ),
        QUEZON_CITY(
            "Quezon City",
            listOf("quezon city", "diliman", "cubao", "novaliches", "fairview", "kamuning"),
            Box(14.59, 14.78, 121.00, 121.13)
        ),
        MAKATI(
            "Makati",
            listOf("makati", "makati city"),
            Box(14.53, 14.58, 121.00, 121.06)
        ),
        CAVITE(
            "Cavite",
            listOf("cavite", "bacoor", "imus", "dasmariñas", "dasmarinas", "general trias", "gen. trias", "kawit",
                "tagaytay", "trece martires", "silang", "carmona", "noveleta", "naic", "general mariano alvarez"),
            Box(14.05, 14.50, 120.60, 121.10)
        )
    }

    const val DESCRIPTION = "Taft/Manila, Quezon City, Makati and Cavite"

    /** "Metro Manila" is a region, not the city, so it must not count as "Manila". */
    private fun clean(text: String): String =
        text.lowercase(Locale.ROOT).replace("metro manila", " ").replace("national capital region", " ")

    private fun containsWord(text: String, keyword: String): Boolean =
        Regex("(?<![\\p{L}])" + Regex.escape(keyword) + "(?![\\p{L}])").containsMatchIn(text)

    /** Area named in the address text, or null. */
    fun areaFromText(parts: List<String?>): Area? {
        val text = clean(parts.filterNotNull().joinToString(", "))
        if (text.isBlank()) return null
        return Area.values().firstOrNull { area -> area.keywords.any { containsWord(text, it) } }
    }

    /** Area whose map box holds the point (used only when there's no address text). */
    fun areaFromPoint(lat: Double, lng: Double): Area? = Area.values().firstOrNull { it.box.contains(lat, lng) }

    /** Nearby cities we don't serve. Only checked against the geocoder's city (locality). */
    private val OTHER_CITIES = listOf(
        "pasig", "pasay", "taguig", "mandaluyong", "san juan", "caloocan", "marikina", "parañaque",
        "paranaque", "las piñas", "las pinas", "muntinlupa", "valenzuela", "malabon", "navotas", "pateros"
    )

    /**
     * The service area for an address.
     * 1. The geocoder's city ([locality]) decides first: "Pasig" is rejected even though it sits
     *    inside the rough Manila/QC boxes.
     * 2. Otherwise any part of the address text that names an area.
     * 3. The map point is only used when there is no address text at all.
     */
    fun areaFor(lat: Double?, lng: Double?, addressParts: List<String?>, locality: String? = null): Area? {
        if (!locality.isNullOrBlank()) {
            areaFromText(listOf(locality))?.let { return it }
            val city = clean(locality)
            if (OTHER_CITIES.any { containsWord(city, it) }) return null
        }
        val hasText = addressParts.any { !it.isNullOrBlank() }
        if (hasText) return areaFromText(addressParts)
        return if (lat != null && lng != null) areaFromPoint(lat, lng) else null
    }
}

/** Submission stages (Firestore field "stage") and status labels. */
object SubmissionStages {
    const val SUBMITTED = 0
    const val SCHEDULED = 1
    const val PICKED_UP = 2
    const val AT_PARTNER = 3
    const val COMPLETED = 4

    const val STATUS_CANCELLED = "Cancelled"
    val FILTERS = listOf("All", "Pending", "Picked up", "Processing", "Completed", STATUS_CANCELLED)

    fun statusFor(stage: Int): String = when (stage) {
        SUBMITTED, SCHEDULED -> "Pending"
        PICKED_UP -> "Picked up"
        AT_PARTNER -> "Processing"
        else -> "Completed"
    }

    fun canCancel(stage: Int, status: String?) = stage <= SCHEDULED && status != STATUS_CANCELLED
}

/** Rough impact numbers saved with each submission (used by Home / Profile totals). */
object ImpactEstimate {
    /** (kg CO2 saved, kg kept out of landfill) per category. Estimates for the demo. */
    private val TABLE = mapOf(
        "Phone" to (3.2 to 0.2),
        "Laptop" to (25.0 to 2.0),
        "Tablet" to (8.0 to 0.5),
        "Audio" to (4.5 to 0.6),
        "Chargers & cables" to (1.0 to 0.3),
        "Tops" to (2.1 to 0.3),
        "Pants" to (5.8 to 0.6),
        "Dresses" to (2.1 to 0.4),
        "Jackets" to (6.0 to 0.9),
        "Shoes" to (4.0 to 0.8)
    )

    fun forItem(isFashion: Boolean, category: String): Pair<Double, Double> =
        TABLE[category] ?: if (isFashion) 2.0 to 0.4 else 3.0 to 0.4

    fun partnerFor(route: Route): String = when (route) {
        Route.RECYCLE -> "GreenLoop Recycling, Pasig"
        Route.RESALE -> "T2T Resale Partners, Makati"
        Route.DONATE -> "Kapwa Closet Foundation, QC"
        Route.UPCYCLE -> "ReThread Studio, Taft"
    }
}
