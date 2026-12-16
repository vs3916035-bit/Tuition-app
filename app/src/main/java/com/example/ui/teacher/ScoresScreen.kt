package com.example.ui.teacher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Student
import com.example.data.TestScore
import com.example.domain.CoachingCalculators
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.StatusPill
import com.example.ui.theme.VivekThemeExtras
import com.example.util.DateUtils

@Composable
fun ScoresScreen(
    students: List<Student>,
    scores: List<TestScore>,
    busy: Boolean,
    onAddScore: (student: Student, testName: String, dateIso: String, marks: Double, totalMarks: Double) -> Unit,
    onDeleteScore: (TestScore) -> Unit,
    onGoToStudents: () -> Unit
) {
    var selectedStudentFilter by rememberSaveable { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var deletingScore by remember { mutableStateOf<TestScore?>(null) }

    if (students.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyStateCard(
                icon = Icons.Rounded.Grading,
                title = "टेस्ट अंक के लिए पहले छात्र जोड़ें",
                description = "छात्र जोड़ने के बाद आप उनके टेस्ट नाम, तारीख, प्राप्त अंक और कुल अंक दर्ज कर सकते हैं।",
                action = {
                    Button(onClick = onGoToStudents, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("छात्र जोड़ें")
                    }
                }
            )
        }
        return
    }

    val filtered = remember(scores, selectedStudentFilter) {
        if (selectedStudentFilter == "ALL") scores else scores.filter { it.studentId == selectedStudentFilter }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("scores_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedStudentFilter == "ALL",
                        onClick = { selectedStudentFilter = "ALL" },
                        label = { Text("सभी छात्र") }
                    )
                    students.forEach { s ->
                        FilterChip(
                            selected = selectedStudentFilter == s.id,
                            onClick = { selectedStudentFilter = s.id },
                            label = { Text(s.name) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Grading,
                        title = "अभी कोई टेस्ट अंक दर्ज नहीं है",
                        description = "नीचे दिए बटन से पहला टेस्ट अंक जोड़ें। अभिभावक अपने बच्चे के अंक ऐप में तुरंत देख सकेंगे।",
                        action = {
                            Button(onClick = { showAddDialog = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("अंक जोड़ें")
                            }
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { score ->
                    ScoreCard(
                        score = score,
                        showStudentName = true,
                        onDelete = { deletingScore = score }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddDialog = true },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("अंक जोड़ें") },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_score")
        )
    }

    if (showAddDialog) {
        val defaultStudent = students.firstOrNull { it.id == selectedStudentFilter } ?: students.first()
        AddScoreDialog(
            students = students,
            initialStudent = defaultStudent,
            busy = busy,
            onSave = { student, testName, date, marks, total ->
                onAddScore(student, testName, date, marks, total)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    deletingScore?.let { score ->
        ConfirmActionDialog(
            title = "टेस्ट अंक हटाएं?",
            message = "${score.studentName} के '${score.testName}' के अंक हटा दिए जाएंगे।",
            confirmLabel = stringResource(R.string.delete),
            isDestructive = true,
            onConfirm = {
                onDeleteScore(score)
                deletingScore = null
            },
            onDismiss = { deletingScore = null }
        )
    }
}

@Composable
fun ScoreCard(
    score: TestScore,
    showStudentName: Boolean,
    onDelete: (() -> Unit)? = null
) {
    val pct = score.percentage
    val (pillBg, pillFg) = when {
        pct >= 75.0 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        pct >= 45.0 -> VivekThemeExtras.colors.warningContainer to VivekThemeExtras.colors.onWarningContainer
        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = score.testName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (showStudentName) {
                    Text(
                        text = score.studentName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = DateUtils.formatHindiDate(score.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${CoachingCalculators.formatMarks(score.marks)} / ${CoachingCalculators.formatMarks(score.totalMarks)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusPill(
                    text = CoachingCalculators.formatPercent(score.marks, score.totalMarks),
                    containerColor = pillBg,
                    contentColor = pillFg
                )
            }

            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddScoreDialog(
    students: List<Student>,
    initialStudent: Student,
    busy: Boolean,
    onSave: (Student, String, String, Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedStudent by remember { mutableStateOf(initialStudent) }
    var menuExpanded by remember { mutableStateOf(false) }
    var testName by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(DateUtils.todayIso()) }
    var marksText by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("टेस्ट अंक जोड़ें", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = menuExpanded,
                    onExpandedChange = { menuExpanded = !menuExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedStudent.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("छात्र चुनें *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        students.forEach { s ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        listOf(s.name, s.classTime.ifBlank { null })
                                            .filterNotNull()
                                            .joinToString(" • ")
                                    )
                                },
                                onClick = {
                                    selectedStudent = s
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = testName,
                    onValueChange = { if (it.length <= 100) testName = it; error = null },
                    label = { Text("टेस्ट का नाम / विषय *") },
                    placeholder = { Text("उदा. गणित साप्ताहिक टेस्ट") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("score_test_name_input")
                )

                IsoDatePickerField(
                    label = "टेस्ट की तारीख *",
                    isoDate = date,
                    onDateSelected = { date = it; error = null }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = marksText,
                        onValueChange = { marksText = it.take(8); error = null },
                        label = { Text("प्राप्त अंक *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("score_marks_input")
                    )
                    OutlinedTextField(
                        value = totalText,
                        onValueChange = { totalText = it.take(8); error = null },
                        label = { Text("कुल अंक *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("score_total_input")
                    )
                }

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
                    val cleanName = testName.trim()
                    val marks = marksText.trim().toDoubleOrNull()
                    val total = totalText.trim().toDoubleOrNull()
                    when {
                        cleanName.isEmpty() -> error = "कृपया टेस्ट का नाम लिखें।"
                        total == null || total <= 0.0 || total > 10000.0 -> error = "कुल अंक 0 से अधिक लिखें।"
                        marks == null || marks < 0.0 || marks > total -> error = "प्राप्त अंक 0 से कुल अंक के बीच लिखें।"
                        else -> onSave(selectedStudent, cleanName, date, marks, total)
                    }
                },
                modifier = Modifier.testTag("score_save_button")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
