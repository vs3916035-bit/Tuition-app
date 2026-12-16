package com.example.ui.teacher

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FeePayment
import com.example.data.FeeRecord
import com.example.data.Student
import com.example.domain.CoachingCalculators
import com.example.domain.StudentFeeSummary
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SummaryMetricTile
import com.example.ui.theme.VivekThemeExtras
import com.example.util.DateUtils
import com.example.util.WhatsAppHelper

private enum class FeeFilter(val label: String) {
    ALL("सभी"),
    REMINDER("फीस बनानी है"),
    OVERDUE("देरी / ओवरड्यू"),
    PENDING("बाकी है")
}

@Composable
fun FeesScreen(
    summaries: List<StudentFeeSummary>,
    todayIso: String,
    busy: Boolean,
    onCreateFee: (
        student: Student,
        amount: Long,
        monthKey: String,
        dueDate: String,
        note: String,
        sendImmediately: Boolean,
        onCreated: ((String) -> Unit)?
    ) -> Unit,
    onSendFee: (FeeRecord, (() -> Unit)?) -> Unit,
    onRecordPayment: (FeeRecord, Long, String, String, String) -> Unit,
    onDeleteFee: (FeeRecord) -> Unit,
    onShowMessage: (String) -> Unit,
    onGoToStudents: () -> Unit
) {
    val context = LocalContext.current
    var filter by rememberSaveable { mutableStateOf(FeeFilter.ALL) }
    var expandedStudentId by rememberSaveable { mutableStateOf<String?>(null) }
    var createFeeTarget by remember { mutableStateOf<Pair<Student, String>?>(null) }
    var paymentTarget by remember { mutableStateOf<FeeRecord?>(null) }
    var deleteTarget by remember { mutableStateOf<FeeRecord?>(null) }

    if (summaries.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyStateCard(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "अभी कोई छात्र नहीं है",
                description = "फीस बनाने और ट्रैक करने के लिए पहले छात्र जोड़ें। कोई भी फीस अपने-आप नहीं जोड़ी जाती।",
                action = {
                    Button(onClick = onGoToStudents, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("छात्र जोड़ें")
                    }
                }
            )
        }
        return
    }

    val totalAmount = remember(summaries) { summaries.sumOf { it.totalAmount } }
    val totalPaid = remember(summaries) { summaries.sumOf { it.paidAmount } }
    val totalPending = remember(summaries) { summaries.sumOf { it.pendingAmount } }
    val reminderList = remember(summaries) { summaries.filter { it.needsFeeReminder } }
    val overdueList = remember(summaries) { summaries.filter { it.overdueFees.isNotEmpty() } }

    val filtered = remember(summaries, filter) {
        when (filter) {
            FeeFilter.ALL -> summaries
            FeeFilter.REMINDER -> summaries.filter { it.needsFeeReminder }
            FeeFilter.OVERDUE -> summaries.filter { it.overdueFees.isNotEmpty() }
            FeeFilter.PENDING -> summaries.filter { it.pendingAmount > 0L }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("fees_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMetricTile(
                    label = "कुल फीस",
                    value = CoachingCalculators.formatRupees(totalAmount),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                    label = "कुल जमा",
                    value = CoachingCalculators.formatRupees(totalPaid),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                    label = "कुल बाकी",
                    value = CoachingCalculators.formatRupees(totalPending),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (reminderList.isNotEmpty() || overdueList.isNotEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = VivekThemeExtras.colors.warningContainer,
                    border = BorderStroke(1.dp, VivekThemeExtras.colors.warning.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fee_reminders_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = VivekThemeExtras.colors.onWarningContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "फीस याद दिलाना (रिमाइंडर)",
                                style = MaterialTheme.typography.titleSmall,
                                color = VivekThemeExtras.colors.onWarningContainer
                            )
                        }
                        if (reminderList.isNotEmpty()) {
                            reminderList.take(5).forEach { s ->
                                val months = s.missingMonths.joinToString(", ") { DateUtils.formatHindiMonth(it) }
                                Text(
                                    text = "• ${s.reminderText} ($months)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VivekThemeExtras.colors.onWarningContainer
                                )
                            }
                            if (reminderList.size > 5) {
                                Text(
                                    text = "और ${reminderList.size - 5} अन्य छात्रों की फीस बनानी है।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VivekThemeExtras.colors.onWarningContainer
                                )
                            }
                        }
                        if (overdueList.isNotEmpty()) {
                            Text(
                                text = "• ${overdueList.size} छात्र की बकाया फीस की अंतिम तिथि निकल चुकी है।",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeeFilter.entries.forEach { f ->
                    val countSuffix = when (f) {
                        FeeFilter.ALL -> " (${summaries.size})"
                        FeeFilter.REMINDER -> " (${reminderList.size})"
                        FeeFilter.OVERDUE -> " (${overdueList.size})"
                        FeeFilter.PENDING -> " (${summaries.count { it.pendingAmount > 0L }})"
                    }
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text("${f.label}$countSuffix") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CheckCircle,
                    title = "इस श्रेणी में कोई छात्र नहीं",
                    description = "सब कुछ समय पर अपडेट है।"
                )
            }
        } else {
            // One box per student
            items(filtered, key = { it.student.id }) { summary ->
                val isExpanded = expandedStudentId == summary.student.id
                val defaultNextMonth = summary.missingMonths.firstOrNull() ?: todayIso.substring(0, 7)
                StudentFeeBox(
                    summary = summary,
                    todayIso = todayIso,
                    expanded = isExpanded,
                    busy = busy,
                    onToggleExpand = {
                        expandedStudentId = if (isExpanded) null else summary.student.id
                    },
                    onAddFeeClick = {
                        createFeeTarget = summary.student to defaultNextMonth
                    },
                    onSendAppOnly = { fee -> onSendFee(fee, null) },
                    onSendWhatsApp = { fee ->
                        val overdue = CoachingCalculators.computeOverdueDays(fee, todayIso)
                        val msg = WhatsAppHelper.buildFeeMessage(
                            studentName = summary.student.name,
                            monthKey = fee.monthKey,
                            totalAmount = fee.amount,
                            paidAmount = fee.paidAmount,
                            dueDateIso = fee.dueDate,
                            overdueDays = overdue
                        )
                        onSendFee(fee) {
                            if (summary.student.parentWhatsapp.isBlank()) {
                                onShowMessage("WhatsApp नंबर नहीं जुड़ा है — कृपया संपर्क चुनें।")
                            }
                            WhatsAppHelper.openWhatsApp(context, summary.student.parentWhatsapp, msg)
                        }
                    },
                    onRecordPaymentClick = { fee -> paymentTarget = fee },
                    onDeleteFeeClick = { fee -> deleteTarget = fee }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    createFeeTarget?.let { (student, initialMonth) ->
        CreateFeeDialog(
            student = student,
            initialMonthKey = initialMonth,
            busy = busy,
            onCreateDraft = { amount, monthKey, dueDate, note ->
                onCreateFee(student, amount, monthKey, dueDate, note, false, null)
                expandedStudentId = student.id
                createFeeTarget = null
            },
            onCreateAndSendWhatsApp = { amount, monthKey, dueDate, note ->
                onCreateFee(student, amount, monthKey, dueDate, note, true) {
                    val tempFee = FeeRecord(amount = amount, paidAmount = 0L, dueDate = dueDate)
                    val overdue = CoachingCalculators.computeOverdueDays(tempFee, todayIso)
                    val msg = WhatsAppHelper.buildFeeMessage(
                        studentName = student.name,
                        monthKey = monthKey,
                        totalAmount = amount,
                        paidAmount = 0L,
                        dueDateIso = dueDate,
                        overdueDays = overdue
                    )
                    if (student.parentWhatsapp.isBlank()) {
                        onShowMessage("WhatsApp नंबर नहीं जुड़ा है — कृपया संपर्क चुनें।")
                    }
                    WhatsAppHelper.openWhatsApp(context, student.parentWhatsapp, msg)
                }
                expandedStudentId = student.id
                createFeeTarget = null
            },
            onDismiss = { createFeeTarget = null }
        )
    }

    paymentTarget?.let { fee ->
        RecordPaymentDialog(
            fee = fee,
            todayIso = todayIso,
            busy = busy,
            onRecord = { amount, paidDate, method, note ->
                onRecordPayment(fee, amount, paidDate, method, note)
                paymentTarget = null
            },
            onDismiss = { paymentTarget = null }
        )
    }

    deleteTarget?.let { fee ->
        ConfirmActionDialog(
            title = "फीस रिकॉर्ड हटाएं?",
            message = "${fee.studentName} की ${DateUtils.formatHindiMonth(fee.monthKey)} की फीस और उससे जुड़ा भुगतान इतिहास हट जाएगा।",
            confirmLabel = stringResource(R.string.delete),
            isDestructive = true,
            onConfirm = {
                onDeleteFee(fee)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun StudentFeeBox(
    summary: StudentFeeSummary,
    todayIso: String,
    expanded: Boolean,
    busy: Boolean,
    onToggleExpand: () -> Unit,
    onAddFeeClick: () -> Unit,
    onSendAppOnly: (FeeRecord) -> Unit,
    onSendWhatsApp: (FeeRecord) -> Unit,
    onRecordPaymentClick: (FeeRecord) -> Unit,
    onDeleteFeeClick: (FeeRecord) -> Unit
) {
    val borderColor = when {
        summary.overdueFees.isNotEmpty() -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
        summary.needsFeeReminder -> VivekThemeExtras.colors.warning.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_fee_box_${summary.student.id}"),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(if (summary.overdueFees.isNotEmpty() || summary.needsFeeReminder) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.student.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOf(
                            summary.student.classTime.ifBlank { null },
                            "जुड़े: ${DateUtils.formatHindiDate(summary.student.joiningDate)}"
                        ).filterNotNull().joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(R.string.cd_expand_student),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (summary.needsFeeReminder) {
                StatusPill(
                    text = "${summary.reminderText} (${DateUtils.formatHindiMonth(summary.missingMonths.first())})",
                    containerColor = VivekThemeExtras.colors.warningContainer,
                    contentColor = VivekThemeExtras.colors.onWarningContainer,
                    icon = Icons.Rounded.NotificationsActive,
                    modifier = Modifier.testTag("fee_reminder_pill_${summary.student.id}")
                )
            }

            if (summary.overdueFees.isNotEmpty()) {
                val top = summary.overdueFees.first()
                StatusPill(
                    text = "${DateUtils.formatHindiMonth(top.fee.monthKey)} • ${top.overdueDays} दिन देरी (ओवरड्यू)",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    icon = Icons.Rounded.WarningAmber,
                    modifier = Modifier.testTag("fee_overdue_pill_${summary.student.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMetricTile(
                    label = "कुल",
                    value = CoachingCalculators.formatRupees(summary.totalAmount),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                    label = "जमा",
                    value = CoachingCalculators.formatRupees(summary.paidAmount),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                    label = "बाकी",
                    value = CoachingCalculators.formatRupees(summary.pendingAmount),
                    containerColor = if (summary.pendingAmount > 0L) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (summary.pendingAmount > 0L) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddFeeClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("create_fee_btn_${summary.student.id}")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("फीस बनाएं")
                }
                OutlinedButton(
                    onClick = onToggleExpand,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (expanded) "विवरण छिपाएं" else "विवरण (${summary.fees.size})")
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (summary.fees.isEmpty()) {
                        Text(
                            text = "इस छात्र के लिए अभी कोई फीस नहीं बनाई गई है।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        summary.fees.forEach { fee ->
                            FeeEntryCard(
                                fee = fee,
                                overdueDays = CoachingCalculators.computeOverdueDays(fee, todayIso),
                                busy = busy,
                                onSendAppOnly = { onSendAppOnly(fee) },
                                onSendWhatsApp = { onSendWhatsApp(fee) },
                                onRecordPayment = { onRecordPaymentClick(fee) },
                                onDelete = { onDeleteFeeClick(fee) }
                            )
                        }
                    }

                    if (summary.payments.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "भुगतान इतिहास",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val feeMonthById = remember(summary.fees) {
                            summary.fees.associate { it.id to it.monthKey }
                        }
                        summary.payments.forEach { payment ->
                            PaymentHistoryRow(
                                payment = payment,
                                monthKey = feeMonthById[payment.feeId].orEmpty()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeeEntryCard(
    fee: FeeRecord,
    overdueDays: Int,
    busy: Boolean,
    onSendAppOnly: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onRecordPayment: () -> Unit,
    onDelete: () -> Unit
) {
    val pending = fee.pendingAmount
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateUtils.formatHindiMonth(fee.monthKey),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "कुल: ${CoachingCalculators.formatRupees(fee.amount)} • जमा: ${CoachingCalculators.formatRupees(fee.paidAmount)} • बाकी: ${CoachingCalculators.formatRupees(pending)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "अंतिम तिथि: ${DateUtils.formatHindiDate(fee.dueDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overdueDays > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (overdueDays > 0) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    pending == 0L -> StatusPill(
                        text = "जमा हो गई",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    !fee.sentToParent -> StatusPill(
                        text = "ड्राफ्ट (भेजी नहीं गई)",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    fee.paidAmount > 0L -> StatusPill(
                        text = "आंशिक जमा",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    else -> StatusPill(
                        text = "ऐप में भेजी गई",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (overdueDays > 0) {
                    StatusPill(
                        text = "$overdueDays दिन देरी",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            if (fee.note.isNotBlank()) {
                Text(
                    text = fee.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!fee.sentToParent) {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = onSendAppOnly,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("ऐप में भेजें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                FilledTonalButton(
                    enabled = !busy,
                    onClick = onSendWhatsApp,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = VivekThemeExtras.colors.whatsappContainer,
                        contentColor = VivekThemeExtras.colors.onWhatsappContainer
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(if (fee.sentToParent) "WhatsApp भेजें" else "WhatsApp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (pending > 0L) {
                    Button(
                        enabled = !busy,
                        onClick = onRecordPayment,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("जमा करें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentHistoryRow(payment: FeePayment, monthKey: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val subtitle = listOf(
                if (monthKey.isNotBlank()) DateUtils.formatHindiMonth(monthKey) else null,
                DateUtils.formatHindiDate(payment.paidDate),
                payment.method.ifBlank { null }
            ).filterNotNull().joinToString(" • ")
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (payment.note.isNotBlank()) {
                Text(
                    text = payment.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = "+${CoachingCalculators.formatRupees(payment.amount)}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}
