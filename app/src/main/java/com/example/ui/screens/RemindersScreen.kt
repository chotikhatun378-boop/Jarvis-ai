package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ReminderCategory
import com.example.data.ReminderPriority
import com.example.data.UiState
import com.example.ui.JarvisViewModel
import com.example.ui.components.HudErrorCard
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
fun RemindersScreen(viewModel: JarvisViewModel) {
    BackHandler { viewModel.navigateBack() }

    val state by viewModel.remindersState.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var filterCategory by remember { mutableStateOf<ReminderCategory?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = VoidBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = NeonCyan,
                contentColor = VoidBlack,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("add_reminder_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add reminder or task")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .background(VoidBlack)
        ) {
            HudTopBar(
                title = "SMART REMINDERS",
                subtitle = "SYNCED TASKS & ALERTS",
                onBack = { viewModel.navigateBack() }
            )

            if (banner != null) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    StatusToastBanner(message = banner!!, onDismiss = { viewModel.clearBanner() })
                }
            }

            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(null to "All", ReminderCategory.REMINDER to "Reminders", ReminderCategory.TASK to "Tasks").forEach { (cat, label) ->
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { filterCategory = cat },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                            selectedLabelColor = NeonCyan,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            when (val s = state) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonCyan)
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.padding(16.dp)) { HudErrorCard(message = s.message) }
                }
                is UiState.Success -> {
                    val items = remember(s.data, filterCategory) {
                        if (filterCategory == null) s.data
                        else s.data.filter { it.safeCategory == filterCategory }
                    }
                    if (items.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("No items yet. Tap + or ask Jarvis to add one.", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(items, key = { it.id }) { item ->
                                val prioColor = when (item.safePriority) {
                                    ReminderPriority.HIGH -> StatusCrimson
                                    ReminderPriority.MEDIUM -> StatusAmber
                                    ReminderPriority.LOW -> StatusEmerald
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = PanelNavy.copy(alpha = 0.9f),
                                    border = BorderStroke(1.dp, if (item.completed) HudBorder else prioColor.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { viewModel.toggleReminder(item) }) {
                                            Icon(
                                                imageVector = if (item.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = "Toggle completed",
                                                tint = if (item.completed) StatusEmerald else NeonCyan
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (item.completed) TextSecondary else TextPrimary,
                                                textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            if (!item.note.isNullOrBlank()) {
                                                Text(item.note, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(item.safeCategory.name, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                                                Text(item.safePriority.name, style = MaterialTheme.typography.labelSmall, color = prioColor)
                                                if (!item.dueLabel.isNullOrBlank()) {
                                                    Text(item.dueLabel, style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                                }
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteReminder(item) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = TextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {}
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var due by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(ReminderCategory.REMINDER) }
        var priority by remember { mutableStateOf(ReminderPriority.MEDIUM) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = PanelNavy,
            title = { Text("New Reminder / Task", color = NeonCyan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it.take(200) }, label = { Text("Title") })
                    OutlinedTextField(value = note, onValueChange = { note = it.take(500) }, label = { Text("Details (optional)") })
                    OutlinedTextField(value = due, onValueChange = { due = it.take(80) }, label = { Text("Due label (e.g. Today 7 PM)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReminderCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReminderPriority.entries.forEach { pr ->
                            FilterChip(
                                selected = priority == pr,
                                onClick = { priority = pr },
                                label = { Text(pr.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.addReminder(title, note, due, priority, category)
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_reminder_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
