package com.example.ui.teacher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Notice
import com.example.data.NoticeTargetType
import com.example.data.Student
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.util.DateUtils

@Composable
fun NoticesScreen(
    students: List<Student>,
    batches: List<String>,
    notices: List<Notice>,
    busy: Boolean,
    onAddNotice: (
        title: String,
        message: String,
        targetType: NoticeTargetType,
        targetBatch: String,
        targetStudent: Student?
    ) -> Unit,
    onDeleteNotice: (Notice) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var deletingNotice by remember { mutableStateOf<Notice?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notices_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (notices.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Campaign,
                        title = "अभी कोई सूचना नहीं भेजी गई है",
                        description = "किसी एक बैच या किसी एक छात्र के लिए सूचना लिखें। संबंधित अभिभावक को यह तुरंत दिखाई देगी।",
                        action = {
                            if (students.isNotEmpty() || batches.isNotEmpty()) {
                                Button(onClick = { showAddDialog = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("पहली सूचना लिखें")
                                }
                            }
                        }
                    )
                }
            } else {
                items(notices, key = { it.id }) { notice ->
                    NoticeCard(
                        notice = notice,
                        onDelete = { deletingNotice = notice }
                    )
                }
            }
        }

        if (students.isNotEmpty() || batches.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("सूचना भेजें") },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("fab_add_notice")
            )
        }
    }

    if (showAddDialog) {
        AddNoticeDialog(
            students = students,
            batches = batches,
            busy = busy,
            onSave = { title, message, targetType, batch, student ->
                onAddNotice(title, message, targetType, batch, student)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    deletingNotice?.let { notice ->
        ConfirmActionDialog(
            title = "सूचना हटाएं?",
            message = "'${notice.title}' सूचना हटा दी जाएगी।",
            confirmLabel = stringResource(R.string.delete),
            isDestructive = true,
            onConfirm = {
                onDeleteNotice(notice)
                deletingNotice = null
            },
            onDismiss = { deletingNotice = null }
        )
    }
}

@Composable
fun NoticeCard(
    notice: Notice,
    onDelete: (() -> Unit)? = null
) {
    val isBatch = notice.parsedTargetType() == NoticeTargetType.BATCH
    val audienceText = if (isBatch) {
        "बैच: ${notice.targetBatch}"
    } else {
        "छात्र: ${notice.targetStudentName.ifBlank { "व्यक्तिगत" }}"
    }
    val dateLabel = DateUtils.formatTimestampShort(notice.createdAt?.toDate())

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
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = audienceText,
                    containerColor = if (isBatch) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (isBatch) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    icon = if (isBatch) Icons.Rounded.Groups else Icons.Rounded.Person
                )
                Spacer(Modifier.weight(1f))
                if (dateLabel.isNotBlank()) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
            Text(
                text = notice.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = notice.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddNoticeDialog(
    students: List<Student>,
    batches: List<String>,
    busy: Boolean,
    onSave: (String, String, NoticeTargetType, String, Student?) -> Unit,
    onDismiss: () -> Unit
) {
    var targetType by remember {
        mutableStateOf(if (batches.isNotEmpty()) NoticeTargetType.BATCH else NoticeTargetType.STUDENT)
    }
    var selectedBatch by remember { mutableStateOf(batches.firstOrNull().orEmpty()) }
    var selectedStudent by remember { mutableStateOf(students.firstOrNull()) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("नई सूचना भेजें", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = targetType == NoticeTargetType.BATCH,
                        onClick = { targetType = NoticeTargetType.BATCH; dropdownExpanded = false; error = null },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text("बैच के लिए")
                    }
                    SegmentedButton(
                        selected = targetType == NoticeTargetType.STUDENT,
                        onClick = { targetType = NoticeTargetType.STUDENT; dropdownExpanded = false; error = null },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text("एक छात्र के लिए")
                    }
                }

                if (targetType == NoticeTargetType.BATCH) {
                    if (batches.isEmpty()) {
                        Text(
                            text = "अभी किसी छात्र में बैच/क्लास समय नहीं जोड़ा गया है। पहले छात्र के विवरण में समय जोड़ें या 'एक छात्र के लिए' चुनें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        ExposedDropdownMenuBox(
                            expanded = dropdownExpanded,
                            onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedBatch,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("बैच चुनें *") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(dropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false }
                            ) {
                                batches.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b) },
                                        onClick = { selectedBatch = b; dropdownExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedStudent?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("छात्र चुनें *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(dropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            students.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.name) },
                                    onClick = { selectedStudent = s; dropdownExpanded = false }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it; error = null },
                    label = { Text("शीर्षक *") },
                    placeholder = { Text("उदा. कल की क्लास का समय") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notice_title_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = { if (it.length <= 1000) message = it; error = null },
                    label = { Text("सूचना संदेश *") },
                    placeholder = { Text("यहाँ पूरी बात लिखें...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notice_message_input")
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
                    val cleanTitle = title.trim()
                    val cleanMsg = message.trim()
                    when {
                        cleanTitle.isEmpty() -> error = "कृपया शीर्षक लिखें।"
                        cleanMsg.isEmpty() -> error = "कृपया संदेश लिखें।"
                        targetType == NoticeTargetType.BATCH && selectedBatch.isBlank() ->
                            error = "कृपया बैच चुनें।"
                        targetType == NoticeTargetType.STUDENT && selectedStudent == null ->
                            error = "कृपया छात्र चुनें।"
                        else -> onSave(cleanTitle, cleanMsg, targetType, selectedBatch, selectedStudent)
                    }
                },
                modifier = Modifier.testTag("notice_save_button")
            ) {
                Text("भेजें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
