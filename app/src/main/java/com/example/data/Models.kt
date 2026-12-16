package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AttendanceStatus {
    PRESENT,
    ABSENT;

    companion object {
        fun fromRaw(raw: String): AttendanceStatus? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

enum class NoticeTargetType {
    BATCH,
    STUDENT;

    companion object {
        fun fromRaw(raw: String): NoticeTargetType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BATCH
    }
}

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val name: String = "",
    val joiningDate: String = "",
    val parentWhatsapp: String = "",
    val classTime: String = "",
    val activeInviteToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Invite(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val batch: String = "",
    val active: Boolean = false,
    val claimedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ParentLink(
    @DocumentId val id: String = "",
    val parentUid: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val batch: String = "",
    val inviteToken: String = "",
    val active: Boolean = false,
    val parentEmail: String = "",
    val parentName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val date: String = "",
    val monthKey: String = "",
    val year: Long = 0L,
    val batch: String = "",
    val status: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): AttendanceStatus? = AttendanceStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class FeeRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val amount: Long = 0L,
    val paidAmount: Long = 0L,
    val monthKey: String = "",
    val dueDate: String = "",
    val sentToParent: Boolean = false,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val pendingAmount: Long
        get() = (amount - paidAmount).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class FeePayment(
    @DocumentId val id: String = "",
    val feeId: String = "",
    val studentId: String = "",
    val amount: Long = 0L,
    val paidDate: String = "",
    val method: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestScore(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val testName: String = "",
    val date: String = "",
    val marks: Double = 0.0,
    val totalMarks: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val percentage: Double
        get() = if (totalMarks > 0.0) (marks / totalMarks) * 100.0 else 0.0
}

@Keep
@IgnoreExtraProperties
data class Notice(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val targetType: String = NoticeTargetType.BATCH.name,
    val targetBatch: String = "",
    val targetStudentId: String = "",
    val targetStudentName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedTargetType(): NoticeTargetType = NoticeTargetType.fromRaw(targetType)
}
