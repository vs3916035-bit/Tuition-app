package com.example.ui.parent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Notice
import com.example.data.TestScore
import com.example.domain.CoachingCalculators
import com.example.domain.StudentFeeSummary
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PeriodStepperRow
import com.example.ui.components.StatusPill
import com.example.ui.components.SummaryMetricTile
import com.example.ui.teacher.NoticeCard
import com.example.ui.teacher.PaymentHistoryRow
import com.example.ui.teacher.ScoreCard
import com.example.util.DateUtils

@Composable
fun ParentAttendanceTab(
    attendance: List<AttendanceRecord>,
    todayIso: String
) {
    var yearly by rememberSaveable { mutableStateOf(false) }
    var selectedMonth by rememberSaveable { mutableStateOf(todayIso.substring(0, 7)) }
    var selectedYear by rememberSaveable { mutableIntStateOf(todayIso.substring(0, 4).toInt()) }

    val periodRecords = remember(attendance, yearly, selectedMonth, selectedYear) {
        if (yearly) {
            attendance.filter { it.year.toInt() == selectedYear || it.date.startsWith("$selectedYear-") }
        } else {
            attendance.filter { it.monthKey == selectedMonth || it.date.startsWith(selectedMonth) }
        }
    }
    val summary = remember(periodRecords) { CoachingCalculators.computeAttendanceSummary(periodRecords) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !yearly,
                    onClick = { yearly = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("मासिक") }
                SegmentedButton(
                    selected = yearly,
                    onClick = { yearly = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("वार्षिक") }
            }
        }

        item {
            if (yearly) {
                PeriodStepperRow(
                    label = "वर्ष $selectedYear",
                    onPrevious = { selectedYear = (selectedYear - 1).coerceAtLeast(2000) },
                    onNext = { selectedYear = (selectedYear + 1).coerceAtMost(2100) }
                )
            } else {
                PeriodStepperRow(
                    label = DateUtils.formatHindiMonth(selectedMonth),
                    onPrevious = { selectedMonth = DateUtils.shiftMonthKey(selectedMonth, -1) },
                    onNext = { selectedMonth = DateUtils.shiftMonthKey(selectedMonth, 1) }
                )
            }
        }

        item {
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryMetricTile(
                            label = "प्रेजेंट",
                            value = summary.presentCount.toString(),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricTile(
                            label = "अब्सेंट",
                            value = summary.absentCount.toString(),
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricTile(
                            label = "प्रतिशत",
                            value = if (summary.totalMarked == 0) "—" else "${summary.percentage}%",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (summary.totalMarked == 0) 0f
                            else summary.presentCount.toFloat() / summary.totalMarked.toFloat()
                        },
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }

        if (periodRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.FactCheck,
                    title = "इस अवधि की कोई हाज़िरी नहीं",
                    description = "जब शिक्षक हाज़िरी लगाएंगे, वह यहाँ दिखाई देगी।"
                )
            }
        } else {
            items(periodRecords, key = { it.id }) { rec ->
                val isPresent = rec.parsedStatus() == AttendanceStatus.PRESENT
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = DateUtils.formatHindiDateWithWeekday(rec.date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = if (isPresent) "प्रेजेंट" else "अब्सेंट",
                            containerColor = if (isPresent) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            contentColor = if (isPresent) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            icon = if (isPresent) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ParentFeesTab(
    summary: StudentFeeSummary,
    todayIso: String
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                    value = CoachingCalculators.formatRupees(summary.totalAmount),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
        }

        if (summary.overdueFees.isNotEmpty()) {
            item {
                val top = summary.overdueFees.first()
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "${DateUtils.formatHindiMonth(top.fee.monthKey)} की फीस ${top.overdueDays} दिन देरी से है। कृपया जल्द जमा करें।",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        if (summary.fees.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "अभी कोई भेजी गई फीस नहीं",
                    description = "जब शिक्षक फीस बनाकर भेजेंगे, तब वह यहाँ दिखाई देगी।"
                )
            }
        } else {
            items(summary.fees, key = { it.id }) { fee ->
                val overdue = CoachingCalculators.computeOverdueDays(fee, todayIso)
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = DateUtils.formatHindiMonth(fee.monthKey),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusPill(
                                text = when {
                                    fee.pendingAmount == 0L -> "जमा हो गई"
                                    overdue > 0 -> "$overdue दिन देरी"
                                    else -> "बाकी"
                                },
                                containerColor = when {
                                    fee.pendingAmount == 0L -> MaterialTheme.colorScheme.tertiaryContainer
                                    overdue > 0 -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = when {
                                    fee.pendingAmount == 0L -> MaterialTheme.colorScheme.onTertiaryContainer
                                    overdue > 0 -> MaterialTheme.colorScheme.onErrorContainer
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }
                        Text(
                            text = "कुल: ${CoachingCalculators.formatRupees(fee.amount)} • जमा: ${CoachingCalculators.formatRupees(fee.paidAmount)} • बाकी: ${CoachingCalculators.formatRupees(fee.pendingAmount)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "अंतिम तिथि: ${DateUtils.formatHindiDate(fee.dueDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (overdue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (fee.note.isNotBlank()) {
                            Text(
                                text = fee.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (summary.payments.isNotEmpty()) {
            item {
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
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
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val monthByFeeId = remember(summary.fees) {
                            summary.fees.associate { it.id to it.monthKey }
                        }
                        summary.payments.forEach { p ->
                            PaymentHistoryRow(payment = p, monthKey = monthByFeeId[p.feeId].orEmpty())
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParentScoresTab(scores: List<TestScore>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (scores.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Grading,
                    title = "अभी कोई टेस्ट अंक नहीं",
                    description = "शिक्षक द्वारा टेस्ट अंक दर्ज करने पर वे यहाँ दिखाई देंगे।"
                )
            }
        } else {
            items(scores, key = { it.id }) { score ->
                ScoreCard(score = score, showStudentName = false, onDelete = null)
            }
        }
    }
}

@Composable
fun ParentNoticesTab(notices: List<Notice>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (notices.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Campaign,
                    title = "अभी कोई सूचना नहीं",
                    description = "आपके बच्चे या उनके बैच के लिए आने वाली सूचनाएं यहाँ दिखाई देंगी।"
                )
            }
        } else {
            items(notices, key = { it.id }) { notice ->
                NoticeCard(notice = notice, onDelete = null)
            }
        }
    }
}
