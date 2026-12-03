package com.trashtotreasure.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class PickupLogicTest {

    private val manila = TimeZone.getTimeZone("Asia/Manila")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Date =
        Calendar.getInstance(manila).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.time

    @Test
    fun nextSevenDaysStartToday() {
        val days = PickupSlots.nextDays(at(2026, 12, 3, 11, 20), tz = manila)
        assertEquals(7, days.size)
        assertEquals("Thu, Dec 3", days[0].label)
        assertTrue(days[0].isToday)
        assertEquals("Wed, Dec 9", days[6].label)
    }

    @Test
    fun startedSlotsArePast() {
        val now = at(2026, 12, 3, 11, 20)
        val today = PickupSlots.nextDays(now, tz = manila)[0]
        val slots = PickupSlots.TIME_SLOTS
        assertTrue(PickupSlots.isPast(today, slots[0], now, manila))   // 9-11 AM
        assertTrue(PickupSlots.isPast(today, slots[1], now, manila))   // 11 AM-1 PM already started
        assertFalse(PickupSlots.isPast(today, slots[2], now, manila))  // 1-3 PM
    }

    @Test
    fun noSlotsLeftAfterThreePm() {
        val now = at(2026, 12, 3, 15, 5)
        val days = PickupSlots.nextDays(now, tz = manila)
        assertFalse(PickupSlots.hasOpenSlot(days[0], now, manila))
        assertTrue(PickupSlots.hasOpenSlot(days[1], now, manila))
    }

    @Test
    fun reminderIsSixPmTheDayBefore() {
        val start = at(2026, 12, 5, 9)
        assertEquals(at(2026, 12, 4, 18), PickupSlots.reminderTime(start, manila))
    }

    @Test
    fun serviceAreaByCity() {
        assertEquals(ServiceArea.Area.MANILA, ServiceArea.areaFor(null, null, listOf("2401 Taft Ave, Malate, Manila")))
        assertEquals(ServiceArea.Area.QUEZON_CITY, ServiceArea.areaFor(null, null, listOf("Katipunan Ave, Quezon City")))
        assertEquals(ServiceArea.Area.MAKATI, ServiceArea.areaFor(null, null, listOf("Ayala Ave, Makati")))
        assertEquals(ServiceArea.Area.CAVITE, ServiceArea.areaFor(null, null, listOf("Aguinaldo Hwy, Dasmariñas")))
    }

    @Test
    fun metroManilaIsNotManila() {
        assertNull(ServiceArea.areaFor(null, null, listOf("Ortigas Ave, Pasig, Metro Manila")))
        // The geocoder's city wins even if the point is inside a rough box
        assertNull(ServiceArea.areaFor(14.58, 121.06, listOf("Somewhere"), locality = "Pasig"))
        assertEquals(ServiceArea.Area.MAKATI,
            ServiceArea.areaFor(14.55, 121.02, listOf("Metro Manila"), locality = "Makati"))
    }

    @Test
    fun mapPointUsedOnlyWithoutText() {
        assertEquals(ServiceArea.Area.MANILA, ServiceArea.areaFor(14.5649, 120.9932, emptyList()))
        assertNull(ServiceArea.areaFor(10.3, 123.9, emptyList())) // Cebu
    }

    @Test
    fun statusFromStage() {
        assertEquals("Pending", SubmissionStages.statusFor(1))
        assertEquals("Picked up", SubmissionStages.statusFor(2))
        assertEquals("Processing", SubmissionStages.statusFor(3))
        assertEquals("Completed", SubmissionStages.statusFor(4))
        assertTrue(SubmissionStages.canCancel(1, "Pending"))
        assertFalse(SubmissionStages.canCancel(2, "Picked up"))
        assertFalse(SubmissionStages.canCancel(1, "Cancelled"))
    }
}
