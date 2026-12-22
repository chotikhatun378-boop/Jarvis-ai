package com.example.ui.screens

import android.Manifest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.system.JarvisNotificationListenerService
import com.example.ui.JarvisViewModel
import com.example.ui.components.HudCard
import com.example.ui.components.HudTopBar
import com.example.ui.components.StatusToastBanner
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
fun PhoneControlScreen(viewModel: JarvisViewModel) {
    BackHandler { viewModel.navigateBack() }

    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val notifications by JarvisNotificationListenerService.notifications.collectAsStateWithLifecycle()

    var volumeSlider by remember(telemetry.mediaVolume) { mutableFloatStateOf(telemetry.mediaVolume.toFloat()) }
    var showAlarmDialog by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showCallDialog by remember { mutableStateOf(false) }
    var showSmsDialog by remember { mutableStateOf(false) }
    var showWebDialog by remember { mutableStateOf(false) }

    val adminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshTelemetry()
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.deviceController.showNotification("Jarvis AI Ready", "All systems nominal. Voice & vision modules standing by.")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshTelemetry()
    }

    val isAdmin = viewModel.deviceController.isDeviceAdminActive()
    val notifListenerEnabled = viewModel.deviceController.isNotificationListenerEnabled()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .navigationBarsPadding()
    ) {
        HudTopBar(
            title = "PHONE CONTROL",
            subtitle = "HARDWARE & ANDROID APIs",
            onBack = { viewModel.navigateBack() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (banner != null) {
                StatusToastBanner(message = banner!!, onDismiss = { viewModel.clearBanner() })
            }

            // Battery & Network Telemetry
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HudCard(modifier = Modifier.weight(1f), borderColor = StatusEmerald.copy(alpha = 0.5f)) {
                    Icon(
                        if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = "Battery",
                        tint = StatusEmerald
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("${telemetry.batteryPercent}%", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text(
                        "${if (telemetry.isCharging) "Charging" else "Battery"} • ${telemetry.batteryTempC}°C",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                HudCard(modifier = Modifier.weight(1f), borderColor = NeonCyan.copy(alpha = 0.5f)) {
                    Icon(Icons.Default.Wifi, contentDescription = "Network", tint = if (telemetry.isOnline) NeonCyan else StatusAmber)
                    Spacer(Modifier.height(6.dp))
                    Text(telemetry.networkType, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        if (telemetry.isOnline) "Connected" else "No internet",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // Flashlight & Volume
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (telemetry.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = null,
                        tint = if (telemetry.flashlightOn) StatusAmber else TextSecondary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Flashlight / Torch", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(if (telemetry.flashlightOn) "ACTIVE" else "OFF", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Switch(
                        checked = telemetry.flashlightOn,
                        onCheckedChange = { viewModel.toggleFlashlight(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = StatusAmber),
                        modifier = Modifier.testTag("flashlight_switch")
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.VolumeUp, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                    Text("Media Volume: ${volumeSlider.toInt()}/${telemetry.maxMediaVolume}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                }
                Slider(
                    value = volumeSlider,
                    onValueChange = {
                        volumeSlider = it
                        viewModel.setMediaVolume(it.toInt())
                    },
                    valueRange = 0f..telemetry.maxMediaVolume.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan),
                    modifier = Modifier.testTag("volume_slider")
                )
            }

            // Quick Actions Grid
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Text("QUICK ACTIONS", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.deviceController.openCameraApp() },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.weight(1f).testTag("ctrl_open_camera")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Camera", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { viewModel.deviceController.openSystemSettings() },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.weight(1f).testTag("ctrl_open_settings")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Settings", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showAlarmDialog = true },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.weight(1f).testTag("ctrl_set_alarm")
                    ) {
                        Icon(Icons.Default.Alarm, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Alarm", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { showTimerDialog = true },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.weight(1f).testTag("ctrl_set_timer")
                    ) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Timer", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showCallDialog = true },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.weight(1f).testTag("ctrl_call")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Call", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { showSmsDialog = true },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.weight(1f).testTag("ctrl_sms")
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SMS", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showWebDialog = true },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.weight(1f).testTag("ctrl_web")
                    ) {
                        Icon(Icons.Default.Public, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Web", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.deviceController.shareText("Sent from Jarvis AI — my Android personal assistant.")
                        },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.weight(1f).testTag("ctrl_share")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Lock & Unlock Security Card (DevicePolicyManager)
            HudCard(modifier = Modifier.fillMaxWidth(), borderColor = StatusCrimson.copy(alpha = 0.55f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = StatusCrimson)
                    Text("PHONE LOCK & UNLOCK", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Uses Android DevicePolicyManager for authorized screen locking (\"Hey Jarvis, lock my phone\"). To unlock, always use your device's secure PIN, password, or biometrics—Jarvis never collects credentials or bypasses Android lock security.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isAdmin) {
                        Button(
                            onClick = {
                                adminLauncher.launch(viewModel.deviceController.buildDeviceAdminRequestIntent())
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusAmber, contentColor = VoidBlack),
                            modifier = Modifier.weight(1f).testTag("enable_device_admin_button")
                        ) {
                            Text("Enable Screen Lock Admin", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.lockPhone() },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusCrimson, contentColor = TextPrimary),
                            modifier = Modifier.weight(1f).testTag("lock_phone_now_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lock Phone Now", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Notifications Panel
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = NeonCyan)
                    Text("NOTIFICATIONS", style = MaterialTheme.typography.labelLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.deviceController.showNotification("Jarvis AI Ready", "All systems nominal.")
                        }
                    }) {
                        Text("Send Alert", color = NeonCyan)
                    }
                }
                if (!notifListenerEnabled) {
                    Text(
                        "Notification reading is optional and turned off. Grant Notification Access in Android Settings only if you want Jarvis to summarize recent notifications.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.deviceController.openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("open_notif_listener_settings")
                    ) {
                        Text("Enable Notification Access", color = NeonCyan)
                    }
                } else if (notifications.isEmpty()) {
                    Text("No active notifications right now.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        notifications.take(5).forEach { n ->
                            Text("• ${n.title}: ${n.text}", style = MaterialTheme.typography.bodySmall, color = TextPrimary, maxLines = 2)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showAlarmDialog) {
        var hourText by remember { mutableStateOf("07") }
        var minText by remember { mutableStateOf("00") }
        AlertDialog(
            onDismissRequest = { showAlarmDialog = false },
            containerColor = PanelNavy,
            title = { Text("Set Alarm", color = NeonCyan) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = hourText, onValueChange = { hourText = it.take(2) }, label = { Text("Hour (0-23)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minText, onValueChange = { minText = it.take(2) }, label = { Text("Min (0-59)") }, modifier = Modifier.weight(1f))
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deviceController.setAlarm(hourText.toIntOrNull() ?: 7, minText.toIntOrNull() ?: 0)
                    showAlarmDialog = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { showAlarmDialog = false }) { Text("Cancel") } }
        )
    }

    if (showTimerDialog) {
        var secondsText by remember { mutableStateOf("60") }
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            containerColor = PanelNavy,
            title = { Text("Set Timer", color = NeonCyan) },
            text = {
                OutlinedTextField(value = secondsText, onValueChange = { secondsText = it.filter(Char::isDigit).take(5) }, label = { Text("Seconds") })
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deviceController.setTimer(secondsText.toIntOrNull() ?: 60)
                    showTimerDialog = false
                }) { Text("Start") }
            },
            dismissButton = { TextButton(onClick = { showTimerDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCallDialog) {
        var number by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCallDialog = false },
            containerColor = PanelNavy,
            title = { Text("Dial Phone Number", color = NeonCyan) },
            text = { OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Phone number") }) },
            confirmButton = {
                Button(onClick = {
                    showCallDialog = false
                    viewModel.requestCallConfirmation(number)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showCallDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSmsDialog) {
        var number by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSmsDialog = false },
            containerColor = PanelNavy,
            title = { Text("Compose SMS", color = NeonCyan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Phone number") })
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    showSmsDialog = false
                    viewModel.requestSmsConfirmation(number, body)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showSmsDialog = false }) { Text("Cancel") } }
        )
    }

    if (showWebDialog) {
        var query by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showWebDialog = false },
            containerColor = PanelNavy,
            title = { Text("Open Website or Search", color = NeonCyan) },
            text = { OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("URL or search term") }) },
            confirmButton = {
                Button(onClick = {
                    val trimmed = query.trim()
                    if (trimmed.contains(".") && !trimmed.contains(" ")) {
                        viewModel.deviceController.openWebsite(trimmed)
                    } else if (trimmed.isNotEmpty()) {
                        viewModel.deviceController.webSearch(trimmed)
                    }
                    showWebDialog = false
                }) { Text("Open") }
            },
            dismissButton = { TextButton(onClick = { showWebDialog = false }) { Text("Cancel") } }
        )
    }
}
