package com.example.ui.teacher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Grading
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.performSignOut
import com.example.data.UiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.VivekLogoCompact
import com.example.viewmodel.TeacherDashboardData
import com.example.viewmodel.TeacherViewModel
import kotlinx.coroutines.launch

enum class TeacherTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    STUDENTS(R.string.tab_students, Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_students"),
    ATTENDANCE(R.string.tab_attendance, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck, "nav_attendance"),
    FEES(R.string.tab_fees, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_fees"),
    SCORES(R.string.tab_scores, Icons.Rounded.Grading, Icons.Outlined.Grading, "nav_scores"),
    NOTICES(R.string.tab_notices, Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_notices")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherShell(
    viewModel: TeacherViewModel,
    onSignedOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableStateOf(TeacherTab.STUDENTS) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val showSnackbar: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    }

    BackHandler(enabled = selectedTab != TeacherTab.STUDENTS) {
        selectedTab = TeacherTab.STUDENTS
    }

    val feeAlertCount = remember(state) {
        val data = (state as? UiState.Success)?.data ?: return@remember 0
        data.feeSummaries.count { it.needsFeeReminder || it.overdueFees.isNotEmpty() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("teacher_shell"),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            VivekLogoCompact(subtitle = stringResource(R.string.teacher_name))
                        },
                        actions = {
                            IconButton(
                                onClick = { showSignOutDialog = true },
                                modifier = Modifier.testTag("teacher_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = stringResource(R.string.cd_sign_out),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets.navigationBars,
                        tonalElevation = 0.dp
                    ) {
                        TeacherTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    TeacherTabIcon(
                                        tab = tab,
                                        selected = selected,
                                        feeAlertCount = feeAlertCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        TeacherTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    TeacherTabIcon(
                                        tab = tab,
                                        selected = selected,
                                        feeAlertCount = feeAlertCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxSize()
                    ) {
                        when (val current = state) {
                            UiState.Loading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "जानकारी लोड हो रही है...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.CloudOff,
                                        title = "डेटा लोड नहीं हो सका",
                                        description = current.message,
                                        action = {
                                            Button(onClick = { viewModel.retry() }) {
                                                Text(stringResource(R.string.retry))
                                            }
                                        }
                                    )
                                }
                            }

                            is UiState.Success -> {
                                TeacherTabContent(
                                    tab = selectedTab,
                                    data = current.data,
                                    busy = busy,
                                    viewModel = viewModel,
                                    onShowMessage = showSnackbar,
                                    onGoToStudents = { selectedTab = TeacherTab.STUDENTS }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        ConfirmActionDialog(
            title = stringResource(R.string.sign_out_confirm_title),
            message = stringResource(R.string.sign_out_confirm_body),
            confirmLabel = stringResource(R.string.sign_out),
            isDestructive = true,
            onConfirm = {
                showSignOutDialog = false
                val cm = CredentialManager.create(context)
                performSignOut(cm, scope, onSignOutComplete = onSignedOut)
            },
            onDismiss = { showSignOutDialog = false }
        )
    }
}

@Composable
private fun TeacherTabIcon(
    tab: TeacherTab,
    selected: Boolean,
    feeAlertCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == TeacherTab.FEES && feeAlertCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) {
                    Text(if (feeAlertCount > 9) "9+" else feeAlertCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}

@Composable
private fun TeacherTabContent(
    tab: TeacherTab,
    data: TeacherDashboardData,
    busy: Boolean,
    viewModel: TeacherViewModel,
    onShowMessage: (String) -> Unit,
    onGoToStudents: () -> Unit
) {
    when (tab) {
        TeacherTab.STUDENTS -> StudentsScreen(
            students = data.students,
            invites = data.invites,
            parentLinks = data.parentLinks,
            batches = data.batches,
            busy = busy,
            onAddStudent = { name, date, phone, batch ->
                viewModel.addStudent(name, date, phone, batch)
            },
            onUpdateStudent = { student, name, date, phone, batch ->
                viewModel.updateStudent(student, name, date, phone, batch)
            },
            onDeleteStudent = { viewModel.deleteStudent(it) },
            onCreateInvite = { viewModel.createInvite(it) },
            onCancelInvite = { viewModel.cancelInvite(it) },
            onShowMessage = onShowMessage
        )

        TeacherTab.ATTENDANCE -> AttendanceScreen(
            students = data.students,
            attendance = data.attendance,
            batches = data.batches,
            todayIso = data.todayIso,
            onMarkAttendance = { student, date, status ->
                viewModel.markAttendance(student, date, status)
            },
            onShowMessage = onShowMessage,
            onGoToStudents = onGoToStudents
        )

        TeacherTab.FEES -> FeesScreen(
            summaries = data.feeSummaries,
            todayIso = data.todayIso,
            busy = busy,
            onCreateFee = { student, amount, monthKey, dueDate, note, sendNow, onCreated ->
                viewModel.createFee(student, amount, monthKey, dueDate, note, sendNow, onCreated)
            },
            onSendFee = { fee, onSent -> viewModel.sendFeeToParent(fee, onSent) },
            onRecordPayment = { fee, amount, date, method, note ->
                viewModel.recordPayment(fee, amount, date, method, note)
            },
            onDeleteFee = { viewModel.deleteFee(it) },
            onShowMessage = onShowMessage,
            onGoToStudents = onGoToStudents
        )

        TeacherTab.SCORES -> ScoresScreen(
            students = data.students,
            scores = data.scores,
            busy = busy,
            onAddScore = { student, testName, date, marks, total ->
                viewModel.addScore(student, testName, date, marks, total)
            },
            onDeleteScore = { viewModel.deleteScore(it) },
            onGoToStudents = onGoToStudents
        )

        TeacherTab.NOTICES -> NoticesScreen(
            students = data.students,
            batches = data.batches,
            notices = data.notices,
            busy = busy,
            onAddNotice = { title, message, targetType, batch, student ->
                viewModel.addNotice(title, message, targetType, batch, student)
            },
            onDeleteNotice = { viewModel.deleteNotice(it) }
        )
    }
}
