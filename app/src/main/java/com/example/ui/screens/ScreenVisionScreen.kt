package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.ImageDecoder
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.system.JarvisAccessibilityService
import com.example.system.ScreenCaptureService
import com.example.ui.JarvisViewModel
import com.example.ui.components.HudCard
import com.example.ui.components.HudErrorCard
import com.example.ui.components.HudStatusPill
import com.example.ui.components.HudTopBar
import com.example.ui.components.OfflineBanner
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun ScreenVisionScreen(viewModel: JarvisViewModel) {
    BackHandler { viewModel.navigateBack() }

    val context = LocalContext.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val analysisState by viewModel.screenAnalysisState.collectAsStateWithLifecycle()
    val capturedBitmap by ScreenCaptureService.capturedBitmap.collectAsStateWithLifecycle()
    val captureError by ScreenCaptureService.captureError.collectAsStateWithLifecycle()
    val accessibilityConnected by JarvisAccessibilityService.isConnected.collectAsStateWithLifecycle()

    var question by remember {
        mutableStateOf("Read all visible text on this screen, explain what the buttons and icons do, and answer what action I should take next.")
    }
    var localPickerBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    val activeBitmap = localPickerBitmap ?: capturedBitmap

    LaunchedEffect(capturedBitmap) {
        capturedBitmap?.let { bmp ->
            localPickerBitmap = null
            viewModel.analyzeScreenBitmap(bmp, question)
        }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenCaptureService.clearCaptureError()
            val svcIntent = Intent(context, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, svcIntent)
            } else {
                context.startService(svcIntent)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                localPickerBitmap = bmp
                viewModel.analyzeScreenBitmap(bmp, question)
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .navigationBarsPadding()
    ) {
        HudTopBar(
            title = "SCREEN VISION",
            subtitle = "MEDIAPROJECTION + ACCESSIBILITY",
            onBack = { viewModel.navigateBack() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!telemetry.isOnline) OfflineBanner()

            HudStatusPill(
                icon = Icons.Default.Accessibility,
                label = if (accessibilityConnected) "ACCESSIBILITY: ACTIVE" else "ACCESSIBILITY: OFF",
                accent = if (accessibilityConnected) StatusEmerald else StatusAmber
            )

            // Preview area
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                shape = RoundedCornerShape(18.dp),
                color = PanelNavy,
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (activeBitmap != null) {
                        Image(
                            bitmap = activeBitmap.asImageBitmap(),
                            contentDescription = "Captured screen preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(Icons.Default.Screenshot, contentDescription = null, tint = NeonCyan.copy(alpha = 0.7f), modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Screen capture runs strictly once after you approve Android's MediaProjection consent dialog. Nothing is recorded silently.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Actions
            Button(
                onClick = {
                    val mgr = context.getSystemService(MediaProjectionManager::class.java)
                    mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("screen_capture_button")
            ) {
                Icon(Icons.Default.Screenshot, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Capture Screen with Consent", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                border = BorderStroke(1.dp, ElectricBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("screen_pick_screenshot_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Analyze Saved Screenshot", color = ElectricBlue, style = MaterialTheme.typography.labelMedium)
            }

            // Prompt chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Read Text" to "Extract and organize all readable text on this screen.",
                    "Explain Buttons" to "Explain every visible icon, button, and tab on this UI.",
                    "Settings Guide" to "Give step-by-step guidance for changing settings on this screen.",
                    "Summarize (Hinglish)" to "Is screen ka summary simple Hinglish mein samjhao."
                ).forEach { (label, p) ->
                    AssistChip(
                        onClick = {
                            question = p
                            activeBitmap?.let { viewModel.analyzeScreenBitmap(it, p) }
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = PanelNavy, labelColor = NeonCyan),
                        border = BorderStroke(1.dp, HudBorder)
                    )
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("Ask about this screen", color = TextSecondary) },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = HudBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("screen_question_input")
            )

            if (captureError != null) {
                HudErrorCard(message = captureError!!)
            }

            when (val state = analysisState) {
                is UiState.Loading -> {
                    HudCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeonCyan, strokeWidth = 2.dp)
                            Text("Analyzing screen layout...", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)
                        }
                    }
                }
                is UiState.Success -> {
                    HudCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonCyan) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("SCREEN EXPLANATION", style = MaterialTheme.typography.labelSmall, color = NeonCyan, modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.voiceManager.speak(state.data) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak explanation", tint = NeonCyan)
                            }
                        }
                        Text(state.data, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
                is UiState.Error -> {
                    HudErrorCard(
                        message = state.message,
                        onRetry = activeBitmap?.let { bmp -> { viewModel.analyzeScreenBitmap(bmp, question) } }
                    )
                }
                else -> {}
            }

            // Accessibility Quick Interactions
            HudCard(modifier = Modifier.fillMaxWidth()) {
                Text("ACCESSIBILITY ACTIONS", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                Spacer(Modifier.height(6.dp))
                if (!accessibilityConnected) {
                    Text(
                        "Enable Jarvis Accessibility Service in Android Settings to allow optional screen-text reading and Back / Home / Notifications shortcuts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.deviceController.openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                        border = BorderStroke(1.dp, ElectricBlue),
                        modifier = Modifier.testTag("open_accessibility_settings_button")
                    ) {
                        Text("Open Accessibility Settings", color = ElectricBlue)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = { JarvisAccessibilityService.performBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "System Back", tint = NeonCyan)
                        }
                        IconButton(onClick = { JarvisAccessibilityService.performHome() }) {
                            Icon(Icons.Default.Home, contentDescription = "System Home", tint = NeonCyan)
                        }
                        IconButton(onClick = { JarvisAccessibilityService.performRecents() }) {
                            Icon(Icons.Default.ViewCarousel, contentDescription = "System Recents", tint = NeonCyan)
                        }
                        IconButton(onClick = { JarvisAccessibilityService.performNotifications() }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Open Notifications", tint = NeonCyan)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
