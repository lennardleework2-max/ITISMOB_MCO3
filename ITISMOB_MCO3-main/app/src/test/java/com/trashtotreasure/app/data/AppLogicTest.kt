package com.trashtotreasure.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import kotlin.random.Random

/**
 * Unit tests for AppLogic.kt (no phone or Firebase needed).
 * Run in Android Studio: right-click this file > Run 'AppLogicTest'.
 */
class AppLogicTest {

    private fun date(year: Int, month: Int, day: Int): Date {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0) // month here is 1-12
        return cal.time
    }

    // ---------- Validation ----------

    @Test fun username_tooShort() = assertEquals("Username must be at least 3 characters", Validation.usernameError("ab"))
    @Test fun username_empty() = assertNotNull(Validation.usernameError(""))
    @Test fun username_space() = assertEquals("Use only letters, numbers, _ or .", Validation.usernameError("lennard lee"))
    @Test fun username_symbol() = assertNotNull(Validation.usernameError("lennard!"))
    @Test fun username_tooLong() = assertNotNull(Validation.usernameError("a".repeat(21)))
    @Test fun username_ok() {
        assertNull(Validation.usernameError("lennard"))
        assertNull(Validation.usernameError("anne_b"))
        assertNull(Validation.usernameError("arcie.p"))
        assertNull(Validation.usernameError("abc"))
        assertNull(Validation.usernameError("a".repeat(20)))
    }

    @Test fun email_bad() {
        assertNotNull(Validation.emailError(""))
        assertNotNull(Validation.emailError("lennard"))
        assertNotNull(Validation.emailError("lennard@gmail"))
        assertNotNull(Validation.emailError("@gmail.com"))
        assertNotNull(Validation.emailError("len nard@gmail.com"))
    }
    @Test fun email_ok() {
        assertNull(Validation.emailError("lennard@gmail.com"))
        assertNull(Validation.emailError("lennard+test1@gmail.com"))
        assertNull(Validation.emailError("anne.tiburcio@dlsu.edu.ph"))
    }

    @Test fun password_rules() {
        assertNotNull(Validation.passwordError("123"))
        assertNotNull(Validation.passwordError("1234567"))   // 7 chars
        assertNull(Validation.passwordError("12345678"))     // 8 chars
        assertNull(Validation.passwordError("secret123"))
    }

    // ---------- Codes ----------

    @Test fun referralCode_format() {
        assertEquals("LENNARD-AB12", Codes.referralCode("lennard", "xyzAb12"))
        assertEquals("ANNEB-WXYZ", Codes.referralCode("anne_b", "uid_wxyz"))          // _ removed
        assertEquals("ABCDEFGH-1234", Codes.referralCode("abcdefghijk", "0001234"))   // max 8 letters
        assertEquals("T2T-ABCD", Codes.referralCode("___", "abcd"))                   // nothing usable -> T2T
    }

    @Test fun referral_normalize() {
        assertEquals("LENNARD-4F2A", Codes.normalizeReferral("  lennard-4f2a "))
        assertEquals("", Codes.normalizeReferral("   "))
    }

    @Test fun voucher_format() {
        val pattern = Regex("^T2T-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}$")
        repeat(500) { assertTrue(pattern.matches(Codes.voucherCode())) }
    }

    @Test fun voucher_noConfusingCharacters() {
        repeat(500) {
            val body = Codes.voucherCode().removePrefix("T2T-")
            assertTrue(body.none { it in "0O1IL" })
        }
    }

    @Test fun voucher_random() {
        val codes = (1..200).map { Codes.voucherCode() }.toSet()
        assertTrue("codes should almost never repeat", codes.size >= 199)
        assertEquals(Codes.voucherCode(Random(7)), Codes.voucherCode(Random(7))) // same seed = same code
        assertNotEquals(Codes.voucherCode(Random(7)), Codes.voucherCode(Random(8)))
    }

    // ---------- Chart ----------

    @Test fun chart_sixMonthsEndingNow() {
        val bars = ChartMath.monthlyBars(emptyList(), date(2026, 11, 30))
        assertEquals(listOf("Jun", "Jul", "Aug", "Sep", "Oct", "Nov"), bars.map { it.label })
        assertTrue(bars.all { it.points == 0L })
    }

    @Test fun chart_crossesNewYear() {
        val bars = ChartMath.monthlyBars(emptyList(), date(2027, 2, 10))
        assertEquals(listOf("Sep", "Oct", "Nov", "Dec", "Jan", "Feb"), bars.map { it.label })
    }

    @Test fun chart_sumsPerMonth_ignoresRedeemAndOld() {
        val entries = listOf(
            date(2026, 11, 2) to 100L,
            date(2026, 11, 29) to 80L,
            date(2026, 11, 29) to -500L, // redemption: not "earned"
            date(2026, 9, 15) to 120L,
            date(2026, 6, 1) to 50L,     // first month in the window
            date(2026, 5, 31) to 999L,   // too old: outside the window
            date(2025, 11, 20) to 999L   // same month last year: must not count
        )
        val bars = ChartMath.monthlyBars(entries, date(2026, 11, 30))
        assertEquals(listOf(50L, 0L, 0L, 120L, 0L, 180L), bars.map { it.points })
    }

    @Test fun chart_windowStart() {
        val cal = Calendar.getInstance()
        cal.time = ChartMath.windowStart(date(2026, 11, 30))
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.JUNE, cal.get(Calendar.MONTH))
        assertEquals(1, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))
    }

    // ---------- Impact ----------

    @Test fun impact_empty() {
        val impact = ImpactMath.summarize(emptyList())
        assertEquals(ImpactMath.Impact(0, 0, 0.0), impact)
    }

    @Test fun impact_countsAndCo2() {
        val items = listOf(
            ImpactMath.SubmissionInfo(stage = 1, status = "Pending", co2 = 3.0),     // submitted, not done
            ImpactMath.SubmissionInfo(stage = 4, status = "Completed", co2 = 5.8),   // done
            ImpactMath.SubmissionInfo(stage = 4, status = null, co2 = 4.5),          // done (no status field)
            ImpactMath.SubmissionInfo(stage = 1, status = "Cancelled", co2 = 9.0),   // ignored
            ImpactMath.SubmissionInfo(stage = 4, status = "cancelled", co2 = 9.0)    // ignored (any case)
        )
        val impact = ImpactMath.summarize(items)
        assertEquals(3, impact.submitted)
        assertEquals(2, impact.completed)
        assertEquals(10.3, impact.co2SavedKg, 0.0001)
    }

    @Test fun impact_formatting() {
        assertEquals("0 kg", ImpactMath.formatKg(0.0))
        assertEquals("15.6 kg", ImpactMath.formatKg(15.6))
        assertEquals("3 kg", ImpactMath.formatKg(3.0))
        assertEquals("10.3 kg", ImpactMath.formatKg(5.8 + 4.5))  // floating point noise hidden
        assertEquals("0 items", ImpactMath.formatItems(0))
        assertEquals("1 item", ImpactMath.formatItems(1))
        assertEquals("4 items", ImpactMath.formatItems(4))
    }

    @Test fun referralBonus_matchesScreens() = assertEquals(100L, PointsRules.REFERRAL_BONUS)
}
