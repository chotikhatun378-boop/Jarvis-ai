package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatMessage
import com.example.data.UiState
import com.example.ui.JarvisViewModel
import com.example.ui.components.HudErrorCard
import com.example.ui.components.HudTopBar
import com.example.ui.components.OfflineBanner
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun ChatScreen(viewModel: JarvisViewModel) {
    BackHandler { viewModel.navigateBack() }

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val localMessages by viewModel.localMessages.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingChatText.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val displayedMessages = remember(messagesState, localMessages, prefs.historyConsent) {
        if (prefs.historyConsent) {
            (messagesState as? UiState.Success)?.data ?: emptyList()
        } else {
            localMessages
        }
    }

    LaunchedEffect(displayedMessages.size, streamingText.length) {
        if (displayedMessages.isNotEmpty() || streamingText.isNotEmpty()) {
            listState.animateScrollToItem((displayedMessages.size + if (streamingText.isNotEmpty()) 1 else 0 - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .navigationBarsPadding()
            .imePadding()
    ) {
        HudTopBar(
            title = "AI CHAT",
            subtitle = if (prefs.historyConsent) "GEMINI • HISTORY SAVED" else "GEMINI • SESSION ONLY",
            onBack = { viewModel.navigateBack() },
            trailing = {
                IconButton(
                    onClick = { viewModel.clearChatHistory() },
                    modifier = Modifier.testTag("clear_chat_button")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear history", tint = TextSecondary)
                }
            }
        )

        if (!telemetry.isOnline) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                OfflineBanner()
            }
        }

        // Quick Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf(
                "Explain quantum physics simply",
                "Solve: 2x + 7 = 19",
                "Kotlin coroutine example",
                "Translate 'Hello friend' to Hindi",
                "Summarize productivity tips"
            )
            chips.forEach { prompt ->
                AssistChip(
                    onClick = { viewModel.sendChatMessage(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = PanelNavy,
                        labelColor = NeonCyan
                    ),
                    border = BorderStroke(1.dp, HudBorder)
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messagesState is UiState.Error && prefs.historyConsent) {
                item {
                    HudErrorCard(message = (messagesState as UiState.Error).message)
                }
            }
            if (displayedMessages.isEmpty() && streamingText.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.SmartToy,
                            contentDescription = null,
                            tint = NeonCyan.copy(alpha = 0.7f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Jarvis Neural Core Ready",
                            style = MaterialTheme.typography.titleLarge,
                            color = NeonCyan
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Ask in English, Hindi, or Hinglish for coding help, math steps, translations, writing drafts, or summaries.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            items(displayedMessages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                ChatBubble(
                    message = msg,
                    onSpeak = { viewModel.voiceManager.speak(msg.text) },
                    onCopy = { clipboard.setText(AnnotatedString(msg.text)) },
                    onShare = { viewModel.deviceController.shareText(msg.text) }
                )
            }

            if (streamingText.isNotEmpty()) {
                item {
                    ChatBubble(
                        message = ChatMessage(role = "model", text = streamingText, source = "chat"),
                        onSpeak = {},
                        onCopy = {},
                        onShare = {}
                    )
                }
            } else if (chatState is UiState.Loading) {
                item {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NeonCyan, strokeWidth = 2.dp)
                        Text("Thinking...", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                    }
                }
            }

            if (chatState is UiState.Error) {
                item {
                    HudErrorCard(
                        message = (chatState as UiState.Error).message,
                        onRetry = displayedMessages.lastOrNull { it.role == "user" }?.let { last ->
                            { viewModel.sendChatMessage(last.text) }
                        }
                    )
                }
            }
        }

        // Input Composer
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = PanelNavy.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, HudBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Message Jarvis (EN / HI / Hinglish)...", color = TextSecondary) },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = HudBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = VoidBlack,
                        unfocusedContainerColor = VoidBlack
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (input.isNotBlank()) {
                                viewModel.sendChatMessage(input)
                                input = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NeonCyan
                ) {
                    IconButton(
                        onClick = {
                            if (input.isNotBlank()) {
                                viewModel.sendChatMessage(input)
                                input = ""
                            }
                        },
                        enabled = chatState !is UiState.Loading,
                        modifier = Modifier.testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = VoidBlack)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) ElectricBlue.copy(alpha = 0.25f) else PanelElevated,
            border = BorderStroke(1.dp, if (isUser) NeonCyan.copy(alpha = 0.55f) else HudBorder)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = if (isUser) "YOU • ${message.source.uppercase()}" else "JARVIS",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) NeonCyan else ElectricBlue
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                if (!isUser) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.Start) {
                        IconButton(onClick = onSpeak) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak reply", tint = NeonCyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onCopy) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy reply", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onShare) {
                            Icon(Icons.Default.Share, contentDescription = "Share reply", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
