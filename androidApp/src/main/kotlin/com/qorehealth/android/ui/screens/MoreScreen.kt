package com.qorehealth.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.qorehealth.android.data.DataExportHelper
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.ExpressiveGroupRow
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.SectionHeader
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.ThemeMode
import com.qorehealth.core.domain.model.UserGoals
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    state: QoreUiState,
    onNavigateHeart: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleBackgroundSync: (Boolean) -> Unit,
    onUpdateGoals: (UserGoals) -> Unit,
    onExportJson: suspend () -> String,
    onExportCsv: suspend () -> String,
    onDeleteAllData: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showGoalsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text("More", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                Text("Qore Health · Track. Understand. Improve.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }
        }

        // Heart Health Spotlight Card
        item {
            QoreCard(
                containerColor = colors.cardTintedRose,
                shape = ExpressiveShapes.HeroTopCard,
                contentPadding = 18.dp,
                onClick = onNavigateHeart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = colors.heartAccent, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Heart Health", style = MaterialTheme.typography.titleLarge, color = colors.onCardRose)
                        Text("HR trends, resting HR, HRV, SpO₂ & stress", style = MaterialTheme.typography.bodyMedium, color = colors.onCardRose.copy(alpha = 0.78f))
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onCardRose)
                }
            }
        }

        // Preferences Connected Expressive Group
        item { SectionHeader(title = "Preferences") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Science,
                    title = "Demo Preview Mode",
                    subtitle = "Shows labeled sample fixtures only",
                    index = 0,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedAmber,
                    iconTint = colors.cautionAmber,
                    trailingContent = {
                        Switch(checked = state.demoModeEnabled, onCheckedChange = onToggleDemoMode)
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Sync,
                    title = "Background Sync",
                    subtitle = "Activates once PFB94 protocol is verified",
                    index = 1,
                    totalCount = 4,
                    trailingContent = {
                        Switch(checked = state.backgroundSyncEnabled, onCheckedChange = onToggleBackgroundSync)
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.DarkMode,
                    title = "Appearance",
                    subtitle = null,
                    index = 2,
                    totalCount = 4,
                    trailingContent = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = state.themeMode == mode
                                val text = mode.name.lowercase().replaceFirstChar { it.uppercase() }
                                Surface(
                                    shape = ExpressiveShapes.Pill,
                                    color = if (selected) colors.accentPrimary else colors.surfaceContainer,
                                    modifier = Modifier
                                        .clip(ExpressiveShapes.Pill)
                                        .clickable { onSelectTheme(mode) }
                                ) {
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) colors.onAccentPrimary else colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Flag,
                    title = "Daily Goals",
                    subtitle = "${state.goals.dailySteps} steps · ${state.goals.dailySleepMinutes / 60}h sleep",
                    index = 3,
                    totalCount = 4,
                    onClick = { showGoalsSheet = true }
                )
            }
        }

        // Data & Privacy Connected Expressive Group
        item { SectionHeader(title = "Data & Privacy") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveGroupRow(
                    icon = Icons.Rounded.HealthAndSafety,
                    title = "Health Connect",
                    subtitle = state.healthConnectAvailability.name.lowercase().replace('_', ' '),
                    index = 0,
                    totalCount = 5,
                    iconBgColor = colors.cardTintedMint,
                    iconTint = colors.positiveGreen
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Download,
                    title = "Export Data (JSON)",
                    subtitle = "${state.recordCount} local record(s)",
                    index = 1,
                    totalCount = 5,
                    onClick = {
                        scope.launch {
                            DataExportHelper.shareTextFile(
                                context = context,
                                fileName = "qore_health_export.json",
                                mimeType = "application/json",
                                content = onExportJson(),
                                chooserTitle = "Export Qore Health JSON"
                            )
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Download,
                    title = "Export Data (CSV)",
                    subtitle = "Spreadsheet-friendly summary",
                    index = 2,
                    totalCount = 5,
                    onClick = {
                        scope.launch {
                            DataExportHelper.shareTextFile(
                                context = context,
                                fileName = "qore_health_export.csv",
                                mimeType = "text/csv",
                                content = onExportCsv(),
                                chooserTitle = "Export Qore Health CSV"
                            )
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "Privacy Commitment",
                    subtitle = "No account · no cloud · no analytics",
                    index = 3,
                    totalCount = 5,
                    onClick = { showPrivacySheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Delete All Local Data",
                    subtitle = "Permanently clears SQLDelight database",
                    index = 4,
                    totalCount = 5,
                    iconBgColor = colors.cardTintedRose,
                    iconTint = colors.heartAccent,
                    titleColor = colors.heartAccent,
                    onClick = { showDeleteConfirm = true }
                )
            }
        }

        item {
            Text(
                text = "Qore Health v0.1.0-alpha · Material 3 Expressive · Open Source",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
    }

    if (showGoalsSheet) {
        var name by remember { mutableStateOf(state.goals.userName) }
        var steps by remember { mutableStateOf(state.goals.dailySteps.toString()) }
        var sleepHrs by remember { mutableStateOf((state.goals.dailySleepMinutes / 60).toString()) }
        ModalBottomSheet(
            onDismissRequest = { showGoalsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Update Daily Goals", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = steps,
                    onValueChange = { steps = it.filter(Char::isDigit) },
                    label = { Text("Daily Step Goal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sleepHrs,
                    onValueChange = { sleepHrs = it.filter(Char::isDigit) },
                    label = { Text("Sleep Goal (hours)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onUpdateGoals(
                            state.goals.copy(
                                userName = name.ifBlank { "Friend" },
                                dailySteps = steps.toIntOrNull()?.coerceIn(1_000, 100_000) ?: state.goals.dailySteps,
                                dailySleepMinutes = (sleepHrs.toIntOrNull()?.coerceIn(4, 14) ?: 8) * 60
                            )
                        )
                        showGoalsSheet = false
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = ExpressiveShapes.Pill
                ) { Text("Save Goals", style = MaterialTheme.typography.labelLarge) }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showPrivacySheet) {
        ModalBottomSheet(
            onDismissRequest = { showPrivacySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Privacy First", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                Text("• No account or sign-in required.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("• Zero mandatory cloud servers or analytics.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("• Android cloud backup is disabled for the local database.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("• Export anytime in CSV or JSON, or wipe everything with one tap.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showPrivacySheet = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveShapes.Pill
                ) { Text("Close") }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all health data?") },
            text = { Text("This permanently deletes all local activity, heart rate, sleep, workout, and sync records from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllData()
                        showDeleteConfirm = false
                    },
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.heartAccent)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
