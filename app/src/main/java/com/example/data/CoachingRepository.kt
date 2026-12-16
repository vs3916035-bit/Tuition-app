package com.example.data

import android.content.Context
import com.example.R
import com.example.util.DateUtils
import com.example.util.TokenUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CoachingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("कृपया पहले Google से लॉगिन करें।")
    }

    private fun <T> Query.observeTypedList(
        clazz: Class<T>,
        path: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            this@observeTypedList.snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = findFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path, auth)
                    }
                    throw error
                }
        )
    }

    private fun <T> DocumentReference.observeTypedDoc(
        clazz: Class<T>,
        path: String
    ): Flow<T?> = flow {
        val uid = requireUserId()
        emitAll(
            this@observeTypedDoc.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val fsErr = findFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path, auth)
                    }
                    throw error
                }
        )
    }

    // --- Admin Streams ---

    fun observeAllStudents(): Flow<List<Student>> =
        db.collection(COL_STUDENTS).observeTypedList(Student::class.java, COL_STUDENTS)

    fun observeAllInvites(): Flow<List<Invite>> =
        db.collection(COL_INVITES).observeTypedList(Invite::class.java, COL_INVITES)

    fun observeAllParentLinks(): Flow<List<ParentLink>> =
        db.collection(COL_PARENT_LINKS).observeTypedList(ParentLink::class.java, COL_PARENT_LINKS)

    fun observeAllAttendance(): Flow<List<AttendanceRecord>> =
        db.collection(COL_ATTENDANCE).observeTypedList(AttendanceRecord::class.java, COL_ATTENDANCE)

    fun observeAllFees(): Flow<List<FeeRecord>> =
        db.collection(COL_FEES).observeTypedList(FeeRecord::class.java, COL_FEES)

    fun observeAllPayments(): Flow<List<FeePayment>> =
        db.collection(COL_PAYMENTS).observeTypedList(FeePayment::class.java, COL_PAYMENTS)

    fun observeAllScores(): Flow<List<TestScore>> =
        db.collection(COL_SCORES).observeTypedList(TestScore::class.java, COL_SCORES)

    fun observeAllNotices(): Flow<List<Notice>> =
        db.collection(COL_NOTICES).observeTypedList(Notice::class.java, COL_NOTICES)

    // --- Parent Scoped Streams (Aligned 1:1 with firestore.rules allow list/get) ---

    fun observeMyParentLink(parentUid: String): Flow<ParentLink?> {
        if (parentUid.isBlank()) return flow { emit(null) }
        val path = "$COL_PARENT_LINKS/$parentUid"
        return db.collection(COL_PARENT_LINKS).document(parentUid)
            .observeTypedDoc(ParentLink::class.java, path)
    }

    fun observeStudentById(studentId: String): Flow<Student?> {
        val path = "$COL_STUDENTS/$studentId"
        return db.collection(COL_STUDENTS).document(studentId)
            .observeTypedDoc(Student::class.java, path)
    }

    fun observeAttendanceForStudent(studentId: String): Flow<List<AttendanceRecord>> =
        db.collection(COL_ATTENDANCE)
            .whereEqualTo("studentId", studentId)
            .observeTypedList(AttendanceRecord::class.java, "$COL_ATTENDANCE?studentId=$studentId")

    fun observeSentFeesForStudent(studentId: String): Flow<List<FeeRecord>> =
        db.collection(COL_FEES)
            .whereEqualTo("studentId", studentId)
            .whereEqualTo("sentToParent", true)
            .observeTypedList(FeeRecord::class.java, "$COL_FEES?studentId=$studentId&sentToParent=true")

    fun observePaymentsForStudent(studentId: String): Flow<List<FeePayment>> =
        db.collection(COL_PAYMENTS)
            .whereEqualTo("studentId", studentId)
            .observeTypedList(FeePayment::class.java, "$COL_PAYMENTS?studentId=$studentId")

    fun observeScoresForStudent(studentId: String): Flow<List<TestScore>> =
        db.collection(COL_SCORES)
            .whereEqualTo("studentId", studentId)
            .observeTypedList(TestScore::class.java, "$COL_SCORES?studentId=$studentId")

    fun observeNoticesForStudent(studentId: String): Flow<List<Notice>> =
        db.collection(COL_NOTICES)
            .whereEqualTo("targetType", NoticeTargetType.STUDENT.name)
            .whereEqualTo("targetStudentId", studentId)
            .observeTypedList(Notice::class.java, "$COL_NOTICES?targetStudentId=$studentId")

    fun observeNoticesForBatch(batch: String): Flow<List<Notice>> =
        if (batch.isBlank()) {
            flow { emit(emptyList()) }
        } else {
            db.collection(COL_NOTICES)
                .whereEqualTo("targetType", NoticeTargetType.BATCH.name)
                .whereEqualTo("targetBatch", batch)
                .observeTypedList(Notice::class.java, "$COL_NOTICES?targetBatch=$batch")
        }

    // --- Admin Mutations: Students ---

    suspend fun addStudent(
        name: String,
        joiningDate: String,
        parentWhatsapp: String,
        classTime: String
    ): Result<String> {
        val cleanName = name.trim()
        val cleanDate = joiningDate.trim()
        val cleanPhone = parentWhatsapp.trim()
        val cleanBatch = classTime.trim()
        var path = COL_STUDENTS
        return try {
            requireUserId()
            require(cleanName.length in 1..80) { "छात्र का नाम 1 से 80 अक्षरों का होना चाहिए।" }
            require(DateUtils.isValidIsoDate(cleanDate)) { "कृपया सही जुड़ने की तारीख चुनें।" }
            require(cleanPhone.length <= 20) { "WhatsApp नंबर बहुत लंबा है।" }
            require(cleanBatch.length <= 40) { "बैच/समय 40 अक्षरों से कम होना चाहिए।" }

            val docRef = db.collection(COL_STUDENTS).document()
            path = docRef.path
            val payload = mapOf(
                "name" to cleanName,
                "joiningDate" to cleanDate,
                "parentWhatsapp" to cleanPhone,
                "classTime" to cleanBatch,
                "activeInviteToken" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun updateStudent(
        student: Student,
        name: String,
        joiningDate: String,
        parentWhatsapp: String,
        classTime: String,
        relatedInvites: List<Invite>,
        relatedLinks: List<ParentLink>
    ): Result<Unit> {
        val cleanName = name.trim()
        val cleanDate = joiningDate.trim()
        val cleanPhone = parentWhatsapp.trim()
        val cleanBatch = classTime.trim()
        val path = "$COL_STUDENTS/${student.id}"
        return try {
            requireUserId()
            require(student.id.isNotBlank()) { "छात्र आईडी मान्य नहीं है।" }
            require(cleanName.length in 1..80) { "छात्र का नाम 1 से 80 अक्षरों का होना चाहिए।" }
            require(DateUtils.isValidIsoDate(cleanDate)) { "कृपया सही जुड़ने की तारीख चुनें।" }
            require(cleanPhone.length <= 20) { "WhatsApp नंबर बहुत लंबा है।" }
            require(cleanBatch.length <= 40) { "बैच/समय 40 अक्षरों से कम होना चाहिए।" }

            val batch = db.batch()
            val now = FieldValue.serverTimestamp()
            batch.update(
                db.collection(COL_STUDENTS).document(student.id),
                mapOf(
                    "name" to cleanName,
                    "joiningDate" to cleanDate,
                    "parentWhatsapp" to cleanPhone,
                    "classTime" to cleanBatch,
                    "updatedAt" to now
                )
            )
            relatedInvites.filter { it.studentId == student.id && it.id.isNotBlank() }.forEach { inv ->
                batch.update(
                    db.collection(COL_INVITES).document(inv.id),
                    mapOf("studentName" to cleanName, "batch" to cleanBatch, "updatedAt" to now)
                )
            }
            relatedLinks.filter { it.studentId == student.id && it.id.isNotBlank() }.forEach { link ->
                batch.update(
                    db.collection(COL_PARENT_LINKS).document(link.id),
                    mapOf("studentName" to cleanName, "batch" to cleanBatch, "updatedAt" to now)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentAndData(
        studentId: String,
        invites: List<Invite>,
        links: List<ParentLink>,
        attendance: List<AttendanceRecord>,
        fees: List<FeeRecord>,
        payments: List<FeePayment>,
        scores: List<TestScore>,
        notices: List<Notice>
    ): Result<Unit> {
        val path = "$COL_STUDENTS/$studentId"
        return try {
            requireUserId()
            require(studentId.isNotBlank()) { "छात्र आईडी मान्य नहीं है।" }
            val refs = mutableListOf<DocumentReference>()
            refs.add(db.collection(COL_STUDENTS).document(studentId))
            invites.filter { it.studentId == studentId && it.id.isNotBlank() }
                .forEach { refs.add(db.collection(COL_INVITES).document(it.id)) }
            links.filter { it.studentId == studentId && it.id.isNotBlank() }
                .forEach { refs.add(db.collection(COL_PARENT_LINKS).document(it.id)) }
            attendance.filter { it.studentId == studentId && it.id.isNotBlank() }
                .forEach { refs.add(db.collection(COL_ATTENDANCE).document(it.id)) }
            fees.filter { it.studentId == studentId && it.id.isNotBlank() }
                .forEach { refs.add(db.collection(COL_FEES).document(it.id)) }
            payments.filter { it.studentId == studentId && it.id.isNotBlank() }
                .forEach { refs.add(db.collection(COL_PAYMENTS).document(it.id)) }
            scores.filter { it.studentId == studentId && it.id.isNotBlank() }
                .forEach { refs.add(db.collection(COL_SCORES).document(it.id)) }
            notices.filter {
                it.parsedTargetType() == NoticeTargetType.STUDENT &&
                    it.targetStudentId == studentId &&
                    it.id.isNotBlank()
            }.forEach { refs.add(db.collection(COL_NOTICES).document(it.id)) }

            refs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }

    // --- Admin Mutations: Private Invite Links ---

    suspend fun createInviteForStudent(
        student: Student,
        existingInvites: List<Invite>,
        existingLinks: List<ParentLink>
    ): Result<String> {
        val token = TokenUtils.generateInviteToken()
        val path = "$COL_INVITES/$token"
        return try {
            requireUserId()
            require(student.id.isNotBlank()) { "छात्र आईडी मान्य नहीं है।" }
            val batch = db.batch()
            val now = FieldValue.serverTimestamp()

            existingInvites.filter { it.studentId == student.id && it.active && it.id.isNotBlank() }
                .forEach { old ->
                    batch.update(
                        db.collection(COL_INVITES).document(old.id),
                        mapOf("active" to false, "updatedAt" to now)
                    )
                }
            existingLinks.filter { it.studentId == student.id && it.id.isNotBlank() }
                .forEach { link ->
                    batch.delete(db.collection(COL_PARENT_LINKS).document(link.id))
                }

            batch.set(
                db.collection(COL_INVITES).document(token),
                mapOf(
                    "studentId" to student.id,
                    "studentName" to student.name,
                    "batch" to student.classTime,
                    "active" to true,
                    "claimedByUid" to "",
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
            batch.update(
                db.collection(COL_STUDENTS).document(student.id),
                mapOf(
                    "activeInviteToken" to token,
                    "updatedAt" to now
                )
            )
            batch.commit().await()
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun cancelInviteForStudent(
        student: Student,
        existingInvites: List<Invite>,
        existingLinks: List<ParentLink>
    ): Result<Unit> {
        val path = "$COL_STUDENTS/${student.id}"
        return try {
            requireUserId()
            require(student.id.isNotBlank()) { "छात्र आईडी मान्य नहीं है।" }
            val batch = db.batch()
            val now = FieldValue.serverTimestamp()

            val tokensToCancel = existingInvites
                .filter { it.studentId == student.id && it.active && it.id.isNotBlank() }
                .map { it.id }
                .toSet()
            tokensToCancel.forEach { tok ->
                batch.update(
                    db.collection(COL_INVITES).document(tok),
                    mapOf("active" to false, "updatedAt" to now)
                )
            }
            existingLinks.filter { it.studentId == student.id && it.id.isNotBlank() }
                .forEach { link ->
                    batch.delete(db.collection(COL_PARENT_LINKS).document(link.id))
                }
            batch.update(
                db.collection(COL_STUDENTS).document(student.id),
                mapOf("activeInviteToken" to "", "updatedAt" to now)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    // --- Parent Mutation: Redeem Invite Link ---

    suspend fun redeemInvite(
        rawInput: String,
        parentUid: String,
        parentEmail: String,
        parentName: String
    ): Result<String> {
        val token = TokenUtils.extractInviteToken(rawInput)
            ?: return Result.failure(IllegalArgumentException("यह निमंत्रण लिंक या कोड सही नहीं है। कृपया पूरा लिंक या कोड पेस्ट करें।"))
        val invitePath = "$COL_INVITES/$token"
        return try {
            val uid = requireUserId()
            check(uid == parentUid) { "खाता बदल गया है। कृपया फिर से लॉगिन करें।" }

            val inviteSnap = try {
                db.collection(COL_INVITES).document(token).get().await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return Result.failure(
                        IllegalStateException("यह निमंत्रण लिंक गलत, उपयोग हो चुका या शिक्षक द्वारा रद्द कर दिया गया है।")
                    )
                }
                throw e
            }

            if (!inviteSnap.exists()) {
                return Result.failure(IllegalStateException("यह निमंत्रण लिंक नहीं मिला।"))
            }
            val invite = inviteSnap.toObject(Invite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("निमंत्रण जानकारी पढ़ी नहीं जा सकी।"))

            if (!invite.active) {
                return Result.failure(IllegalStateException("यह निमंत्रण लिंक रद्द हो चुका है। शिक्षक से नया लिंक मांगें।"))
            }
            if (invite.claimedByUid.isNotBlank() && invite.claimedByUid != uid) {
                return Result.failure(IllegalStateException("यह निमंत्रण लिंक पहले से किसी और खाते से जुड़ा है।"))
            }

            val batch = db.batch()
            val now = FieldValue.serverTimestamp()
            batch.update(
                db.collection(COL_INVITES).document(token),
                mapOf(
                    "claimedByUid" to uid,
                    "updatedAt" to now
                )
            )
            batch.set(
                db.collection(COL_PARENT_LINKS).document(uid),
                mapOf(
                    "parentUid" to uid,
                    "studentId" to invite.studentId,
                    "studentName" to invite.studentName,
                    "batch" to invite.batch,
                    "inviteToken" to token,
                    "active" to true,
                    "parentEmail" to parentEmail.trim().take(120),
                    "parentName" to parentName.trim().take(80),
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
            batch.commit().await()
            Result.success(invite.studentName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, invitePath, auth)
            Result.failure(e)
        }
    }

    // --- Admin Mutations: Attendance ---

    suspend fun setAttendance(
        student: Student,
        dateIso: String,
        status: AttendanceStatus
    ): Result<Unit> {
        val recordId = "${student.id}_$dateIso"
        val path = "$COL_ATTENDANCE/$recordId"
        return try {
            requireUserId()
            require(student.id.isNotBlank()) { "छात्र आईडी मान्य नहीं है।" }
            require(DateUtils.isValidIsoDate(dateIso)) { "तारीख मान्य नहीं है।" }

            val docRef = db.collection(COL_ATTENDANCE).document(recordId)
            val snap = docRef.get().await()
            val now = FieldValue.serverTimestamp()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "studentName" to student.name,
                        "batch" to student.classTime,
                        "status" to status.name,
                        "updatedAt" to now
                    )
                ).await()
            } else {
                val monthKey = dateIso.substring(0, 7)
                val year = dateIso.substring(0, 4).toLong()
                docRef.set(
                    mapOf(
                        "studentId" to student.id,
                        "studentName" to student.name,
                        "date" to dateIso,
                        "monthKey" to monthKey,
                        "year" to year,
                        "batch" to student.classTime,
                        "status" to status.name,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(e)
        }
    }

    // --- Admin Mutations: Fees & Payments ---

    suspend fun createFee(
        student: Student,
        amount: Long,
        monthKey: String,
        dueDate: String,
        note: String,
        sendImmediately: Boolean
    ): Result<String> {
        var path = COL_FEES
        return try {
            requireUserId()
            require(student.id.isNotBlank()) { "छात्र आईडी मान्य नहीं है।" }
            require(amount in 1L..1_000_000L) { "फीस राशि ₹1 से ₹10,00,000 के बीच होनी चाहिए।" }
            require(DateUtils.isValidMonthKey(monthKey)) { "कृपया सही महीना चुनें।" }
            require(DateUtils.isValidIsoDate(dueDate)) { "कृपया सही अंतिम तिथि चुनें।" }
            val cleanNote = note.trim()
            require(cleanNote.length <= 200) { "नोट 200 अक्षरों से कम होना चाहिए।" }

            val docRef = db.collection(COL_FEES).document()
            path = docRef.path
            val now = FieldValue.serverTimestamp()
            docRef.set(
                mapOf(
                    "studentId" to student.id,
                    "studentName" to student.name,
                    "amount" to amount,
                    "paidAmount" to 0L,
                    "monthKey" to monthKey,
                    "dueDate" to dueDate,
                    "sentToParent" to sendImmediately,
                    "note" to cleanNote,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun markFeeSent(feeId: String): Result<Unit> {
        val path = "$COL_FEES/$feeId"
        return try {
            requireUserId()
            require(feeId.isNotBlank()) { "फीस आईडी मान्य नहीं है।" }
            db.collection(COL_FEES).document(feeId)
                .update(
                    mapOf(
                        "sentToParent" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(
        fee: FeeRecord,
        amount: Long,
        paidDate: String,
        method: String,
        note: String
    ): Result<Unit> {
        val path = "$COL_FEES/${fee.id}"
        return try {
            requireUserId()
            require(fee.id.isNotBlank()) { "फीस आईडी मान्य नहीं है।" }
            val remaining = fee.pendingAmount
            require(remaining > 0L) { "यह फीस पहले से पूरी जमा है।" }
            require(amount in 1L..remaining) { "भुगतान राशि ₹1 से ₹$remaining के बीच होनी चाहिए।" }
            require(DateUtils.isValidIsoDate(paidDate)) { "कृपया सही भुगतान तारीख चुनें।" }
            val cleanMethod = method.trim().take(30).ifBlank { "नकद" }
            val cleanNote = note.trim().take(120)

            val batch = db.batch()
            val now = FieldValue.serverTimestamp()
            val paymentRef = db.collection(COL_PAYMENTS).document()
            batch.set(
                paymentRef,
                mapOf(
                    "feeId" to fee.id,
                    "studentId" to fee.studentId,
                    "amount" to amount,
                    "paidDate" to paidDate,
                    "method" to cleanMethod,
                    "note" to cleanNote,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
            batch.update(
                db.collection(COL_FEES).document(fee.id),
                mapOf(
                    "paidAmount" to (fee.paidAmount + amount),
                    "sentToParent" to true,
                    "updatedAt" to now
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteFeeWithPayments(feeId: String, relatedPayments: List<FeePayment>): Result<Unit> {
        val path = "$COL_FEES/$feeId"
        return try {
            requireUserId()
            require(feeId.isNotBlank()) { "फीस आईडी मान्य नहीं है।" }
            val batch = db.batch()
            batch.delete(db.collection(COL_FEES).document(feeId))
            relatedPayments.filter { it.feeId == feeId && it.id.isNotBlank() }.forEach { p ->
                batch.delete(db.collection(COL_PAYMENTS).document(p.id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }

    // --- Admin Mutations: Test Scores ---

    suspend fun addScore(
        student: Student,
        testName: String,
        dateIso: String,
        marks: Double,
        totalMarks: Double
    ): Result<Unit> {
        var path = COL_SCORES
        return try {
            requireUserId()
            require(student.id.isNotBlank()) { "छात्र चुनें।" }
            val cleanTest = testName.trim()
            require(cleanTest.length in 1..100) { "टेस्ट का नाम 1 से 100 अक्षरों का होना चाहिए।" }
            require(DateUtils.isValidIsoDate(dateIso)) { "कृपया सही तारीख चुनें।" }
            require(totalMarks > 0.0 && totalMarks <= 10000.0) { "कुल अंक 0 से अधिक होने चाहिए।" }
            require(marks >= 0.0 && marks <= totalMarks) { "प्राप्त अंक 0 और कुल अंक के बीच होने चाहिए।" }

            val docRef = db.collection(COL_SCORES).document()
            path = docRef.path
            val now = FieldValue.serverTimestamp()
            docRef.set(
                mapOf(
                    "studentId" to student.id,
                    "studentName" to student.name,
                    "testName" to cleanTest,
                    "date" to dateIso,
                    "marks" to marks,
                    "totalMarks" to totalMarks,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteScore(scoreId: String): Result<Unit> {
        val path = "$COL_SCORES/$scoreId"
        return try {
            requireUserId()
            require(scoreId.isNotBlank()) { "अंक आईडी मान्य नहीं है।" }
            db.collection(COL_SCORES).document(scoreId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }

    // --- Admin Mutations: Notices ---

    suspend fun addNotice(
        title: String,
        message: String,
        targetType: NoticeTargetType,
        targetBatch: String,
        targetStudent: Student?
    ): Result<Unit> {
        var path = COL_NOTICES
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            val cleanMessage = message.trim()
            val cleanBatch = targetBatch.trim()
            require(cleanTitle.length in 1..100) { "शीर्षक 1 से 100 अक्षरों का होना चाहिए।" }
            require(cleanMessage.length in 1..1000) { "सूचना संदेश 1 से 1000 अक्षरों का होना चाहिए।" }

            val payloadBatch: String
            val payloadStudentId: String
            val payloadStudentName: String
            if (targetType == NoticeTargetType.BATCH) {
                require(cleanBatch.length in 1..40) { "कृपया बैच चुनें।" }
                payloadBatch = cleanBatch
                payloadStudentId = ""
                payloadStudentName = ""
            } else {
                require(targetStudent != null && targetStudent.id.isNotBlank()) { "कृपया छात्र चुनें।" }
                payloadBatch = ""
                payloadStudentId = targetStudent.id
                payloadStudentName = targetStudent.name
            }

            val docRef = db.collection(COL_NOTICES).document()
            path = docRef.path
            val now = FieldValue.serverTimestamp()
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "message" to cleanMessage,
                    "targetType" to targetType.name,
                    "targetBatch" to payloadBatch,
                    "targetStudentId" to payloadStudentId,
                    "targetStudentName" to payloadStudentName,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteNotice(noticeId: String): Result<Unit> {
        val path = "$COL_NOTICES/$noticeId"
        return try {
            requireUserId()
            require(noticeId.isNotBlank()) { "सूचना आईडी मान्य नहीं है।" }
            db.collection(COL_NOTICES).document(noticeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }

    companion object {
        const val COL_STUDENTS = "students"
        const val COL_INVITES = "invites"
        const val COL_PARENT_LINKS = "parentLinks"
        const val COL_ATTENDANCE = "attendance"
        const val COL_FEES = "fees"
        const val COL_PAYMENTS = "payments"
        const val COL_SCORES = "scores"
        const val COL_NOTICES = "notices"
    }
}
