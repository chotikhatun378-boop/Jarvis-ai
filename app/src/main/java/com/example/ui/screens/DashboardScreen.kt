package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.JarvisScreen
import com.example.ui.JarvisViewModel
import com.example.ui.components.ArcReactor
import com.example.ui.components.HudStatusPill
import com.example.ui.components.OfflineBanner
import com.example.ui.components.ReactorMode
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.PlasmaTeal
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private data class DashboardTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val screen: JarvisScreen,
    val testTag: String
)

@Composable
fun DashboardScreen(
    viewModel: JarvisViewModel,
    userName: String
) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceManager.isListening.collectAsStateWithLifecycle()
    val activeVoice by viewModel.voiceManager.activeVoiceName.collectAsStateWithLifecycle()
    val rms by viewModel.voiceManager.rmsLevel.collectAsStateWithLifecycle()

    var quickCommand by remember { mutableStateOf("") }

    val reactorMode = when {
        isListening -> ReactorMode.LISTENING
        isSpeaking -> ReactorMode.SPEAKING
        else -> ReactorMode.IDLE
    }

    val tiles = remember {
        listOf(
            DashboardTile("TALK TO JARVIS", "Voice • Hindi/EN", Icons.Default.Mic, NeonCyan, JarvisScreen.VOICE, "tile_voice"),
            DashboardTile("SCREEN VISION", "Capture & Explain", Icons.Default.Screenshot, ElectricBlue, JarvisScreen.SCREEN_VISION, "tile_screen_vision"),
            DashboardTile("CAMERA VISION", "Live AI & OCR", Icons.Default.CameraAlt, PlasmaTeal, JarvisScreen.CAMERA_VISION, "tile_camera_vision"),
            DashboardTile("PHONE CONTROL", "Torch • Vol • Lock", Icons.Default.Smartphone, StatusAmber, JarvisScreen.PHONE_CONTROL, "tile_phone_control"),
            DashboardTile("OPEN APPS", "Installed Launcher", Icons.Default.Apps, StatusEmerald, JarvisScreen.APPS, "tile_apps"),
            DashboardTile("SMART REMINDERS", "Tasks & Alerts", Icons.Default.NotificationsActive, ElectricBlue, JarvisScreen.REMINDERS, "tile_reminders"),
            DashboardTile("AI CHAT", "Gemini Assistant", Icons.AutoMirrored.Filled.Chat, NeonCyan, JarvisScreen.CHAT, "tile_chat"),
            DashboardTile("SETTINGS", "Voice & Security", Icons.Default.Settings, TextSecondary, JarvisScreen.SETTINGS, "tile_settings")
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_jarvis_hero_1797921824993),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.4f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            VoidBlack.copy(alpha = 0.45f),
                            VoidBlack.copy(alpha = 0.85f),
                            VoidBlack
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "JARVIS AI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonCyan
                    )
                    Text(
                        text = "Welcome back, $userName",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { viewModel.navigate(JarvisScreen.SETTINGS) },
                    modifier = Modifier.testTag("header_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = NeonCyan)
                }
            }

            // Status pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudStatusPill(
                    icon = if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                    label = "${telemetry.batteryPercent}%",
                    accent = if (telemetry.batteryPercent <= 15) StatusAmber else StatusEmerald
                )
                HudStatusPill(
                    icon = if (telemetry.isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                    label = telemetry.networkType.uppercase(),
                    accent = if (telemetry.isOnline) NeonCyan else StatusAmber
                )
                HudStatusPill(
                    icon = Icons.Default.RecordVoiceOver,
                    label = if (isSpeaking) "SPEAKING" else "MALE TTS",
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!telemetry.isOnline) {
                OfflineBanner()
            }

            if (banner != null) {
                StatusToastBanner(message = banner!!, onDismiss = { viewModel.clearBanner() })
            }

            // Central Arc Reactor Hero
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.navigate(JarvisScreen.VOICE) }
                    .testTag("hero_arc_reactor"),
                shape = RoundedCornerShape(24.dp),
                color = PanelNavy.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArcReactor(
                        mode = reactorMode,
                        size = 168.dp,
                        rmsLevel = rms
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = when {
                            isListening -> "LISTENING..."
                            isSpeaking -> "SPEAKING"
                            else -> "TAP TO SPEAK • HEY JARVIS"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonCyan
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = activeVoice,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Quick command bar
            OutlinedTextField(
                value = quickCommand,
                onValueChange = { quickCommand = it },
                placeholder = {
                    Text(
                        "Ask or command (e.g. \"torch on karo\", \"battery status\")",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = HudBorder,
                    focusedContainerColor = PanelNavy.copy(alpha = 0.9f),
                    unfocusedContainerColor = PanelNavy.copy(alpha = 0.78f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (quickCommand.isNotBlank()) {
                                val cmd = quickCommand
                                quickCommand = ""
                                viewModel.navigate(JarvisScreen.VOICE)
                                viewModel.processVoiceOrQuickCommand(cmd)
                            }
                        },
                        modifier = Modifier.testTag("quick_command_send")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = NeonCyan)
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (quickCommand.isNotBlank()) {
                            val cmd = quickCommand
                            quickCommand = ""
                            viewModel.navigate(JarvisScreen.VOICE)
                            viewModel.processVoiceOrQuickCommand(cmd)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_command_input")
            )

            // 8 Main Action Buttons (adaptive 2 or 4 columns)
            Text(
                text = "COMMAND MATRIX",
                style = MaterialTheme.typography.labelLarge,
                color = NeonCyan.copy(alpha = 0.85f)
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 600.dp) 4 else 2
                val rows = tiles.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTiles.forEach { tile ->
                                DashboardTileCard(
                                    tile = tile,
                                    onClick = { viewModel.navigate(tile.screen) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowTiles.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DashboardTileCard(
    tile: DashboardTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(106.dp)
            .clickable(onClick = onClick)
            .testTag(tile.testTag),
        shape = RoundedCornerShape(18.dp),
        color = PanelNavy.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, tile.accent.copy(alpha = 0.42f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(tile.accent.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(tile.accent.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.title,
                    tint = tile.accent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = tile.title,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
