package com.example

import com.example.data.AttendanceRecord
import com.example.data.FeePayment
import com.example.data.FeeRecord
import com.example.data.Student
import com.example.domain.CoachingCalculators
import com.example.util.AppConfig
import com.example.util.DateUtils
import com.example.util.TokenUtils
import com.example.util.WhatsAppHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachingLogicUnitTest {

    // 1. Teacher Login / Admin Guard
    @Test
    fun `only verified configured admin email is admin`() {
        assertTrue(AppConfig.isAdminEmail("vs3916035@gmail.com", isEmailVerified = true))
        assertTrue(AppConfig.isAdminEmail("VS3916035@GMAIL.COM", isEmailVerified = true))
        assertFalse(AppConfig.isAdminEmail("vs3916035@gmail.com", isEmailVerified = false))
        assertFalse(AppConfig.isAdminEmail("parent@gmail.com", isEmailVerified = true))
        assertFalse(AppConfig.isAdminEmail("", isEmailVerified = true))
        assertFalse(AppConfig.isAdminEmail(null, isEmailVerified = true))
    }

    // 2. Invite Tokens
    @Test
    fun `invite token generator creates unique high-entropy valid tokens`() {
        val t1 = TokenUtils.generateInviteToken()
        val t2 = TokenUtils.generateInviteToken()
        assertEquals(32, t1.length)
        assertTrue(TokenUtils.isValidToken(t1))
        assertNotEquals(t1, t2)
        assertFalse(TokenUtils.isValidToken("short"))
        assertFalse(TokenUtils.isValidToken("invalid spaces inside token 1234567890"))
    }

    @Test
    fun `invite token extractor parses raw code, deep link, and full WhatsApp message`() {
        val token = "AbCdEfGhIjKlMnOpQrStUvWxYz123456"
        assertEquals(token, TokenUtils.extractInviteToken(token))
        assertEquals(token, TokenUtils.extractInviteToken("vivekcoaching://invite/$token"))
        val msg = WhatsAppHelper.buildInviteMessage("आरव", token)
        assertEquals(token, TokenUtils.extractInviteToken(msg))
        assertNull(TokenUtils.extractInviteToken("hello world"))
        assertNull(TokenUtils.extractInviteToken(""))
    }

    // 3. Dates & Hindi Formatting
    @Test
    fun `date utils handles clamping, day diffs, and Hindi labels`() {
        assertEquals("2026-02-28", DateUtils.addMonthsClamped(2026, 1, 31, 1))
        assertEquals("2024-02-29", DateUtils.addMonthsClamped(2024, 1, 31, 1))
        assertEquals(5, DateUtils.daysBetween("2026-12-11", "2026-12-16"))
        assertEquals(-2, DateUtils.daysBetween("2026-12-18", "2026-12-16"))
        assertEquals("2026-12-17", DateUtils.addDays("2026-12-16", 1))
        assertEquals("2026-11", DateUtils.shiftMonthKey("2026-12", -1))
        assertEquals("2027-01", DateUtils.shiftMonthKey("2026-12", 1))
        assertEquals("दिसंबर 2026", DateUtils.formatHindiMonth("2026-12"))
        assertEquals("16 दिसंबर 2026", DateUtils.formatHindiDate("2026-12-16"))
    }

    // 4. Fees: monthly joining-date reminders & overdue calculation
    @Test
    fun `fee reminders trigger only on or after joining day each month and stop once fee exists`() {
        val missingBeforeAnniversary = CoachingCalculators.computeMissingFeeMonths(
            joiningDateIso = "2026-10-15",
            existingFees = emptyList(),
            todayIso = "2026-12-10"
        )
        assertEquals(listOf("2026-10", "2026-11"), missingBeforeAnniversary)

        val missingOnAnniversary = CoachingCalculators.computeMissingFeeMonths(
            joiningDateIso = "2026-10-15",
            existingFees = listOf(FeeRecord(id = "f1", monthKey = "2026-10", amount = 500)),
            todayIso = "2026-12-15"
        )
        assertEquals(listOf("2026-11", "2026-12"), missingOnAnniversary)

        val futureJoin = CoachingCalculators.computeMissingFeeMonths(
            joiningDateIso = "2027-01-01",
            existingFees = emptyList(),
            todayIso = "2026-12-16"
        )
        assertTrue(futureJoin.isEmpty())
    }

    @Test
    fun `student fee summary computes totals, reminder text, and overdue days`() {
        val student = Student(id = "s1", name = "आरव", joiningDate = "2026-11-10")
        val fees = listOf(
            FeeRecord(
                id = "f1",
                studentId = "s1",
                amount = 600,
                paidAmount = 200,
                monthKey = "2026-11",
                dueDate = "2026-11-20",
                sentToParent = true
            )
        )
        val payments = listOf(
            FeePayment(id = "p1", feeId = "f1", studentId = "s1", amount = 200, paidDate = "2026-11-15", method = "UPI")
        )
        val summary = CoachingCalculators.computeStudentFeeSummary(student, fees, payments, "2026-12-16")
        assertEquals(600L, summary.totalAmount)
        assertEquals(200L, summary.paidAmount)
        assertEquals(400L, summary.pendingAmount)
        assertEquals(listOf("2026-12"), summary.missingMonths)
        assertTrue(summary.needsFeeReminder)
        assertEquals("आरव की फीस बनानी है", summary.reminderText)
        assertEquals(1, summary.overdueFees.size)
        assertEquals(26, summary.overdueFees.first().overdueDays)
    }

    @Test
    fun `paid fee is never marked overdue`() {
        val paidFee = FeeRecord(id = "f1", amount = 500, paidAmount = 500, dueDate = "2026-01-01")
        assertEquals(0, CoachingCalculators.computeOverdueDays(paidFee, "2026-12-16"))
    }

    // 5. Attendance monthly & yearly reports
    @Test
    fun `attendance monthly and yearly reports compute accurate counts and percentages`() {
        val student = Student(id = "s1", name = "मीरा", joiningDate = "2026-01-01")
        val records = listOf(
            AttendanceRecord(id = "1", studentId = "s1", date = "2026-12-01", monthKey = "2026-12", year = 2026, status = "PRESENT"),
            AttendanceRecord(id = "2", studentId = "s1", date = "2026-12-02", monthKey = "2026-12", year = 2026, status = "PRESENT"),
            AttendanceRecord(id = "3", studentId = "s1", date = "2026-12-03", monthKey = "2026-12", year = 2026, status = "ABSENT"),
            AttendanceRecord(id = "4", studentId = "s1", date = "2026-11-10", monthKey = "2026-11", year = 2026, status = "PRESENT")
        )
        val dec = CoachingCalculators.computeMonthlyReports(listOf(student), records, "2026-12").first().summary
        assertEquals(2, dec.presentCount)
        assertEquals(1, dec.absentCount)
        assertEquals(67, dec.percentage)

        val yr = CoachingCalculators.computeYearlyReports(listOf(student), records, 2026).first().summary
        assertEquals(3, yr.presentCount)
        assertEquals(1, yr.absentCount)
        assertEquals(75, yr.percentage)
    }

    // 6. WhatsApp helper & Indian rupee formatting
    @Test
    fun `phone normalization and rupee formatting work correctly`() {
        assertEquals("919876543210", WhatsAppHelper.normalizeIndianPhone("9876543210"))
        assertEquals("919876543210", WhatsAppHelper.normalizeIndianPhone("098765 43210"))
        assertEquals("919876543210", WhatsAppHelper.normalizeIndianPhone("+91-98765-43210"))
        assertNull(WhatsAppHelper.normalizeIndianPhone("12345"))

        assertEquals("₹500", CoachingCalculators.formatRupees(500))
        assertEquals("₹1,250", CoachingCalculators.formatRupees(1250))
        assertEquals("₹1,00,000", CoachingCalculators.formatRupees(100000))

        val absentMsg = WhatsAppHelper.buildAbsentMessage("आरव", "2026-12-16")
        assertTrue(absentMsg.contains("विवेक कुमार सर"))
        assertTrue(absentMsg.contains("आरव"))

        val feeMsg = WhatsAppHelper.buildFeeMessage("आरव", "2026-12", 500, 100, "2026-12-10", 6)
        assertTrue(feeMsg.contains("₹400"))
        assertTrue(feeMsg.contains("6 दिन देरी"))
        assertNotNull(feeMsg)
    }
}
