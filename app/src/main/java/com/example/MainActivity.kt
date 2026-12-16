package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CoachingRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.parent.ParentShell
import com.example.ui.teacher.TeacherShell
import com.example.ui.theme.VivekCoachingTheme
import com.example.util.AppConfig
import com.example.util.TokenUtils
import com.example.viewmodel.ParentViewModel
import com.example.viewmodel.TeacherViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val pendingInviteToken = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractInviteFromIntent(intent)

        setContent {
            VivekCoachingTheme {
                val inviteToken by pendingInviteToken.collectAsStateWithLifecycle()
                AppRoot(
                    pendingInviteToken = inviteToken,
                    onInviteConsumed = { pendingInviteToken.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractInviteFromIntent(intent)
    }

    private fun extractInviteFromIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val data = intent.data ?: return
        if (data.scheme != AppConfig.INVITE_SCHEME || data.host != AppConfig.INVITE_HOST) return
        val segment = data.pathSegments?.firstOrNull() ?: return
        if (TokenUtils.isValidToken(segment)) {
            pendingInviteToken.value = segment
        }
    }
}

@Composable
private fun AppRoot(
    pendingInviteToken: String?,
    onInviteConsumed: () -> Unit
) {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            pendingInviteToken = pendingInviteToken,
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        val uid = user.uid
        val isTeacherAdmin = AppConfig.isAdminEmail(user.email, user.isEmailVerified)
        key(uid, isTeacherAdmin) {
            if (isTeacherAdmin) {
                val teacherVm: TeacherViewModel = viewModel(
                    key = "teacher_$uid",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            TeacherViewModel(CoachingRepository(db, auth), uid)
                        }
                    }
                )
                TeacherShell(
                    viewModel = teacherVm,
                    onSignedOut = { currentUser = null }
                )
            } else {
                val parentEmail = user.email.orEmpty()
                val parentName = user.displayName.orEmpty()
                val parentVm: ParentViewModel = viewModel(
                    key = "parent_$uid",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            ParentViewModel(
                                repository = CoachingRepository(db, auth),
                                currentUserId = uid,
                                parentEmail = parentEmail,
                                parentName = parentName
                            )
                        }
                    }
                )
                ParentShell(
                    viewModel = parentVm,
                    parentEmail = parentEmail,
                    pendingInviteToken = pendingInviteToken,
                    onInviteConsumed = onInviteConsumed,
                    onSignedOut = { currentUser = null }
                )
            }
        }
    }
}
