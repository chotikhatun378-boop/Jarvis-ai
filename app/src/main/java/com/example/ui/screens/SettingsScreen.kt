package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.ui.JarvisViewModel
import com.example.ui.components.HudCard
import com.example.ui.components.HudTopBar
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun SettingsScreen(
    viewModel: JarvisViewModel,
    userEmail: String,
    onSignOut: () -> Unit
) {
    BackHandler { viewModel.navigateBack() }

    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val activeVoice by viewModel.voiceManager.activeVoiceName.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    var newMemory by remember { mutableStateOf("") }

    val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val notifOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true
    val adminOk = viewModel.deviceController.isDeviceAdminActive()
    val accessOk = viewModel.deviceController.isAccessibilityEnabled()
    val notifReadOk = viewModel.deviceController.isNotificationListenerEnabled()

    val appSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {}

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .navigationBarsPadding()
    ) {
        HudTopBar(
            title = "SETTINGS",
            subtitle = "VOICE, PRIVACY & PERMISSIONS",
            onBack = { viewModel.navigateBack() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Voice Settings
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = NeonCyan)
                    Text("NATURAL MALE VOICE & TTS", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                }
                Spacer(Modifier.height(6.dp))
                Text("Active voice: $activeVoice", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(10.dp))

                Text("Speech Speed: ${"%.2f".format(prefs.voiceSpeed)}x", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                Slider(
                    value = prefs.voiceSpeed,
                    onValueChange = { viewModel.updateVoiceSpeed(it) },
                    valueRange = 0.6f..1.6f,
                    colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                )

                Text("Voice Pitch: ${"%.2f".format(prefs.voicePitch)}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                Slider(
                    value = prefs.voicePitch,
                    onValueChange = { viewModel.updateVoicePitch(it) },
                    valueRange = 0.6f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en-IN" to "Hinglish", "hi-IN" to "Hindi", "en-US" to "English").forEach { (tag, label) ->
                        FilterChip(
                            selected = prefs.languageTag == tag,
                            onClick = { viewModel.updateLanguage(tag) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NeonCyan.copy(alpha = 0.2f), selectedLabelColor = NeonCyan)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Auto-speak replies", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                    Switch(
                        checked = prefs.autoSpeak,
                        onCheckedChange = { viewModel.updateAutoSpeak(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = NeonCyan)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val phrase = if (prefs.languageTag == "hi-IN") {
                            "Namaste, main Jarvis hoon. Aapka personal AI assistant taiyaar hai."
                        } else {
                            "Good evening. Jarvis AI is online and all systems are operating normally."
                        }
                        viewModel.voiceManager.speak(phrase)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidBlack),
                    modifier = Modifier.fillMaxWidth().testTag("test_voice_button")
                ) {
                    Text("Test Natural Male Voice", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Privacy & Memory Consent
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Psychology, contentDescription = null, tint = ElectricBlue)
                    Text("HISTORY & MEMORY CONSENT", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Save Conversation History", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("When OFF, chats stay only in memory for this session.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = prefs.historyConsent,
                        onCheckedChange = { viewModel.updateHistoryConsent(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = NeonCyan)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Use Personal Memory Notes", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("Includes saved facts below as context for Gemini.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = prefs.memoryConsent,
                        onCheckedChange = { viewModel.updateMemoryConsent(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = ElectricBlue)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newMemory,
                        onValueChange = { newMemory = it.take(300) },
                        placeholder = { Text("Add a memory note (e.g. Call me Boss)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (newMemory.isNotBlank()) {
                            viewModel.addMemory(newMemory)
                            newMemory = ""
                        }
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Save memory", tint = NeonCyan)
                    }
                }
                val memList = (memoriesState as? UiState.Success)?.data.orEmpty()
                memList.forEach { fact ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${fact.fact}", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.deleteMemory(fact.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete memory", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Permissions & Security Center
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = StatusEmerald)
                    Text("PERMISSIONS & SECURITY", style = MaterialTheme.typography.labelLarge, color = StatusEmerald)
                }
                Spacer(Modifier.height(8.dp))
                PermissionRow("Microphone", "Voice commands & foreground wake mode", micOk)
                PermissionRow("Camera", "Live CameraX object & OCR vision", camOk)
                PermissionRow("Notifications", "Reminders & visible service indicator", notifOk)
                PermissionRow("Device Admin", "Authorized Screen Lock only", adminOk)
                PermissionRow("Accessibility", "Optional screen reading & nav shortcuts", accessOk)
                PermissionRow("Notification Access", "Optional notification summaries", notifReadOk)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        appSettingsLauncher.launch(
                            android.content.Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", context.packageName, null)
                            )
                        )
                    },
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth().testTag("open_app_permissions_button")
                ) {
                    Text("Manage / Disable Permissions in Android Settings", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
                }
            }

            // Account
            HudCard(modifier = Modifier.fillMaxWidth(), borderColor = StatusCrimson.copy(alpha = 0.5f)) {
                Text("ACCOUNT", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(userEmail.ifBlank { "Google Account" }, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCrimson, contentColor = TextPrimary),
                    modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PermissionRow(name: String, reason: String, granted: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(reason, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Text(
            text = if (granted) "GRANTED" else "OFF",
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) StatusEmerald else TextSecondary
        )
    }
}
