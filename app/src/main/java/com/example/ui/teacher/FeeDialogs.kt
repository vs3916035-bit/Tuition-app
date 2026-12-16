package com.example.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FeeRecord
import com.example.data.Student
import com.example.domain.CoachingCalculators
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.PeriodStepperRow
import com.example.ui.theme.VivekThemeExtras
import com.example.util.DateUtils

private val PAYMENT_METHODS = listOf("नकद", "UPI", "बैंक ट्रांसफर", "अन्य")

@Composable
fun CreateFeeDialog(
    student: Student,
    initialMonthKey: String,
    busy: Boolean,
    onCreateDraft: (amount: Long, monthKey: String, dueDate: String, note: String) -> Unit,
    onCreateAndSendWhatsApp: (amount: Long, monthKey: String, dueDate: String, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val anchorDay = remember(student.joiningDate) {
        DateUtils.parseDateParts(student.joiningDate)?.third ?: 5
    }
    var monthKey by remember { mutableStateOf(initialMonthKey) }
    var amountText by remember { mutableStateOf("") }
    var dueDate by remember {
        mutableStateOf(DateUtils.defaultDueDateForMonth(initialMonthKey, anchorDay))
    }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun validate(): Long? {
        val parsed = amountText.trim().toLongOrNull()
        if (parsed == null || parsed !in 1L..1_000_000L) {
            error = "कृपया ₹1 से अधिक सही फीस राशि लिखें।"
            return null
        }
        if (!DateUtils.isValidMonthKey(monthKey)) {
            error = "कृपया सही महीना चुनें।"
            return null
        }
        if (!DateUtils.isValidIsoDate(dueDate)) {
            error = "कृपया सही अंतिम तिथि चुनें।"
            return null
        }
        return parsed
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "${student.name} — नई फीस बनाएं",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "कोई फीस अपने-आप नहीं जुड़ती। पहले सहेजें (ड्राफ्ट) या सीधे भेजें।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "महीना चुनें *",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PeriodStepperRow(
                        label = DateUtils.formatHindiMonth(monthKey),
                        onPrevious = {
                            val next = DateUtils.shiftMonthKey(monthKey, -1)
                            monthKey = next
                            dueDate = DateUtils.defaultDueDateForMonth(next, anchorDay)
                        },
                        onNext = {
                            val next = DateUtils.shiftMonthKey(monthKey, 1)
                            monthKey = next
                            dueDate = DateUtils.defaultDueDateForMonth(next, anchorDay)
                        }
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        amountText = raw.filter { it.isDigit() }.take(7)
                        error = null
                    },
                    label = { Text("फीस राशि (₹) *") },
                    placeholder = { Text("उदा. 500") },
                    prefix = { Text("₹ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fee_amount_input")
                )

                IsoDatePickerField(
                    label = "अंतिम तिथि (Due Date) *",
                    isoDate = dueDate,
                    onDateSelected = { dueDate = it; error = null },
                    testTagName = "fee_due_date_field"
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("नोट (वैकल्पिक)") },
                    placeholder = { Text("उदा. मासिक ट्यूशन फीस") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!error.isNullOrBlank()) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !busy,
                        onClick = {
                            val amt = validate() ?: return@Button
                            onCreateAndSendWhatsApp(amt, monthKey, dueDate, note.trim())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VivekThemeExtras.colors.whatsapp,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("fee_create_and_send_button")
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("बनाएं और ऐप + WhatsApp भेजें")
                    }
                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            val amt = validate() ?: return@OutlinedButton
                            onCreateDraft(amt, monthKey, dueDate, note.trim())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("fee_save_draft_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("अभी केवल बनाएं (ड्राफ्ट)")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun RecordPaymentDialog(
    fee: FeeRecord,
    todayIso: String,
    busy: Boolean,
    onRecord: (amount: Long, paidDate: String, method: String, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val remaining = fee.pendingAmount
    var amountText by remember { mutableStateOf(remaining.toString()) }
    var paidDate by remember { mutableStateOf(todayIso) }
    var method by remember { mutableStateOf(PAYMENT_METHODS.first()) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "भुगतान दर्ज करें",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${fee.studentName} • ${DateUtils.formatHindiMonth(fee.monthKey)}\nबाकी राशि: ${CoachingCalculators.formatRupees(remaining)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        amountText = raw.filter { it.isDigit() }.take(7)
                        error = null
                    },
                    label = { Text("जमा राशि (₹) *") },
                    prefix = { Text("₹ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                IsoDatePickerField(
                    label = "भुगतान की तारीख *",
                    isoDate = paidDate,
                    onDateSelected = { paidDate = it; error = null }
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "भुगतान का माध्यम",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PAYMENT_METHODS.take(2).forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PAYMENT_METHODS.drop(2).forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 120) note = it },
                    label = { Text("टिप्पणी (वैकल्पिक)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!error.isNullOrBlank()) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val amt = amountText.trim().toLongOrNull()
                    if (amt == null || amt !in 1L..remaining) {
                        error = "राशि ₹1 से ${CoachingCalculators.formatRupees(remaining)} के बीच होनी चाहिए।"
                        return@Button
                    }
                    if (!DateUtils.isValidIsoDate(paidDate)) {
                        error = "कृपया सही तारीख चुनें।"
                        return@Button
                    }
                    onRecord(amt, paidDate, method, note.trim())
                },
                modifier = Modifier.testTag("payment_save_button")
            ) {
                Text("जमा दर्ज करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
