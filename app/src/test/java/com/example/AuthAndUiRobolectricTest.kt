package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.FeeRecord
import com.example.data.Student
import com.example.domain.CoachingCalculators
import com.example.ui.auth.AuthScreen
import com.example.ui.parent.ParentInviteRedeemContent
import com.example.ui.teacher.FeesScreen
import com.example.ui.teacher.NoticesScreen
import com.example.ui.teacher.ScoresScreen
import com.example.ui.teacher.StudentsScreen
import com.example.ui.theme.VivekCoachingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthAndUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `auth screen renders Vivek Kumar logo, teacher name, sign-in button, and pending invite notice`() {
        composeRule.setContent {
            VivekCoachingTheme {
                AuthScreen(
                    pendingInviteToken = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
                    onAuthSuccess = {},
                    enableAutoSignIn = false,
                    onSignInClickOverride = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("विवेक कुमार").assertIsDisplayed()
        composeRule.onNodeWithText("विवेक कुमार सर").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("pending_invite_notice").assertIsDisplayed()
    }

    @Test
    fun `students screen starts empty with no sample data and opens add dialog`() {
        composeRule.setContent {
            VivekCoachingTheme {
                StudentsScreen(
                    students = emptyList(),
                    invites = emptyList(),
                    parentLinks = emptyList(),
                    batches = emptyList(),
                    busy = false,
                    onAddStudent = { _, _, _, _ -> },
                    onUpdateStudent = { _, _, _, _, _ -> },
                    onDeleteStudent = {},
                    onCreateInvite = {},
                    onCancelInvite = {},
                    onShowMessage = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("अभी कोई छात्र नहीं जुड़ा है").assertIsDisplayed()
        composeRule.onNodeWithTag("empty_add_student_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("student_joining_date_field").assertIsDisplayed()
    }

    @Test
    fun `fees screen shows one box per student with Hindi reminder and overdue alert`() {
        val student = Student(id = "s1", name = "रोहन", joiningDate = "2026-11-10", classTime = "6–7 शाम")
        val fee = FeeRecord(
            id = "f1",
            studentId = "s1",
            studentName = "रोहन",
            amount = 500,
            paidAmount = 0,
            monthKey = "2026-11",
            dueDate = "2026-11-20",
            sentToParent = true
        )
        val summary = CoachingCalculators.computeStudentFeeSummary(student, listOf(fee), emptyList(), "2026-12-16")

        composeRule.setContent {
            VivekCoachingTheme {
                FeesScreen(
                    summaries = listOf(summary),
                    todayIso = "2026-12-16",
                    busy = false,
                    onCreateFee = { _, _, _, _, _, _, _ -> },
                    onSendFee = { _, _ -> },
                    onRecordPayment = { _, _, _, _, _ -> },
                    onDeleteFee = {},
                    onShowMessage = {},
                    onGoToStudents = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_fee_box_s1").assertIsDisplayed()
        composeRule.onNodeWithTag("fee_reminder_pill_s1").assertIsDisplayed()
        composeRule.onNodeWithTag("fee_overdue_pill_s1").assertIsDisplayed()
        composeRule.onNodeWithText("रोहन की फीस बनानी है (दिसंबर 2026)", substring = true).assertIsDisplayed()
    }

    @Test
    fun `parent invite redeem enables submit only when input is entered`() {
        var submitted = ""
        composeRule.setContent {
            VivekCoachingTheme {
                ParentInviteRedeemContent(
                    parentEmail = "parent@example.com",
                    initialToken = "",
                    revokedNotice = true,
                    redeeming = false,
                    error = null,
                    onClearError = {},
                    onRedeem = { submitted = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parent_redeem_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("parent_invite_input").performTextInput("vivekcoaching://invite/AbCdEfGhIjKlMnOpQrStUvWxYz123456")
        composeRule.onNodeWithTag("parent_redeem_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("vivekcoaching://invite/AbCdEfGhIjKlMnOpQrStUvWxYz123456", submitted)
    }

    @Test
    fun `scores and notices screens show clean empty states with no sample data`() {
        composeRule.setContent {
            VivekCoachingTheme {
                ScoresScreen(
                    students = emptyList(),
                    scores = emptyList(),
                    busy = false,
                    onAddScore = { _, _, _, _, _ -> },
                    onDeleteScore = {},
                    onGoToStudents = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("टेस्ट अंक के लिए पहले छात्र जोड़ें").assertIsDisplayed()
    }

    @Test
    fun `notices screen shows empty state when no notices exist`() {
        composeRule.setContent {
            VivekCoachingTheme {
                NoticesScreen(
                    students = listOf(Student(id = "s1", name = "रोहन", joiningDate = "2026-12-01")),
                    batches = emptyList(),
                    notices = emptyList(),
                    busy = false,
                    onAddNotice = { _, _, _, _, _ -> },
                    onDeleteNotice = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("अभी कोई सूचना नहीं भेजी गई है").assertIsDisplayed()
        composeRule.onNodeWithTag("fab_add_notice").assertIsDisplayed()
    }
}
