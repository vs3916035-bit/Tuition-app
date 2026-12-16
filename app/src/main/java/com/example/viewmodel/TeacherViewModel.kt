package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CoachingRepository
import com.example.data.FeePayment
import com.example.data.FeeRecord
import com.example.data.Invite
import com.example.data.Notice
import com.example.data.NoticeTargetType
import com.example.data.ParentLink
import com.example.data.Student
import com.example.data.TestScore
import com.example.data.UiState
import com.example.data.findFirestoreException
import com.example.data.toFriendlyHindiError
import com.example.domain.CoachingCalculators
import com.example.domain.StudentFeeSummary
import com.example.util.DateUtils
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TeacherDashboardData(
    val students: List<Student> = emptyList(),
    val invites: List<Invite> = emptyList(),
    val parentLinks: List<ParentLink> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val fees: List<FeeRecord> = emptyList(),
    val payments: List<FeePayment> = emptyList(),
    val scores: List<TestScore> = emptyList(),
    val notices: List<Notice> = emptyList(),
    val batches: List<String> = emptyList(),
    val feeSummaries: List<StudentFeeSummary> = emptyList(),
    val todayIso: String = DateUtils.todayIso()
) {
    val reminderCount: Int get() = feeSummaries.count { it.needsFeeReminder }
    val overdueStudentCount: Int get() = feeSummaries.count { it.overdueFees.isNotEmpty() }
    val totalPendingFees: Long get() = feeSummaries.sumOf { it.pendingAmount }
    val totalCollectedFees: Long get() = feeSummaries.sumOf { it.paidAmount }
}

private data class RosterBundle(
    val students: List<Student>,
    val invites: List<Invite>,
    val parentLinks: List<ParentLink>
)

private data class AcademicBundle(
    val attendance: List<AttendanceRecord>,
    val fees: List<FeeRecord>,
    val payments: List<FeePayment>,
    val scores: List<TestScore>,
    val notices: List<Notice>
)

@OptIn(ExperimentalCoroutinesApi::class)
class TeacherViewModel(
    private val repository: CoachingRepository,
    @Suppress("unused") val currentUserId: String
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _lastCreatedInvite = MutableStateFlow<Pair<String, String>?>(null)
    val lastCreatedInvite: StateFlow<Pair<String, String>?> = _lastCreatedInvite.asStateFlow()

    val uiState: StateFlow<UiState<TeacherDashboardData>> = retryTrigger
        .flatMapLatest {
            val rosterFlow = combine(
                repository.observeAllStudents(),
                repository.observeAllInvites(),
                repository.observeAllParentLinks(),
                ::RosterBundle
            )
            val academicFlow = combine(
                repository.observeAllAttendance(),
                repository.observeAllFees(),
                repository.observeAllPayments(),
                repository.observeAllScores(),
                repository.observeAllNotices(),
                ::AcademicBundle
            )
            combine(rosterFlow, academicFlow) { roster, academic ->
                val today = DateUtils.todayIso()
                val sortedStudents = roster.students.sortedBy { it.name.lowercase() }
                val sortedScores = academic.scores.sortedWith(
                    compareByDescending<TestScore> { it.date }
                        .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                )
                val sortedNotices = academic.notices.sortedWith(
                    compareByDescending<Notice> { it.createdAt ?: Timestamp(0, 0) }
                )
                val feesByStudent = academic.fees.groupBy { it.studentId }
                val paymentsByStudent = academic.payments.groupBy { it.studentId }
                val feeSummaries = sortedStudents.map { student ->
                    CoachingCalculators.computeStudentFeeSummary(
                        student = student,
                        allStudentFees = feesByStudent[student.id].orEmpty(),
                        allStudentPayments = paymentsByStudent[student.id].orEmpty(),
                        todayIso = today
                    )
                }
                TeacherDashboardData(
                    students = sortedStudents,
                    invites = roster.invites,
                    parentLinks = roster.parentLinks,
                    attendance = academic.attendance,
                    fees = academic.fees,
                    payments = academic.payments,
                    scores = sortedScores,
                    notices = sortedNotices,
                    batches = CoachingCalculators.distinctBatches(sortedStudents),
                    feeSummaries = feeSummaries,
                    todayIso = today
                )
            }
                .map<TeacherDashboardData, UiState<TeacherDashboardData>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = findFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing teacher dashboard", fsErr ?: error)
                    emit(UiState.Error(toFriendlyHindiError(fsErr ?: error)))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun retry() {
        retryTrigger.value += 1
    }

    fun clearLastCreatedInvite() {
        _lastCreatedInvite.value = null
    }

    private fun currentData(): TeacherDashboardData? =
        (uiState.value as? UiState.Success)?.data

    private fun runMutation(
        successMessage: String? = null,
        block: suspend () -> Result<*>
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val result = block()
                result.onSuccess {
                    if (!successMessage.isNullOrBlank()) {
                        _messages.tryEmit(successMessage)
                    }
                }.onFailure { err ->
                    _messages.tryEmit(toFriendlyHindiError(err))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    // --- Students ---

    fun addStudent(name: String, joiningDate: String, parentWhatsapp: String, classTime: String) {
        runMutation("छात्र सफलतापूर्वक जुड़ गया।") {
            repository.addStudent(name, joiningDate, parentWhatsapp, classTime)
        }
    }

    fun updateStudent(
        student: Student,
        name: String,
        joiningDate: String,
        parentWhatsapp: String,
        classTime: String
    ) {
        val data = currentData()
        runMutation("छात्र विवरण अपडेट हो गया।") {
            repository.updateStudent(
                student = student,
                name = name,
                joiningDate = joiningDate,
                parentWhatsapp = parentWhatsapp,
                classTime = classTime,
                relatedInvites = data?.invites.orEmpty(),
                relatedLinks = data?.parentLinks.orEmpty()
            )
        }
    }

    fun deleteStudent(student: Student) {
        val data = currentData()
        runMutation("${student.name} का रिकॉर्ड हटा दिया गया।") {
            repository.deleteStudentAndData(
                studentId = student.id,
                invites = data?.invites.orEmpty(),
                links = data?.parentLinks.orEmpty(),
                attendance = data?.attendance.orEmpty(),
                fees = data?.fees.orEmpty(),
                payments = data?.payments.orEmpty(),
                scores = data?.scores.orEmpty(),
                notices = data?.notices.orEmpty()
            )
        }
    }

    // --- Invites ---

    fun createInvite(student: Student) {
        val data = currentData()
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.createInviteForStudent(
                    student = student,
                    existingInvites = data?.invites.orEmpty(),
                    existingLinks = data?.parentLinks.orEmpty()
                ).onSuccess { token ->
                    _lastCreatedInvite.value = student.id to token
                    _messages.tryEmit("नया निजी निमंत्रण लिंक बन गया।")
                }.onFailure { err ->
                    _messages.tryEmit(toFriendlyHindiError(err))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun cancelInvite(student: Student) {
        val data = currentData()
        runMutation("निमंत्रण लिंक और अभिभावक पहुंच रद्द कर दी गई।") {
            repository.cancelInviteForStudent(
                student = student,
                existingInvites = data?.invites.orEmpty(),
                existingLinks = data?.parentLinks.orEmpty()
            )
        }
    }

    // --- Attendance ---

    fun markAttendance(student: Student, dateIso: String, status: AttendanceStatus) {
        viewModelScope.launch {
            repository.setAttendance(student, dateIso, status).onFailure { err ->
                _messages.tryEmit(toFriendlyHindiError(err))
            }
        }
    }

    // --- Fees & Payments ---

    fun createFee(
        student: Student,
        amount: Long,
        monthKey: String,
        dueDate: String,
        note: String,
        sendImmediately: Boolean,
        onCreated: ((String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.createFee(student, amount, monthKey, dueDate, note, sendImmediately)
                    .onSuccess { feeId ->
                        val msg = if (sendImmediately) {
                            "फीस बनाई और अभिभावक ऐप में भेजी गई।"
                        } else {
                            "फीस सहेजी गई (अभी भेजी नहीं गई)।"
                        }
                        _messages.tryEmit(msg)
                        onCreated?.invoke(feeId)
                    }
                    .onFailure { err ->
                        _messages.tryEmit(toFriendlyHindiError(err))
                    }
            } finally {
                _busy.value = false
            }
        }
    }

    fun sendFeeToParent(fee: FeeRecord, onSent: (() -> Unit)? = null) {
        viewModelScope.launch {
            _busy.value = true
            try {
                if (fee.sentToParent) {
                    onSent?.invoke()
                } else {
                    repository.markFeeSent(fee.id)
                        .onSuccess {
                            _messages.tryEmit("फीस अभिभावक ऐप में भेज दी गई।")
                            onSent?.invoke()
                        }
                        .onFailure { err ->
                            _messages.tryEmit(toFriendlyHindiError(err))
                        }
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun recordPayment(fee: FeeRecord, amount: Long, paidDate: String, method: String, note: String) {
        runMutation("भुगतान दर्ज हो गया।") {
            repository.recordPayment(fee, amount, paidDate, method, note)
        }
    }

    fun deleteFee(fee: FeeRecord) {
        val data = currentData()
        runMutation("फीस रिकॉर्ड हटा दिया गया।") {
            repository.deleteFeeWithPayments(fee.id, data?.payments.orEmpty())
        }
    }

    // --- Scores ---

    fun addScore(student: Student, testName: String, dateIso: String, marks: Double, totalMarks: Double) {
        runMutation("टेस्ट अंक दर्ज हो गए।") {
            repository.addScore(student, testName, dateIso, marks, totalMarks)
        }
    }

    fun deleteScore(score: TestScore) {
        runMutation("टेस्ट अंक हटा दिए गए।") {
            repository.deleteScore(score.id)
        }
    }

    // --- Notices ---

    fun addNotice(
        title: String,
        message: String,
        targetType: NoticeTargetType,
        targetBatch: String,
        targetStudent: Student?
    ) {
        runMutation("सूचना भेज दी गई।") {
            repository.addNotice(title, message, targetType, targetBatch, targetStudent)
        }
    }

    fun deleteNotice(notice: Notice) {
        runMutation("सूचना हटा दी गई।") {
            repository.deleteNotice(notice.id)
        }
    }

    companion object {
        private const val TAG = "TeacherVM"
    }
}
