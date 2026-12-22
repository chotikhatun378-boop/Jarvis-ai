package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.system.JarvisVoiceForegroundService
import com.example.ui.JarvisViewModel
import com.example.ui.components.ArcReactor
import com.example.ui.components.HudCard
import com.example.ui.components.HudErrorCard
import com.example.ui.components.HudStatusPill
import com.example.ui.components.HudTopBar
import com.example.ui.components.OfflineBanner
import com.example.ui.components.ReactorMode
import com.example.ui.components.VoiceWaveform
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun VoiceAssistantScreen(viewModel: JarvisViewModel) {
    BackHandler { viewModel.navigateBack() }

    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val rms by viewModel.voiceManager.rmsLevel.collectAsStateWithLifecycle()
    val partial by viewModel.voiceManager.partialTranscript.collectAsStateWithLifecycle()
    val activeVoice by viewModel.voiceManager.activeVoiceName.collectAsStateWithLifecycle()
    val lastTranscript by viewModel.lastVoiceTranscript.collectAsStateWithLifecycle()
    val replyState by viewModel.voiceReplyState.collectAsStateWithLifecycle()
    val wakeRunning by JarvisVoiceForegroundService.isRunning.collectAsStateWithLifecycle()

    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            viewModel.startVoiceCommandSession()
        } else {
            permissionMessage = "Microphone permission is required so Jarvis can hear your voice commands."
        }
    }

    val wakePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true
        if (micOk) {
            permissionMessage = null
            viewModel.setWakeServiceActive(true)
        } else {
            permissionMessage = "Grant Microphone permission to run the visible Hey Jarvis foreground service."
        }
    }

    val reactorMode = when {
        replyState is UiState.Loading -> ReactorMode.THINKING
        isListening -> ReactorMode.LISTENING
        isSpeaking -> ReactorMode.SPEAKING
        else -> ReactorMode.IDLE
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .navigationBarsPadding()
    ) {
        HudTopBar(
            title = "TALK TO JARVIS",
            subtitle = "VOICE COMMAND MATRIX",
            onBack = { viewModel.navigateBack() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!telemetry.isOnline) {
                OfflineBanner()
            }

            HudStatusPill(
                icon = Icons.Default.RecordVoiceOver,
                label = activeVoice,
                accent = ElectricBlue
            )

            // Language selection
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val langs = listOf("en-IN" to "Hinglish / EN", "hi-IN" to "हिन्दी", "en-US" to "English US")
                langs.forEach { (tag, label) ->
                    FilterChip(
                        selected = prefs.languageTag == tag,
                        onClick = { viewModel.updateLanguage(tag) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                            selectedLabelColor = NeonCyan,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = prefs.languageTag == tag,
                            borderColor = HudBorder,
                            selectedBorderColor = NeonCyan
                        )
                    )
                }
            }

            // Centerpiece Reactor + Waveform
            Spacer(Modifier.height(4.dp))
            ArcReactor(mode = reactorMode, size = 210.dp, rmsLevel = rms)
            VoiceWaveform(
                active = isListening || isSpeaking,
                rmsLevel = if (isSpeaking) 0.65f else rms,
                color = if (isListening) StatusEmerald else NeonCyan
            )
            Text(
                text = when {
                    replyState is UiState.Loading -> "PROCESSING WITH GEMINI..."
                    isListening -> "LISTENING FOR COMMAND..."
                    isSpeaking -> "SPEAKING..."
                    else -> "TAP MIC & SAY \"HEY JARVIS\""
                },
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    isListening -> StatusEmerald
                    replyState is UiState.Loading -> StatusAmber
                    else -> NeonCyan
                }
            )

            // Glowing Start / Stop Microphone button
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(76.dp)
                        .shadow(16.dp, CircleShape, ambientColor = NeonCyan, spotColor = NeonCyan)
                        .clickable {
                            if (isListening) {
                                viewModel.voiceManager.stopListening()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    viewModel.startVoiceCommandSession()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                        .testTag("voice_mic_button"),
                    shape = CircleShape,
                    color = if (isListening) StatusCrimson else NeonCyan,
                    border = BorderStroke(2.dp, VoidBlack)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Start listening",
                            tint = VoidBlack,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                if (isSpeaking) {
                    Surface(
                        modifier = Modifier
                            .size(56.dp)
                            .clickable { viewModel.voiceManager.stopSpeaking() }
                            .testTag("voice_stop_tts_button"),
                        shape = CircleShape,
                        color = PanelNavy,
                        border = BorderStroke(1.5.dp, StatusAmber)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop speaking", tint = StatusAmber)
                        }
                    }
                }
            }

            if (permissionMessage != null) {
                HudErrorCard(message = permissionMessage!!)
            }

            // Live Transcript Card
            val shownTranscript = if (isListening && partial.isNotBlank()) partial else lastTranscript
            if (shownTranscript.isNotBlank()) {
                HudCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonCyan.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Text("YOU SAID", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(shownTranscript, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                }
            }

            // Reply Card
            when (val state = replyState) {
                is UiState.Success -> {
                    HudCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricBlue) {
                        Text("JARVIS RESPONSE", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                        Spacer(Modifier.height(6.dp))
                        Text(state.data, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    }
                }
                is UiState.Error -> {
                    HudErrorCard(
                        message = state.message,
                        onRetry = {
                            if (lastTranscript.isNotBlank()) {
                                viewModel.processVoiceOrQuickCommand(lastTranscript)
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    )
                }
                else -> {}
            }

            // Sample Command Chips
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Text("TRY SAYING (EN / HINGLISH / HI)", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                Spacer(Modifier.height(8.dp))
                val examples = listOf(
                    "Torch on karo",
                    "Battery kitni hai?",
                    "Remind me to drink water",
                    "Set alarm for 7:00 AM",
                    "Lock my phone"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    examples.forEach { sample ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.processVoiceOrQuickCommand(sample) }
                                .testTag("sample_cmd_${sample.lowercase().replace(" ", "_").take(14)}"),
                            shape = RoundedCornerShape(10.dp),
                            color = VoidBlack.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, HudBorder)
                        ) {
                            Text(
                                text = "\"$sample\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Foreground Wake Service Toggle (Honest Android Compliance)
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Foreground \"Hey Jarvis\" Service",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Uses an Android foreground service with a visible notification and Stop button. Always-on hidden listening is not allowed by Android.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = wakeRunning,
                        onCheckedChange = { enable ->
                            if (enable) {
                                val perms = buildList {
                                    add(Manifest.permission.RECORD_AUDIO)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                wakePermLauncher.launch(perms)
                            } else {
                                viewModel.setWakeServiceActive(false)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidBlack,
                            checkedTrackColor = NeonCyan
                        ),
                        modifier = Modifier.testTag("wake_service_switch")
                    )
                }
            }
            Text(
                text = "Voice uses Android SpeechRecognizer & Natural Male TTS.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
