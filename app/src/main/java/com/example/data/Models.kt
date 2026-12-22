package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val source: String = "chat",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class ReminderPriority {
    LOW, MEDIUM, HIGH;

    companion object {
        fun fromRaw(raw: String?): ReminderPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class ReminderCategory {
    REMINDER, TASK;

    companion object {
        fun fromRaw(raw: String?): ReminderCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: REMINDER
    }
}

@Keep
@IgnoreExtraProperties
data class ReminderItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val note: String? = null,
    val dueLabel: String? = null,
    val priority: String = ReminderPriority.MEDIUM.name,
    val completed: Boolean = false,
    val category: String = ReminderCategory.REMINDER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val safePriority: ReminderPriority get() = ReminderPriority.fromRaw(priority)
    val safeCategory: ReminderCategory get() = ReminderCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class MemoryFact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fact: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class JarvisScreen {
    DASHBOARD,
    VOICE,
    CHAT,
    CAMERA_VISION,
    SCREEN_VISION,
    PHONE_CONTROL,
    APPS,
    REMINDERS,
    SETTINGS
}

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

data class DeviceTelemetry(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val networkType: String = "Offline",
    val isOnline: Boolean = false,
    val mediaVolume: Int = 0,
    val maxMediaVolume: Int = 15,
    val flashlightOn: Boolean = false
)

data class PendingPhoneAction(
    val type: ActionConfirmType,
    val target: String,
    val body: String = ""
)

enum class ActionConfirmType {
    CALL, SMS
}

data class InterpretedCommand(
    val action: String,
    val target: String,
    val value: String,
    val reply: String
)
