package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.CoachingRepository
import com.example.data.FeePayment
import com.example.data.FeeRecord
import com.example.data.Notice
import com.example.data.ParentLink
import com.example.data.Student
import com.example.data.TestScore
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ParentPortalState {
    data object Loading : ParentPortalState
    data class Unlinked(val revokedNotice: Boolean = false) : ParentPortalState
    data class Linked(
        val link: ParentLink,
        val student: Student,
        val attendance: List<AttendanceRecord>,
        val feeSummary: StudentFeeSummary,
        val scores: List<TestScore>,
        val notices: List<Notice>,
        val todayIso: String
    ) : ParentPortalState
    data class Error(val message: String) : ParentPortalState
}

private data class ChildCoreBundle(
    val student: Student?,
    val attendance: List<AttendanceRecord>,
    val fees: List<FeeRecord>,
    val payments: List<FeePayment>
)

private data class ChildExtraBundle(
    val scores: List<TestScore>,
    val studentNotices: List<Notice>,
    val batchNotices: List<Notice>
)

@OptIn(ExperimentalCoroutinesApi::class)
class ParentViewModel(
    private val repository: CoachingRepository,
    private val currentUserId: String,
    private val parentEmail: String,
    private val parentName: String
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private var everLinkedInSession = false

    private val _redeeming = MutableStateFlow(false)
    val redeeming: StateFlow<Boolean> = _redeeming.asStateFlow()

    private val _redeemError = MutableStateFlow<String?>(null)
    val redeemError: StateFlow<String?> = _redeemError.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val portalState: StateFlow<ParentPortalState> = retryTrigger
        .flatMapLatest {
            repository.observeMyParentLink(currentUserId)
                .flatMapLatest { link ->
                    if (link == null || !link.active) {
                        flowOf<ParentPortalState>(ParentPortalState.Unlinked(revokedNotice = everLinkedInSession))
                    } else {
                        everLinkedInSession = true
                        val coreFlow = combine(
                            repository.observeStudentById(link.studentId),
                            repository.observeAttendanceForStudent(link.studentId),
                            repository.observeSentFeesForStudent(link.studentId),
                            repository.observePaymentsForStudent(link.studentId),
                            ::ChildCoreBundle
                        )
                        val extraFlow = combine(
                            repository.observeScoresForStudent(link.studentId),
                            repository.observeNoticesForStudent(link.studentId),
                            repository.observeNoticesForBatch(link.batch),
                            ::ChildExtraBundle
                        )
                        combine(coreFlow, extraFlow) { core, extra ->
                            val today = DateUtils.todayIso()
                            val student = core.student ?: Student(
                                id = link.studentId,
                                name = link.studentName,
                                classTime = link.batch
                            )
                            val feeSummary = CoachingCalculators.computeStudentFeeSummary(
                                student = student,
                                allStudentFees = core.fees,
                                allStudentPayments = core.payments,
                                todayIso = today
                            )
                            val sortedAttendance = core.attendance.sortedByDescending { it.date }
                            val sortedScores = extra.scores.sortedWith(
                                compareByDescending<TestScore> { it.date }
                                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                            )
                            val mergedNotices = (extra.studentNotices + extra.batchNotices)
                                .distinctBy { it.id }
                                .sortedWith(compareByDescending<Notice> { it.createdAt ?: Timestamp(0, 0) })
                            ParentPortalState.Linked(
                                link = link,
                                student = student,
                                attendance = sortedAttendance,
                                feeSummary = feeSummary,
                                scores = sortedScores,
                                notices = mergedNotices,
                                todayIso = today
                            )
                        }.map<ParentPortalState.Linked, ParentPortalState> { it }
                            .catch { childErr ->
                                val fsErr = findFirestoreException(childErr)
                                if (fsErr == null && childErr is CancellationException) throw childErr
                                Log.w(TAG, "Error observing child data", fsErr ?: childErr)
                                emit(ParentPortalState.Error(toFriendlyHindiError(fsErr ?: childErr)))
                            }
                    }
                }
                .catch { linkErr ->
                    val fsErr = findFirestoreException(linkErr)
                    if (fsErr == null && linkErr is CancellationException) throw linkErr
                    Log.w(TAG, "Error observing parent link", fsErr ?: linkErr)
                    emit(ParentPortalState.Error(toFriendlyHindiError(fsErr ?: linkErr)))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ParentPortalState.Loading
        )

    fun retry() {
        retryTrigger.value += 1
    }

    fun clearRedeemError() {
        _redeemError.value = null
    }

    fun redeemInvite(rawInput: String, onSuccess: () -> Unit = {}) {
        if (rawInput.isBlank()) {
            _redeemError.value = "कृपया निमंत्रण लिंक या कोड डालें।"
            return
        }
        viewModelScope.launch {
            _redeeming.value = true
            _redeemError.value = null
            try {
                repository.redeemInvite(
                    rawInput = rawInput,
                    parentUid = currentUserId,
                    parentEmail = parentEmail,
                    parentName = parentName
                ).onSuccess { studentName ->
                    _messages.tryEmit("$studentName की प्रोफ़ाइल से जुड़ गए।")
                    onSuccess()
                }.onFailure { err ->
                    _redeemError.value = toFriendlyHindiError(
                        err,
                        "निमंत्रण लिंक स्वीकार नहीं हो सका। कृपया कोड दोबारा जांचें।"
                    )
                }
            } finally {
                _redeeming.value = false
            }
        }
    }

    companion object {
        private const val TAG = "ParentVM"
    }
}
