package com.example.domain

import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.FeePayment
import com.example.data.FeeRecord
import com.example.data.Student
import com.example.util.DateUtils
import java.util.Locale
import kotlin.math.roundToInt

data class OverdueFeeInfo(
    val fee: FeeRecord,
    val overdueDays: Int
)

data class StudentFeeSummary(
    val student: Student,
    val fees: List<FeeRecord>,
    val payments: List<FeePayment>,
    val totalAmount: Long,
    val paidAmount: Long,
    val pendingAmount: Long,
    val missingMonths: List<String>,
    val overdueFees: List<OverdueFeeInfo>,
    val unsentCount: Int
) {
    val maxOverdueDays: Int
        get() = overdueFees.maxOfOrNull { it.overdueDays } ?: 0

    val needsFeeReminder: Boolean
        get() = missingMonths.isNotEmpty()

    val reminderText: String
        get() = "${student.name} की फीस बनानी है"
}

data class AttendanceSummary(
    val presentCount: Int,
    val absentCount: Int
) {
    val totalMarked: Int get() = presentCount + absentCount
    val percentage: Int
        get() = if (totalMarked == 0) 0 else ((presentCount * 100.0) / totalMarked).roundToInt()
}

data class StudentAttendanceReport(
    val student: Student,
    val summary: AttendanceSummary
)

object CoachingCalculators {
    private const val MAX_BILLING_MONTHS_SCAN = 60

    /**
     * Computes every monthly billing cycle (YYYY-MM) starting from [joiningDateIso]
     * whose anniversary date is on or before [todayIso] and has no fee created yet.
     * Fees are NEVER created automatically; this powers the "{name} की फीस बनानी है" reminder.
     */
    fun computeMissingFeeMonths(
        joiningDateIso: String,
        existingFees: List<FeeRecord>,
        todayIso: String
    ): List<String> {
        val (joinY, joinM, joinD) = DateUtils.parseDateParts(joiningDateIso) ?: return emptyList()
        if (!DateUtils.isValidIsoDate(joiningDateIso) || !DateUtils.isValidIsoDate(todayIso)) {
            return emptyList()
        }
        if (joiningDateIso > todayIso) return emptyList()

        val existingMonths = existingFees.map { it.monthKey }.toSet()
        val missing = mutableListOf<String>()
        for (offset in 0 until MAX_BILLING_MONTHS_SCAN) {
            val triggerDate = DateUtils.addMonthsClamped(joinY, joinM, joinD, offset)
            if (triggerDate > todayIso) break
            val monthKey = triggerDate.substring(0, 7)
            if (monthKey !in existingMonths) {
                missing.add(monthKey)
            }
        }
        return missing
    }

    /**
     * Returns positive overdue days if [fee] still has a pending balance and [todayIso]
     * is strictly after [fee.dueDate]; otherwise returns 0.
     */
    fun computeOverdueDays(fee: FeeRecord, todayIso: String): Int {
        if (fee.pendingAmount <= 0L) return 0
        if (!DateUtils.isValidIsoDate(fee.dueDate) || !DateUtils.isValidIsoDate(todayIso)) return 0
        return DateUtils.daysBetween(fee.dueDate, todayIso).coerceAtLeast(0)
    }

    fun computeStudentFeeSummary(
        student: Student,
        allStudentFees: List<FeeRecord>,
        allStudentPayments: List<FeePayment>,
        todayIso: String
    ): StudentFeeSummary {
        val sortedFees = allStudentFees.sortedWith(
            compareByDescending<FeeRecord> { it.monthKey }
                .thenByDescending { it.dueDate }
        )
        val sortedPayments = allStudentPayments.sortedWith(
            compareByDescending<FeePayment> { it.paidDate }
                .thenByDescending { it.createdAt?.seconds ?: 0L }
        )
        val total = sortedFees.sumOf { it.amount.coerceAtLeast(0L) }
        val paid = sortedFees.sumOf { it.paidAmount.coerceAtLeast(0L) }
        val pending = (total - paid).coerceAtLeast(0L)
        val missing = computeMissingFeeMonths(student.joiningDate, sortedFees, todayIso)
        val overdue = sortedFees.mapNotNull { fee ->
            val days = computeOverdueDays(fee, todayIso)
            if (days > 0) OverdueFeeInfo(fee, days) else null
        }.sortedByDescending { it.overdueDays }
        val unsent = sortedFees.count { !it.sentToParent }

        return StudentFeeSummary(
            student = student,
            fees = sortedFees,
            payments = sortedPayments,
            totalAmount = total,
            paidAmount = paid,
            pendingAmount = pending,
            missingMonths = missing,
            overdueFees = overdue,
            unsentCount = unsent
        )
    }

    fun computeAttendanceSummary(records: List<AttendanceRecord>): AttendanceSummary {
        var present = 0
        var absent = 0
        for (rec in records) {
            when (rec.parsedStatus()) {
                AttendanceStatus.PRESENT -> present++
                AttendanceStatus.ABSENT -> absent++
                null -> Unit
            }
        }
        return AttendanceSummary(presentCount = present, absentCount = absent)
    }

    fun computeMonthlyReports(
        students: List<Student>,
        records: List<AttendanceRecord>,
        monthKey: String
    ): List<StudentAttendanceReport> {
        val grouped = records
            .filter { it.monthKey == monthKey || it.date.startsWith(monthKey) }
            .groupBy { it.studentId }
        return students.map { student ->
            StudentAttendanceReport(
                student = student,
                summary = computeAttendanceSummary(grouped[student.id].orEmpty())
            )
        }
    }

    fun computeYearlyReports(
        students: List<Student>,
        records: List<AttendanceRecord>,
        year: Int
    ): List<StudentAttendanceReport> {
        val yearPrefix = "$year-"
        val grouped = records
            .filter { it.year.toInt() == year || it.date.startsWith(yearPrefix) }
            .groupBy { it.studentId }
        return students.map { student ->
            StudentAttendanceReport(
                student = student,
                summary = computeAttendanceSummary(grouped[student.id].orEmpty())
            )
        }
    }

    fun distinctBatches(students: List<Student>): List<String> {
        return students
            .map { it.classTime.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    fun formatRupees(amount: Long): String {
        val negative = amount < 0
        val digits = kotlin.math.abs(amount).toString()
        val formatted = if (digits.length <= 3) {
            digits
        } else {
            val lastThree = digits.takeLast(3)
            val rest = digits.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$lastThree"
        }
        return if (negative) "-₹$formatted" else "₹$formatted"
    }

    fun formatMarks(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    fun formatPercent(marks: Double, total: Double): String {
        if (total <= 0.0) return "0%"
        val pct = (marks / total) * 100.0
        return "${pct.roundToInt()}%"
    }
}
