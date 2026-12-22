package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideocamOff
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.ui.JarvisViewModel
import com.example.ui.components.HudCard
import com.example.ui.components.HudErrorCard
import com.example.ui.components.HudStatusPill
import com.example.ui.components.HudTopBar
import com.example.ui.components.OfflineBanner
import com.example.ui.theme.HudBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun CameraVisionScreen(viewModel: JarvisViewModel) {
    BackHandler { viewModel.navigateBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val analysisState by viewModel.cameraAnalysisState.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraActive by remember { mutableStateOf(hasCameraPermission) }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var question by remember { mutableStateOf("Describe what you see, identify objects, read any text (OCR), dominant colors, and note if faces are present (without naming anyone).") }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraActive = granted
        if (!granted) cameraError = "Camera permission is required for live Camera Vision."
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
                capturedBitmap = bmp
                cameraActive = false
                viewModel.analyzeCameraBitmap(bmp, question)
            } catch (e: Exception) {
                cameraError = "Unable to load selected image: ${e.localizedMessage}"
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { cameraActive = false }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .navigationBarsPadding()
    ) {
        HudTopBar(
            title = "CAMERA VISION",
            subtitle = if (cameraActive) "LIVE CAMERA ACTIVE" else "GEMINI MULTIMODAL VISION",
            onBack = { viewModel.navigateBack() },
            trailing = {
                if (hasCameraPermission && cameraActive) {
                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        },
                        modifier = Modifier.testTag("camera_switch_button")
                    ) {
                        Icon(Icons.Default.Cameraswitch, contentDescription = "Switch camera", tint = NeonCyan)
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!telemetry.isOnline) OfflineBanner()

            if (cameraActive && hasCameraPermission) {
                HudStatusPill(Icons.Default.CameraAlt, "CAMERA INDICATOR: ON", StatusEmerald)
            }

            // Camera Preview or Captured Photo
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp),
                shape = RoundedCornerShape(18.dp),
                color = PanelNavy,
                border = BorderStroke(1.5.dp, if (cameraActive) StatusEmerald else NeonCyan.copy(alpha = 0.5f))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when {
                        cameraActive && hasCameraPermission -> {
                            AndroidView(
                                factory = { ctx ->
                                    PreviewView(ctx).apply {
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                    }
                                },
                                update = { previewView ->
                                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                    cameraProviderFuture.addListener({
                                        try {
                                            val provider = cameraProviderFuture.get()
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            val selector = CameraSelector.Builder()
                                                .requireLensFacing(lensFacing)
                                                .build()
                                            provider.unbindAll()
                                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                                            cameraError = null
                                        } catch (e: Exception) {
                                            Log.e("CameraVision", "CameraX bind error", e)
                                            cameraError = e.localizedMessage ?: "Camera unavailable on this device."
                                        }
                                    }, ContextCompat.getMainExecutor(context))
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        }
                        capturedBitmap != null -> {
                            Image(
                                bitmap = capturedBitmap!!.asImageBitmap(),
                                contentDescription = "Captured photo for Gemini analysis",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(Icons.Default.VideocamOff, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (hasCameraPermission) "Camera paused. Tap Start Camera or pick a photo." else "Camera permission is requested only when you tap Start Camera.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Camera controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (!hasCameraPermission) {
                            permLauncher.launch(Manifest.permission.CAMERA)
                        } else if (!cameraActive) {
                            cameraActive = true
                        } else {
                            imageCapture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bmp = imageProxyToBitmap(image)
                                        image.close()
                                        if (bmp != null) {
                                            capturedBitmap = bmp
                                            cameraActive = false
                                            viewModel.analyzeCameraBitmap(bmp, question)
                                        } else {
                                            cameraError = "Failed to decode captured frame."
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        cameraError = exception.localizedMessage ?: "Capture failed."
                                    }
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidBlack),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("camera_capture_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (cameraActive) "Capture & Analyze" else "Start Camera", style = MaterialTheme.typography.labelLarge)
                }

                if (cameraActive) {
                    OutlinedButton(
                        onClick = { cameraActive = false },
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.testTag("camera_stop_button")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop camera", tint = TextPrimary)
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("camera_pick_photo_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Analyze Photo from Gallery (Zero Permission)", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
            }

            // Analysis Mode Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val modes = listOf(
                    "Objects" to "Identify all everyday objects visible in this image.",
                    "OCR Text" to "Read and transcribe all visible text accurately.",
                    "Colors" to "List the dominant colors and lighting conditions.",
                    "Face Presence" to "State only whether faces are present and how many. Do not identify anyone.",
                    "Surroundings" to "Describe the surroundings clearly in Hinglish."
                )
                modes.forEach { (label, prompt) ->
                    AssistChip(
                        onClick = {
                            question = prompt
                            capturedBitmap?.let { viewModel.analyzeCameraBitmap(it, prompt) }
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
                label = { Text("Question about image", color = TextSecondary) },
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
                    .testTag("camera_question_input")
            )

            if (cameraError != null) {
                HudErrorCard(message = cameraError!!)
            }

            when (val state = analysisState) {
                is UiState.Loading -> {
                    HudCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeonCyan, strokeWidth = 2.dp)
                            Text("Analyzing image with Gemini Vision...", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)
                        }
                    }
                }
                is UiState.Success -> {
                    HudCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonCyan) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("VISION ANALYSIS", style = MaterialTheme.typography.labelSmall, color = NeonCyan, modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.voiceManager.speak(state.data) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak analysis", tint = NeonCyan)
                            }
                        }
                        Text(state.data, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
                is UiState.Error -> {
                    HudErrorCard(
                        message = state.message,
                        onRetry = capturedBitmap?.let { bmp -> { viewModel.analyzeCameraBitmap(bmp, question) } }
                    )
                }
                else -> {}
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    return try {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}
