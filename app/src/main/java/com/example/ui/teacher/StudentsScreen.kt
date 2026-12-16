package com.example.ui.teacher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Invite
import com.example.data.ParentLink
import com.example.data.Student
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.StatusPill
import com.example.ui.components.SummaryMetricTile
import com.example.ui.theme.VivekThemeExtras
import com.example.util.DateUtils
import com.example.util.TokenUtils
import com.example.util.WhatsAppHelper

private val SUGGESTED_BATCHES = listOf("3–4 शाम", "4–5 शाम", "5–6 शाम", "6–7 शाम", "7–8 सुबह")

@Composable
fun StudentsScreen(
    students: List<Student>,
    invites: List<Invite>,
    parentLinks: List<ParentLink>,
    batches: List<String>,
    busy: Boolean,
    onAddStudent: (name: String, joiningDate: String, parentWhatsapp: String, classTime: String) -> Unit,
    onUpdateStudent: (Student, String, String, String, String) -> Unit,
    onDeleteStudent: (Student) -> Unit,
    onCreateInvite: (Student) -> Unit,
    onCancelInvite: (Student) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedBatch by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var deletingStudent by remember { mutableStateOf<Student?>(null) }
    var inviteDialogStudentId by remember { mutableStateOf<String?>(null) }

    val linksByStudent = remember(parentLinks) { parentLinks.groupBy { it.studentId } }
    val activeInviteByStudent = remember(invites) {
        invites.filter { it.active }.associateBy { it.studentId }
    }

    val filtered = remember(students, searchQuery, selectedBatch) {
        val q = searchQuery.trim().lowercase()
        students.filter { s ->
            val matchQuery = q.isEmpty() ||
                s.name.lowercase().contains(q) ||
                s.classTime.lowercase().contains(q) ||
                s.parentWhatsapp.contains(q)
            val matchBatch = when (selectedBatch) {
                "ALL" -> true
                "NONE" -> s.classTime.isBlank()
                else -> s.classTime == selectedBatch
            }
            matchQuery && matchBatch
        }
    }

    val hasUnbatched = remember(students) { students.any { it.classTime.isBlank() } }
    val linkedCount = remember(students, linksByStudent) {
        students.count { s -> linksByStudent[s.id].orEmpty().any { it.active } }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("students_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMetricTile(
                        label = "कुल छात्र",
                        value = students.size.toString(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        label = "कुल बैच",
                        value = batches.size.toString(),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        label = "जुड़े अभिभावक",
                        value = linkedCount.toString(),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (students.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("नाम, बैच या नंबर से खोजें") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_search_input")
                    )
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
                                label = { Text("सभी") }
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
            }

            if (students.isEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "अभी कोई छात्र नहीं जुड़ा है",
                        description = "पहला छात्र जोड़ें। केवल छात्र का नाम और जुड़ने की तारीख ज़रूरी है।",
                        action = {
                            Button(
                                onClick = { showAddDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("empty_add_student_button")
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("पहला छात्र जोड़ें")
                            }
                        }
                    )
                }
            } else if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Search,
                        title = "कोई छात्र नहीं मिला",
                        description = "कृपया खोज शब्द या बैच फ़िल्टर बदलकर देखें।"
                    )
                }
            } else {
                items(filtered, key = { it.id }) { student ->
                    val link = linksByStudent[student.id].orEmpty().firstOrNull { it.active }
                    val activeInvite = activeInviteByStudent[student.id]
                    StudentCard(
                        student = student,
                        activeLink = link,
                        hasPendingInvite = activeInvite != null && link == null,
                        onEdit = { editingStudent = student },
                        onDelete = { deletingStudent = student },
                        onInviteClick = { inviteDialogStudentId = student.id }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddDialog = true },
            icon = { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_student)) },
            text = { Text("छात्र जोड़ें") },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_student")
        )
    }

    if (showAddDialog) {
        StudentFormDialog(
            title = "नया छात्र जोड़ें",
            initial = null,
            busy = busy,
            existingBatches = batches,
            onSave = { name, date, phone, batch ->
                onAddStudent(name, date, phone, batch)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    editingStudent?.let { target ->
        StudentFormDialog(
            title = "छात्र विवरण बदलें",
            initial = target,
            busy = busy,
            existingBatches = batches,
            onSave = { name, date, phone, batch ->
                onUpdateStudent(target, name, date, phone, batch)
                editingStudent = null
            },
            onDismiss = { editingStudent = null }
        )
    }

    deletingStudent?.let { target ->
        ConfirmActionDialog(
            title = "छात्र हटाएं?",
            message = "${target.name} और उनकी हाज़िरी, फीस, भुगतान इतिहास, अंक और निमंत्रण लिंक सब हट जाएंगे।",
            confirmLabel = stringResource(R.string.delete),
            isDestructive = true,
            onConfirm = {
                onDeleteStudent(target)
                deletingStudent = null
            },
            onDismiss = { deletingStudent = null }
        )
    }

    val inviteStudent = remember(inviteDialogStudentId, students) {
        students.firstOrNull { it.id == inviteDialogStudentId }
    }
    if (inviteStudent != null) {
        val activeInvite = activeInviteByStudent[inviteStudent.id]
        val activeLink = linksByStudent[inviteStudent.id].orEmpty().firstOrNull { it.active }
        InviteManageDialog(
            student = inviteStudent,
            activeInvite = activeInvite,
            activeLink = activeLink,
            busy = busy,
            onCreateInvite = { onCreateInvite(inviteStudent) },
            onCancelInvite = { onCancelInvite(inviteStudent) },
            onShowMessage = onShowMessage,
            onDismiss = { inviteDialogStudentId = null }
        )
    }
}

@Composable
private fun StudentCard(
    student: Student,
    activeLink: ParentLink?,
    hasPendingInvite: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onInviteClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_card_${student.id}"),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = student.name.trim().take(1).uppercase().ifBlank { "?" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "जुड़े: ${DateUtils.formatHindiDate(student.joiningDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_student_${student.id}")) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit_student),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_student_${student.id}")) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_student),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (student.classTime.isNotBlank() || student.parentWhatsapp.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (student.classTime.isNotBlank()) {
                        StatusPill(
                            text = student.classTime,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            icon = Icons.Rounded.Schedule
                        )
                    }
                    if (student.parentWhatsapp.isNotBlank()) {
                        StatusPill(
                            text = student.parentWhatsapp,
                            containerColor = VivekThemeExtras.colors.whatsappContainer,
                            contentColor = VivekThemeExtras.colors.onWhatsappContainer,
                            icon = Icons.Rounded.Phone
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                when {
                    activeLink != null -> StatusPill(
                        text = "अभिभावक जुड़े हैं",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        icon = Icons.Rounded.Verified
                    )
                    hasPendingInvite -> StatusPill(
                        text = "लिंक तैयार (जुड़ा नहीं)",
                        containerColor = VivekThemeExtras.colors.warningContainer,
                        contentColor = VivekThemeExtras.colors.onWarningContainer,
                        icon = Icons.Rounded.Link
                    )
                    else -> Text(
                        text = "कोई लिंक नहीं बना",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = onInviteClick,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("invite_student_${student.id}")
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = if (activeLink != null || hasPendingInvite) "लिंक देखें" else "लिंक बनाएं",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentFormDialog(
    title: String,
    initial: Student?,
    busy: Boolean,
    existingBatches: List<String>,
    onSave: (name: String, joiningDate: String, parentWhatsapp: String, classTime: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var joiningDate by remember { mutableStateOf(initial?.joiningDate?.ifBlank { DateUtils.todayIso() } ?: DateUtils.todayIso()) }
    var whatsapp by remember { mutableStateOf(initial?.parentWhatsapp.orEmpty()) }
    var classTime by remember { mutableStateOf(initial?.classTime.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    val batchChoices = remember(existingBatches) {
        (existingBatches + SUGGESTED_BATCHES).distinct().take(8)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it; error = null },
                    label = { Text("छात्र का नाम *") },
                    singleLine = true,
                    isError = error != null && name.isBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_name_input")
                )

                IsoDatePickerField(
                    label = "जुड़ने की तारीख *",
                    isoDate = joiningDate,
                    onDateSelected = { joiningDate = it; error = null },
                    testTagName = "student_joining_date_field"
                )

                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { if (it.length <= 20) whatsapp = it },
                    label = { Text("अभिभावक WhatsApp नंबर (वैकल्पिक)") },
                    placeholder = { Text("उदा. 9876543210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_whatsapp_input")
                )

                OutlinedTextField(
                    value = classTime,
                    onValueChange = { if (it.length <= 40) classTime = it },
                    label = { Text("क्लास समय / बैच (वैकल्पिक)") },
                    placeholder = { Text("उदा. 3–4 शाम, 6–7 शाम") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_batch_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    batchChoices.forEach { preset ->
                        FilterChip(
                            selected = classTime.trim() == preset,
                            onClick = { classTime = if (classTime.trim() == preset) "" else preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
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
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) {
                        error = "कृपया छात्र का नाम लिखें।"
                        return@Button
                    }
                    if (!DateUtils.isValidIsoDate(joiningDate)) {
                        error = "कृपया सही जुड़ने की तारीख चुनें।"
                        return@Button
                    }
                    onSave(cleanName, joiningDate, whatsapp.trim(), classTime.trim())
                },
                modifier = Modifier.testTag("student_save_button")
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

@Composable
private fun InviteManageDialog(
    student: Student,
    activeInvite: Invite?,
    activeLink: ParentLink?,
    busy: Boolean,
    onCreateInvite: () -> Unit,
    onCancelInvite: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val token = activeInvite?.id?.takeIf { it.isNotBlank() } ?: student.activeInviteToken

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "${student.name} — निमंत्रण लिंक",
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
                    text = "यह एक निजी, कठिन कोड वाला लिंक है। इससे अभिभावक केवल ${student.name} का रिकॉर्ड देख पाएंगे। आप इसे कभी भी रद्द कर सकते हैं।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (activeLink != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "अभिभावक जुड़े हुए हैं",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            val info = listOf(activeLink.parentName, activeLink.parentEmail)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            if (info.isNotBlank()) {
                                Text(
                                    text = info,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                if (token.isNotBlank()) {
                    val link = TokenUtils.buildInviteLink(token)
                    val readyMessage = WhatsAppHelper.buildInviteMessage(student.name, token)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "लिंक",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = link,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "निजी कोड",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = token,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                WhatsAppHelper.copyToClipboard(context, "निमंत्रण कोड", readyMessage)
                                onShowMessage("निमंत्रण संदेश कॉपी हो गया।")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("कॉपी करें")
                        }
                        OutlinedButton(
                            onClick = { WhatsAppHelper.shareText(context, readyMessage, "निमंत्रण लिंक भेजें") },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("शेयर")
                        }
                    }

                    Button(
                        onClick = {
                            if (student.parentWhatsapp.isBlank()) {
                                onShowMessage("WhatsApp नंबर जुड़ा नहीं है — कृपया संपर्क चुनें।")
                            }
                            WhatsAppHelper.openWhatsApp(context, student.parentWhatsapp, readyMessage)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VivekThemeExtras.colors.whatsapp,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("send_invite_whatsapp_button")
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("WhatsApp पर भेजें")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = !busy,
                            onClick = onCreateInvite,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("नया बनाएं")
                        }
                        OutlinedButton(
                            enabled = !busy,
                            onClick = onCancelInvite,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cancel_invite_button")
                        ) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("लिंक रद्द करें")
                        }
                    }
                } else {
                    Button(
                        enabled = !busy,
                        onClick = onCreateInvite,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("create_invite_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("निजी निमंत्रण लिंक बनाएं")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}
