package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.JarvisAiService
import com.example.core.JarvisPreferences
import com.example.core.JarvisVoiceManager
import com.example.core.PreferencesManager
import com.example.data.ActionConfirmType
import com.example.data.ChatMessage
import com.example.data.DeviceTelemetry
import com.example.data.InstalledAppInfo
import com.example.data.JarvisRepository
import com.example.data.JarvisScreen
import com.example.data.MemoryFact
import com.example.data.PendingPhoneAction
import com.example.data.ReminderCategory
import com.example.data.ReminderItem
import com.example.data.ReminderPriority
import com.example.data.UiState
import com.example.system.DeviceController
import com.example.system.JarvisAccessibilityService
import com.example.system.JarvisVoiceForegroundService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "JarvisViewModel"

class JarvisViewModel(
    private val appContext: Context,
    private val repository: JarvisRepository,
    private val aiService: JarvisAiService,
    private val preferencesManager: PreferencesManager,
    val voiceManager: JarvisVoiceManager,
    val deviceController: DeviceController
) : ViewModel() {

    private val _currentScreen = MutableStateFlow(JarvisScreen.DASHBOARD)
    val currentScreen: StateFlow<JarvisScreen> = _currentScreen.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _telemetry = MutableStateFlow(deviceController.readTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _streamingChatText = MutableStateFlow("")
    val streamingChatText: StateFlow<String> = _streamingChatText.asStateFlow()

    private val _chatState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val chatState: StateFlow<UiState<String>> = _chatState.asStateFlow()

    private val _voiceReplyState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val voiceReplyState: StateFlow<UiState<String>> = _voiceReplyState.asStateFlow()

    private val _lastVoiceTranscript = MutableStateFlow("")
    val lastVoiceTranscript: StateFlow<String> = _lastVoiceTranscript.asStateFlow()

    private val _cameraAnalysisState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val cameraAnalysisState: StateFlow<UiState<String>> = _cameraAnalysisState.asStateFlow()

    private val _screenAnalysisState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val screenAnalysisState: StateFlow<UiState<String>> = _screenAnalysisState.asStateFlow()

    private val _pendingPhoneAction = MutableStateFlow<PendingPhoneAction?>(null)
    val pendingPhoneAction: StateFlow<PendingPhoneAction?> = _pendingPhoneAction.asStateFlow()

    private val _localChatFallback = MutableStateFlow<List<ChatMessage>>(emptyList())

    val preferences: StateFlow<JarvisPreferences> = preferencesManager.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = JarvisPreferences()
        )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = repository.observeMessages()
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load conversation history."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val remindersState: StateFlow<UiState<List<ReminderItem>>> = repository.observeReminders()
        .map<List<ReminderItem>, UiState<List<ReminderItem>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load reminders."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val memoriesState: StateFlow<UiState<List<MemoryFact>>> = repository.observeMemories()
        .map<List<MemoryFact>, UiState<List<MemoryFact>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load memories."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val localMessages: StateFlow<List<ChatMessage>> = _localChatFallback.asStateFlow()

    init {
        refreshTelemetry()
        loadInstalledApps()
        viewModelScope.launch {
            preferencesManager.preferencesFlow.collect { prefs ->
                voiceManager.updateVoiceSettings(
                    speed = prefs.voiceSpeed,
                    pitch = prefs.voicePitch,
                    languageTag = prefs.languageTag,
                    preferredVoice = prefs.preferredVoiceName
                )
            }
        }
    }

    fun navigate(screen: JarvisScreen) {
        _currentScreen.value = screen
        if (screen == JarvisScreen.PHONE_CONTROL || screen == JarvisScreen.DASHBOARD) {
            refreshTelemetry()
        }
        if (screen == JarvisScreen.APPS) {
            loadInstalledApps()
        }
    }

    fun navigateBack() {
        if (_currentScreen.value != JarvisScreen.DASHBOARD) {
            voiceManager.stopListening()
            _currentScreen.value = JarvisScreen.DASHBOARD
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun dismissPendingPhoneAction() {
        _pendingPhoneAction.value = null
    }

    fun confirmPendingPhoneAction() {
        val action = _pendingPhoneAction.value ?: return
        _pendingPhoneAction.value = null
        val result = when (action.type) {
            ActionConfirmType.CALL -> deviceController.openDialer(action.target)
            ActionConfirmType.SMS -> deviceController.composeSms(action.target, action.body)
        }
        result.onFailure { _statusBanner.value = it.localizedMessage ?: "Action failed." }
    }

    fun requestCallConfirmation(number: String) {
        _pendingPhoneAction.value = PendingPhoneAction(ActionConfirmType.CALL, number.trim())
    }

    fun requestSmsConfirmation(number: String, body: String) {
        _pendingPhoneAction.value = PendingPhoneAction(ActionConfirmType.SMS, number.trim(), body.trim())
    }

    fun refreshTelemetry() {
        _telemetry.value = deviceController.readTelemetry()
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                deviceController.getInstalledLaunchableApps()
            }
            _installedApps.value = apps
        }
    }

    fun toggleFlashlight(enabled: Boolean) {
        deviceController.setFlashlight(enabled)
            .onSuccess {
                refreshTelemetry()
                _statusBanner.value = if (enabled) "Flashlight turned ON." else "Flashlight turned OFF."
            }
            .onFailure {
                _statusBanner.value = it.localizedMessage ?: "Flashlight unavailable."
            }
    }

    fun setMediaVolume(value: Int) {
        deviceController.setMediaVolume(value)
        refreshTelemetry()
    }

    fun lockPhone() {
        deviceController.lockScreenNow()
            .onSuccess { _statusBanner.value = "Device screen locked." }
            .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to lock device." }
    }

    fun sendChatMessage(rawPrompt: String, source: String = "chat", autoSpeak: Boolean = false) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        refreshTelemetry()
        if (!_telemetry.value.isOnline) {
            _chatState.value = UiState.Error("You are offline. Connect to Wi-Fi or mobile data to reach Gemini AI.")
            return
        }

        val prefs = preferences.value
        val existingHistory = when (val state = messagesState.value) {
            is UiState.Success -> if (prefs.historyConsent) state.data else _localChatFallback.value
            else -> _localChatFallback.value
        }
        val memories = when (val m = memoriesState.value) {
            is UiState.Success -> if (prefs.memoryConsent) m.data else emptyList()
            else -> emptyList()
        }

        viewModelScope.launch {
            _chatState.value = UiState.Loading
            _streamingChatText.value = ""
            if (prefs.historyConsent) {
                repository.saveMessage(role = "user", text = prompt, source = source)
            } else {
                _localChatFallback.value = _localChatFallback.value + ChatMessage(
                    id = "local_u_${System.currentTimeMillis()}",
                    role = "user",
                    text = prompt,
                    source = source
                )
            }
            try {
                val reply = aiService.streamChat(
                    userMessage = prompt,
                    history = existingHistory,
                    memories = memories,
                    languageTag = prefs.languageTag,
                    onChunk = { partial ->
                        _streamingChatText.value = partial
                    }
                )
                if (reply.isBlank()) {
                    _chatState.value = UiState.Error("Gemini returned an empty response. Please retry.")
                } else {
                    if (prefs.historyConsent) {
                        repository.saveMessage(role = "model", text = reply, source = source)
                    } else {
                        _localChatFallback.value = _localChatFallback.value + ChatMessage(
                            id = "local_m_${System.currentTimeMillis()}",
                            role = "model",
                            text = reply,
                            source = source
                        )
                    }
                    _streamingChatText.value = ""
                    _chatState.value = UiState.Success(reply)
                    if (autoSpeak && prefs.autoSpeak) {
                        voiceManager.speak(reply)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatState.value = UiState.Error("Response timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatState.value = UiState.Error(e.localizedMessage ?: "Failed to get response from Gemini AI.")
            }
        }
    }

    fun startVoiceCommandSession() {
        voiceManager.startListening(
            languageTag = preferences.value.languageTag,
            onFinalResult = { utterance ->
                _lastVoiceTranscript.value = utterance
                processVoiceOrQuickCommand(utterance)
            },
            onError = { err ->
                _voiceReplyState.value = UiState.Error(err)
            }
        )
    }

    fun processVoiceOrQuickCommand(utterance: String) {
        val text = utterance.trim()
        if (text.isEmpty()) return
        _lastVoiceTranscript.value = text
        refreshTelemetry()
        if (!_telemetry.value.isOnline) {
            val offlineMsg = "You are offline. Basic phone controls still work, but Gemini AI requires internet."
            _voiceReplyState.value = UiState.Error(offlineMsg)
            if (preferences.value.autoSpeak) voiceManager.speak(offlineMsg)
            return
        }

        viewModelScope.launch {
            _voiceReplyState.value = UiState.Loading
            if (preferences.value.historyConsent) {
                repository.saveMessage(role = "user", text = text, source = "voice")
            }
            try {
                val cmd = aiService.interpretCommand(text)
                val executionNote = executeInterpretedAction(cmd.action, cmd.target, cmd.value)
                val finalReply = buildString {
                    if (cmd.reply.isNotBlank()) append(cmd.reply)
                    if (executionNote.isNotBlank()) {
                        if (isNotEmpty()) append("\n\n")
                        append(executionNote)
                    }
                }.ifBlank { "Done." }

                if (preferences.value.historyConsent) {
                    repository.saveMessage(role = "model", text = finalReply, source = "voice")
                }
                _voiceReplyState.value = UiState.Success(finalReply)
                if (preferences.value.autoSpeak) {
                    voiceManager.speak(finalReply)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Command interpretation timed out", e)
                _voiceReplyState.value = UiState.Error("Voice command timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice command failed", e)
                _voiceReplyState.value = UiState.Error(e.localizedMessage ?: "Command failed.")
            }
        }
    }

    private suspend fun executeInterpretedAction(action: String, target: String, value: String): String {
        return when (action) {
            "FLASHLIGHT_ON" -> deviceController.setFlashlight(true)
                .fold({ refreshTelemetry(); "Action: Flashlight ON" }, { "Flashlight error: ${it.localizedMessage}" })
            "FLASHLIGHT_OFF" -> deviceController.setFlashlight(false)
                .fold({ refreshTelemetry(); "Action: Flashlight OFF" }, { "Flashlight error: ${it.localizedMessage}" })
            "OPEN_APP" -> deviceController.launchAppByName(target)
                .fold({ "Action: Opened $it" }, { it.localizedMessage.orEmpty() })
            "OPEN_CAMERA" -> deviceController.openCameraApp()
                .fold({ "Action: Launched Camera" }, { it.localizedMessage.orEmpty() })
            "OPEN_SETTINGS" -> deviceController.openSystemSettings()
                .fold({ "Action: Opened Settings" }, { it.localizedMessage.orEmpty() })
            "OPEN_URL" -> deviceController.openWebsite(target.ifBlank { value })
                .fold({ "Action: Opened website" }, { it.localizedMessage.orEmpty() })
            "WEB_SEARCH" -> deviceController.webSearch(target.ifBlank { value })
                .fold({ "Action: Searched web for \"${target.ifBlank { value }}\"" }, { it.localizedMessage.orEmpty() })
            "SET_ALARM" -> {
                val parts = value.split(":")
                val hour = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull() ?: 7
                val min = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
                deviceController.setAlarm(hour, min, target.ifBlank { "Jarvis Alarm" })
                    .fold({ "Action: Setting alarm for %02d:%02d".format(hour, min) }, { it.localizedMessage.orEmpty() })
            }
            "SET_TIMER" -> {
                val sec = value.filter { it.isDigit() }.toIntOrNull() ?: 60
                deviceController.setTimer(sec, target.ifBlank { "Jarvis Timer" })
                    .fold({ "Action: Setting timer for ${sec}s" }, { it.localizedMessage.orEmpty() })
            }
            "ADD_REMINDER" -> {
                val title = value.ifBlank { target }
                if (title.isNotBlank()) {
                    repository.addReminder(title = title, category = ReminderCategory.REMINDER)
                        .fold({ "Action: Saved reminder \"$title\"" }, { "Failed to save reminder." })
                } else ""
            }
            "ADD_TASK" -> {
                val title = value.ifBlank { target }
                if (title.isNotBlank()) {
                    repository.addReminder(title = title, category = ReminderCategory.TASK)
                        .fold({ "Action: Added task \"$title\"" }, { "Failed to save task." })
                } else ""
            }
            "LOCK_PHONE" -> deviceController.lockScreenNow()
                .fold({ "Action: Screen locked" }, { it.localizedMessage.orEmpty() })
            "BATTERY_STATUS" -> {
                refreshTelemetry()
                val t = _telemetry.value
                "Battery: ${t.batteryPercent}% (${if (t.isCharging) "Charging" else "Discharging"}, ${t.batteryTempC}°C)"
            }
            "NETWORK_STATUS" -> {
                refreshTelemetry()
                "Network: ${_telemetry.value.networkType}"
            }
            "VOLUME_UP" -> {
                val v = deviceController.adjustMediaVolume(2)
                refreshTelemetry()
                "Media volume: $v/${_telemetry.value.maxMediaVolume}"
            }
            "VOLUME_DOWN" -> {
                val v = deviceController.adjustMediaVolume(-2)
                refreshTelemetry()
                "Media volume: $v/${_telemetry.value.maxMediaVolume}"
            }
            "CALL_CONTACT" -> {
                val num = target.ifBlank { value }
                if (num.any { it.isDigit() }) {
                    requestCallConfirmation(num)
                    "Confirmation required before dialing $num."
                } else {
                    "Please provide a phone number to dial."
                }
            }
            "COMPOSE_SMS" -> {
                requestSmsConfirmation(target, value)
                "Confirmation required before opening SMS composer."
            }
            else -> ""
        }
    }

    fun analyzeCameraBitmap(bitmap: Bitmap, question: String) {
        refreshTelemetry()
        if (!_telemetry.value.isOnline) {
            _cameraAnalysisState.value = UiState.Error("Offline — connect to the internet for Camera Vision AI.")
            return
        }
        viewModelScope.launch {
            _cameraAnalysisState.value = UiState.Loading
            try {
                val result = aiService.analyzeImageStream(
                    bitmap = bitmap,
                    promptText = question,
                    modeLabel = "Camera Vision AI (identify objects, surroundings, OCR text, dominant colors, and presence of faces without naming individuals)",
                    onChunk = { partial ->
                        _cameraAnalysisState.value = UiState.Success(partial)
                    }
                )
                if (result.isBlank()) {
                    _cameraAnalysisState.value = UiState.Error("No visual description returned.")
                } else {
                    _cameraAnalysisState.value = UiState.Success(result)
                    if (preferences.value.historyConsent) {
                        repository.saveMessage("user", "[Camera Vision] $question", "camera")
                        repository.saveMessage("model", result, "camera")
                    }
                    if (preferences.value.autoSpeak) {
                        voiceManager.speak(result)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Camera Vision timed out", e)
                _cameraAnalysisState.value = UiState.Error("Vision analysis timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Camera Vision failed", e)
                _cameraAnalysisState.value = UiState.Error(e.localizedMessage ?: "Camera analysis failed.")
            }
        }
    }

    fun analyzeScreenBitmap(bitmap: Bitmap, question: String) {
        refreshTelemetry()
        if (!_telemetry.value.isOnline) {
            _screenAnalysisState.value = UiState.Error("Offline — connect to the internet for Screen Vision AI.")
            return
        }
        val accessibilityText = if (JarvisAccessibilityService.isConnected.value) {
            JarvisAccessibilityService.readCurrentScreenSnapshot()
        } else {
            ""
        }
        viewModelScope.launch {
            _screenAnalysisState.value = UiState.Loading
            try {
                val result = aiService.analyzeImageStream(
                    bitmap = bitmap,
                    promptText = question,
                    modeLabel = "Screen Vision AI (read visible text, explain app UI/buttons/icons, guide settings)",
                    extraContext = accessibilityText,
                    onChunk = { partial ->
                        _screenAnalysisState.value = UiState.Success(partial)
                    }
                )
                if (result.isBlank()) {
                    _screenAnalysisState.value = UiState.Error("No screen analysis returned.")
                } else {
                    _screenAnalysisState.value = UiState.Success(result)
                    if (preferences.value.historyConsent) {
                        repository.saveMessage("user", "[Screen Vision] $question", "screen")
                        repository.saveMessage("model", result, "screen")
                    }
                    if (preferences.value.autoSpeak) {
                        voiceManager.speak(result)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Screen Vision timed out", e)
                _screenAnalysisState.value = UiState.Error("Screen analysis timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Screen Vision failed", e)
                _screenAnalysisState.value = UiState.Error(e.localizedMessage ?: "Screen analysis failed.")
            }
        }
    }

    fun addReminder(
        title: String,
        note: String,
        dueLabel: String,
        priority: ReminderPriority,
        category: ReminderCategory
    ) {
        viewModelScope.launch {
            repository.addReminder(title, note, dueLabel, priority, category)
                .onSuccess { _statusBanner.value = "Saved ${category.name.lowercase()}: $title" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save reminder." }
        }
    }

    fun toggleReminder(item: ReminderItem) {
        viewModelScope.launch {
            repository.toggleReminderCompleted(item.id, !item.completed)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update item." }
        }
    }

    fun deleteReminder(item: ReminderItem) {
        viewModelScope.launch {
            repository.deleteReminder(item.id)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete item." }
        }
    }

    fun addMemory(fact: String) {
        viewModelScope.launch {
            repository.addMemory(fact)
                .onSuccess { _statusBanner.value = "Memory saved." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save memory." }
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            repository.deleteMemory(id)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete memory." }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            _localChatFallback.value = emptyList()
            val ids = (messagesState.value as? UiState.Success)?.data?.map { it.id }.orEmpty()
            if (ids.isNotEmpty()) {
                repository.clearAllMessages(ids)
                    .onSuccess { _statusBanner.value = "Conversation history cleared." }
                    .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to clear history." }
            } else {
                _statusBanner.value = "Conversation history cleared."
            }
        }
    }

    fun updateVoiceSpeed(speed: Float) = viewModelScope.launch { preferencesManager.setVoiceSpeed(speed) }
    fun updateVoicePitch(pitch: Float) = viewModelScope.launch { preferencesManager.setVoicePitch(pitch) }
    fun updateLanguage(tag: String) = viewModelScope.launch { preferencesManager.setLanguageTag(tag) }
    fun updatePreferredVoice(name: String) = viewModelScope.launch { preferencesManager.setPreferredVoice(name) }
    fun updateAutoSpeak(enabled: Boolean) = viewModelScope.launch { preferencesManager.setAutoSpeak(enabled) }
    fun updateHistoryConsent(enabled: Boolean) = viewModelScope.launch { preferencesManager.setHistoryConsent(enabled) }
    fun updateMemoryConsent(enabled: Boolean) = viewModelScope.launch { preferencesManager.setMemoryConsent(enabled) }

    fun setWakeServiceActive(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setWakeServiceEnabled(enabled)
            val intent = Intent(appContext, JarvisVoiceForegroundService::class.java).apply {
                action = if (enabled) JarvisVoiceForegroundService.ACTION_START else JarvisVoiceForegroundService.ACTION_STOP
            }
            try {
                if (enabled) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        ContextCompat.startForegroundService(appContext, intent)
                    } else {
                        appContext.startService(intent)
                    }
                    _statusBanner.value = "Foreground voice service started (visible notification)."
                } else {
                    appContext.startService(intent)
                    _statusBanner.value = "Foreground voice service stopped."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to toggle wake service", e)
                _statusBanner.value = e.localizedMessage ?: "Grant microphone permission first."
            }
        }
    }

    override fun onCleared() {
        voiceManager.release()
        super.onCleared()
    }
}
