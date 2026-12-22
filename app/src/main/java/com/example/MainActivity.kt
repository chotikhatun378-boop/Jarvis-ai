package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.JarvisAiService
import com.example.core.JarvisVoiceManager
import com.example.core.PreferencesManager
import com.example.core.configureAppCheck
import com.example.core.performSignOut
import com.example.data.ActionConfirmType
import com.example.data.JarvisRepository
import com.example.data.JarvisScreen
import com.example.system.DeviceController
import com.example.ui.JarvisViewModel
import com.example.ui.screens.AppsLauncherScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CameraVisionScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PhoneControlScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.ScreenVisionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelNavy
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent BEFORE UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val wakeUtterance = intent?.getStringExtra("jarvis_wake_utterance")

        setContent {
            JarvisTheme {
                JarvisAppRoot(initialWakeUtterance = wakeUtterance)
            }
        }
    }
}

@Composable
private fun JarvisAppRoot(initialWakeUtterance: String?) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedJarvisShell(
                userId = user.uid,
                userName = user.displayName ?: user.email?.substringBefore("@") ?: "Commander",
                userEmail = user.email.orEmpty(),
                initialWakeUtterance = initialWakeUtterance
            )
        }
    }
}

@Composable
private fun AuthenticatedJarvisShell(
    userId: String,
    userName: String,
    userEmail: String,
    initialWakeUtterance: String?
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: JarvisViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                JarvisViewModel(
                    appContext = appContext,
                    repository = JarvisRepository(appContext),
                    aiService = JarvisAiService(),
                    preferencesManager = PreferencesManager(appContext),
                    voiceManager = JarvisVoiceManager(appContext),
                    deviceController = DeviceController(appContext)
                )
            }
        }
    )

    LaunchedEffect(initialWakeUtterance) {
        if (!initialWakeUtterance.isNullOrBlank()) {
            viewModel.navigate(JarvisScreen.VOICE)
            viewModel.processVoiceOrQuickCommand(initialWakeUtterance)
        }
    }

    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingPhoneAction.collectAsStateWithLifecycle()

    when (screen) {
        JarvisScreen.DASHBOARD -> DashboardScreen(viewModel = viewModel, userName = userName)
        JarvisScreen.VOICE -> VoiceAssistantScreen(viewModel = viewModel)
        JarvisScreen.CHAT -> ChatScreen(viewModel = viewModel)
        JarvisScreen.CAMERA_VISION -> CameraVisionScreen(viewModel = viewModel)
        JarvisScreen.SCREEN_VISION -> ScreenVisionScreen(viewModel = viewModel)
        JarvisScreen.PHONE_CONTROL -> PhoneControlScreen(viewModel = viewModel)
        JarvisScreen.APPS -> AppsLauncherScreen(viewModel = viewModel)
        JarvisScreen.REMINDERS -> RemindersScreen(viewModel = viewModel)
        JarvisScreen.SETTINGS -> SettingsScreen(
            viewModel = viewModel,
            userEmail = userEmail,
            onSignOut = {
                performSignOut(
                    credentialManager = credentialManager,
                    scope = scope
                )
            }
        )
    }

    pendingAction?.let { action ->
        val isCall = action.type == ActionConfirmType.CALL
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingPhoneAction() },
            containerColor = PanelNavy,
            title = {
                Text(
                    text = if (isCall) "Confirm Phone Call" else "Confirm SMS Draft",
                    color = NeonCyan
                )
            },
            text = {
                Text(
                    text = if (isCall) {
                        "Open Android dialer for ${action.target}?"
                    } else {
                        "Open SMS composer to ${action.target} with message:\n\"${action.body}\""
                    }
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmPendingPhoneAction() }) {
                    Text(if (isCall) "Open Dialer" else "Open SMS")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingPhoneAction() }) {
                    Text("Cancel")
                }
            }
        )
    }
}
