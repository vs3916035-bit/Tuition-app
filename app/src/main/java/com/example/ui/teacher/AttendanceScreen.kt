package com.example.ui.teacher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Student
import com.example.domain.CoachingCalculators
import com.example.domain.StudentAttendanceReport
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PeriodStepperRow
import com.example.ui.components.StatusPill
import com.example.ui.components.SummaryMetricTile
import com.example.ui.theme.VivekThemeExtras
import com.example.util.DateUtils
import com.example.util.WhatsAppHelper

private enum class AttendanceMode(val label: String) {
    DAILY("दैनिक हाज़िरी"),
    MONTHLY("मासिक रिपोर्ट"),
    YEARLY("वार्षिक रिपोर्ट")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    students: List<Student>,
    attendance: List<AttendanceRecord>,
    batches: List<String>,
    todayIso: String,
    onMarkAttendance: (Student, String, AttendanceStatus) -> Unit,
    onShowMessage: (String) -> Unit,
    onGoToStudents: () -> Unit
) {
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(AttendanceMode.DAILY) }
    var selectedDate by rememberSaveable { mutableStateOf(todayIso) }
    var selectedMonth by rememberSaveable { mutableStateOf(todayIso.substring(0, 7)) }
    var selectedYear by rememberSaveable { mutableIntStateOf(todayIso.substring(0, 4).toInt()) }
    var selectedBatch by rememberSaveable { mutableStateOf("ALL") }
    var showDatePicker by remember { mutableStateOf(false) }

    val filteredStudents = remember(students, selectedBatch) {
        when (selectedBatch) {
            "ALL" -> students
            "NONE" -> students.filter { it.classTime.isBlank() }
            else -> students.filter { it.classTime == selectedBatch }
        }
    }
    val hasUnbatched = remember(students) { students.any { it.classTime.isBlank() } }

    if (students.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyStateCard(
                icon = Icons.Rounded.FactCheck,
                title = "हाज़िरी के लिए पहले छात्र जोड़ें",
                description = "छात्र जुड़ने के बाद आप यहाँ रोज़ाना प्रेजेंट / अब्सेंट लगा सकते हैं और मासिक या वार्षिक रिपोर्ट देख सकते हैं।",
                action = {
                    Button(onClick = onGoToStudents, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("छात्र पेज पर जाएं")
                    }
                }
            )
        }
        return
    }

    val statusByStudentOnDate = remember(attendance, selectedDate) {
        attendance
            .filter { it.date == selectedDate }
            .associate { it.studentId to it.parsedStatus() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("attendance_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AttendanceMode.entries.forEachIndexed { index, entry ->
                    SegmentedButton(
                        selected = mode == entry,
                        onClick = { mode = entry },
                        shape = SegmentedButtonDefaults.itemShape(index, AttendanceMode.entries.size),
                        modifier = Modifier.testTag("attendance_mode_${entry.name.lowercase()}")
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (batches.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedBatch == "ALL",
                        onClick = { selectedBatch = "ALL" },
                        label = { Text("सभी बैच") }
                    )
                    batches.forEach { batch ->
                        FilterChip(
                            selected = selectedBatch == batch,
                            onClick = { selectedBatch = batch },
                            label = { Text(batch) }
                        )
                    }
                    if (hasUnbatched) {
                        FilterChip(
                            selected = selectedBatch == "NONE",
                            onClick = { selectedBatch = "NONE" },
                            label = { Text("बिना बैच") }
                        )
                    }
                }
            }
        }

        when (mode) {
            AttendanceMode.DAILY -> {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PeriodStepperRow(
                            label = DateUtils.formatHindiDateWithWeekday(selectedDate),
                            onPrevious = { selectedDate = DateUtils.addDays(selectedDate, -1) },
                            onNext = { selectedDate = DateUtils.addDays(selectedDate, 1) },
                            onLabelClick = { showDatePicker = true }
                        )
                        if (selectedDate != todayIso) {
                            TextButton(
                                onClick = { selectedDate = todayIso },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("आज पर लौटें")
                            }
                        }
                    }
                }

                item {
                    val present = filteredStudents.count { statusByStudentOnDate[it.id] == AttendanceStatus.PRESENT }
                    val absent = filteredStudents.count { statusByStudentOnDate[it.id] == AttendanceStatus.ABSENT }
                    val unmarked = (filteredStudents.size - present - absent).coerceAtLeast(0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryMetricTile(
                            label = "प्रेजेंट",
                            value = present.toString(),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricTile(
                            label = "अब्सेंट",
                            value = absent.toString(),
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricTile(
                            label = "बाकी",
                            value = unmarked.toString(),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                items(filteredStudents, key = { it.id }) { student ->
                    val status = statusByStudentOnDate[student.id]
                    DailyAttendanceCard(
                        student = student,
                        status = status,
                        onMarkPresent = { onMarkAttendance(student, selectedDate, AttendanceStatus.PRESENT) },
                        onMarkAbsent = { onMarkAttendance(student, selectedDate, AttendanceStatus.ABSENT) },
                        onAskReasonWhatsApp = {
                            if (student.parentWhatsapp.isBlank()) {
                                onShowMessage("${student.name} का WhatsApp नंबर नहीं जुड़ा है। कृपया संपर्क चुनें।")
                            }
                            val msg = WhatsAppHelper.buildAbsentMessage(student.name, selectedDate)
                            WhatsAppHelper.openWhatsApp(context, student.parentWhatsapp, msg)
                        }
                    )
                }
            }

            AttendanceMode.MONTHLY -> {
                item {
                    PeriodStepperRow(
                        label = DateUtils.formatHindiMonth(selectedMonth),
                        onPrevious = { selectedMonth = DateUtils.shiftMonthKey(selectedMonth, -1) },
                        onNext = { selectedMonth = DateUtils.shiftMonthKey(selectedMonth, 1) }
                    )
                }
                val reports = CoachingCalculators.computeMonthlyReports(filteredStudents, attendance, selectedMonth)
                items(reports, key = { it.student.id }) { report ->
                    AttendanceReportCard(report = report, periodLabel = DateUtils.formatHindiMonth(selectedMonth))
                }
            }

            AttendanceMode.YEARLY -> {
                item {
                    PeriodStepperRow(
                        label = "वर्ष $selectedYear",
                        onPrevious = { selectedYear = (selectedYear - 1).coerceAtLeast(2000) },
                        onNext = { selectedYear = (selectedYear + 1).coerceAtMost(2100) }
                    )
                }
                val reports = CoachingCalculators.computeYearlyReports(filteredStudents, attendance, selectedYear)
                items(reports, key = { it.student.id }) { report ->
                    AttendanceReportCard(report = report, periodLabel = "वर्ष $selectedYear")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.isoDateToUtcMillis(selectedDate)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            selectedDate = DateUtils.millisToIsoDateUtc(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun DailyAttendanceCard(
    student: Student,
    status: AttendanceStatus?,
    onMarkPresent: () -> Unit,
    onMarkAbsent: () -> Unit,
    onAskReasonWhatsApp: () -> Unit
) {
    val isPresent = status == AttendanceStatus.PRESENT
    val isAbsent = status == AttendanceStatus.ABSENT
    val borderColor = when {
        isPresent -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
        isAbsent -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("attendance_card_${student.id}"),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(if (status != null) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (student.classTime.isNotBlank()) {
                        Text(
                            text = student.classTime,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isPresent) {
                    StatusPill(
                        text = "प्रेजेंट",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        icon = Icons.Rounded.CheckCircle
                    )
                } else if (isAbsent) {
                    StatusPill(
                        text = "अब्सेंट",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        icon = Icons.Rounded.Cancel
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isPresent) {
                    Button(
                        onClick = onMarkPresent,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mark_present_${student.id}")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("प्रेजेंट")
                    }
                } else {
                    OutlinedButton(
                        onClick = onMarkPresent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mark_present_${student.id}")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("प्रेजेंट")
                    }
                }

                if (isAbsent) {
                    Button(
                        onClick = onMarkAbsent,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mark_absent_${student.id}")
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("अब्सेंट")
                    }
                } else {
                    OutlinedButton(
                        onClick = onMarkAbsent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mark_absent_${student.id}")
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("अब्सेंट")
                    }
                }
            }

            if (isAbsent) {
                FilledTonalButton(
                    onClick = onAskReasonWhatsApp,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = VivekThemeExtras.colors.whatsappContainer,
                        contentColor = VivekThemeExtras.colors.onWhatsappContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("absent_whatsapp_${student.id}")
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("WhatsApp पर कारण पूछें")
                }
            }
        }
    }
}

@Composable
private fun AttendanceReportCard(
    report: StudentAttendanceReport,
    periodLabel: String
) {
    val summary = report.summary
    val progress = if (summary.totalMarked == 0) 0f else summary.presentCount.toFloat() / summary.totalMarked.toFloat()
    val pctColor = when {
        summary.totalMarked == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
        summary.percentage >= 75 -> MaterialTheme.colorScheme.tertiary
        summary.percentage >= 50 -> VivekThemeExtras.colors.warning
        else -> MaterialTheme.colorScheme.error
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.student.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = listOf(report.student.classTime, periodLabel).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Assessment,
                        contentDescription = null,
                        tint = pctColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (summary.totalMarked == 0) "—" else "${summary.percentage}%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = pctColor
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = pctColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "प्रेजेंट: ${summary.presentCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "अब्सेंट: ${summary.absentCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "कुल दिन: ${summary.totalMarked}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
