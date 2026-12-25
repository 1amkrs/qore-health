package com.qorehealth.android.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.compose.animation.core.animateDpAsState
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.BuildConfig
import com.qorehealth.android.data.AppUpdateState
import com.qorehealth.android.data.DataExportHelper
import com.qorehealth.android.data.HealthConnectAvailability
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.ExpressiveGroupRow
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.expressiveEnter
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.CalorieMode
import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.HealthConnectSyncPrefs
import com.qorehealth.core.domain.model.ReminderPrefs
import com.qorehealth.core.domain.model.ThemeMode
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.protocol.BleConnectionState
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Restaurant
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoreScreen(
    state: QoreUiState,
    weightUnit: WeightUnit = WeightUnit.KG,
    equipmentPlace: EquipmentPlace = EquipmentPlace.ALL,
    nutritionEnabled: Boolean = false,
    bottomContentPadding: Dp = 108.dp,
    onNavigateHeart: () -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSetWeightUnit: (WeightUnit) -> Unit = {},
    onSetEquipmentPlace: (EquipmentPlace) -> Unit = {},
    onToggleNutrition: (Boolean) -> Unit = {},
    onToggleBackgroundSync: (Boolean) -> Unit,
    onUpdateGoals: (UserGoals) -> Unit,
    onUpdateReminders: (ReminderPrefs) -> Unit,
    onReplayOnboarding: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onHealthConnectPermissionsResult: (Set<String>) -> Unit,
    onUpdateHealthConnectPrefs: (HealthConnectSyncPrefs, Boolean) -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (latestVersion: String, downloadUrl: String) -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onDismissUpdateSheet: () -> Unit,
    onShowToast: (String) -> Unit,
    onShowError: (String) -> Unit,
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
    var showUpdateSheet by remember { mutableStateOf(false) }
    var showHealthSheet by remember { mutableStateOf(false) }
    var showRemindersSheet by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            onShowError("Allow notifications so reminders can appear.")
        }
    }

    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        onHealthConnectPermissionsResult(granted)
    }

    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isConnected = state.bleConnectionState == BleConnectionState.CONNECTED
    val initial = state.goals.userName.trim().firstOrNull()?.uppercase() ?: "Q"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bold page title
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // PERSONAL PROFILE & QUICK GOALS HERO CARD
        item {
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 0),
                containerColor = colors.heroCardBg,
                shape = ExpressiveShapes.HeroTopCard,
                contentPadding = 18.dp,
                onClick = { showGoalsSheet = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.08f))
                            .background(colors.accentPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 26.sp),
                            color = colors.onAccentPrimary
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.goals.userName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.heroCardText,
                            maxLines = 1
                        )
                        Text(
                            text = "${FormatUtils.steps(state.goals.dailySteps)} steps · ${state.goals.dailySleepMinutes / 60}h sleep",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.heroCardSubtle
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { showGoalsSheet = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.accentPrimary.copy(alpha = 0.16f),
                            contentColor = colors.heroCardText
                        )
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit profile and goals", modifier = Modifier.size(19.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusMiniChip(
                        icon = Icons.Rounded.Watch,
                        label = if (isConnected) "Connected" else "Offline",
                        bg = if (isConnected) colors.cardTintedMint else colors.card.copy(alpha = 0.72f),
                        fg = if (isConnected) colors.onCardMint else colors.heroCardText
                    )
                }
            }
        }

        // HEART HEALTH SHORTCUT CARD
        item {
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 1),
                containerColor = colors.cardTintedRose,
                shape = RoundedCornerShape(26.dp),
                contentPadding = 16.dp,
                onClick = onNavigateHeart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.heartAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Heart Health", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = colors.onCardRose)
                        Text("BPM, HRV, SpO₂, stress", style = MaterialTheme.typography.bodyMedium, color = colors.onCardRose.copy(alpha = 0.8f))
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onCardRose)
                }
            }
        }

        // APPEARANCE SECTION (Visual 3-column connected theme picker + live swatches!)
        item { SettingsSectionLabel("APPEARANCE") }
        item {
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 2),
                containerColor = colors.card,
                shape = RoundedCornerShape(28.dp),
                contentPadding = 16.dp
            ) {
                ThemeConnectedPicker(
                    selected = state.themeMode,
                    onSelect = onSelectTheme
                )
                if (supportsDynamic) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceContainer.copy(alpha = 0.65f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dynamic Colour", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ColorSwatchDot(colors.accentPrimary)
                                ColorSwatchDot(colors.heartAccent)
                                ColorSwatchDot(colors.distanceAccent)
                                ColorSwatchDot(colors.calorieAccent)
                                ColorSwatchDot(colors.positiveGreen)
                            }
                        }
                        ExpressiveSwitch(checked = state.dynamicColorEnabled, onCheckedChange = onToggleDynamicColor)
                    }
                }
            }
        }

        // EXPERIENCE & GOALS
        item { SettingsSectionLabel("EXPERIENCE & GOALS") }
        item {
            Column(
                modifier = Modifier.expressiveEnter(index = 3),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Flag,
                    title = "Daily Goals",
                    index = 0,
                    totalCount = 7,
                    onClick = { showGoalsSheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.FitnessCenter,
                    title = "Training",
                    subtitle = "${weightUnit.label.uppercase()} · ${equipmentPlace.label}",
                    index = 1,
                    totalCount = 7,
                    iconBgColor = colors.cardTintedLavender,
                    iconTint = colors.accentPrimary,
                    trailingContent = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                onClick = {
                                    onSetWeightUnit(if (weightUnit == WeightUnit.KG) WeightUnit.LB else WeightUnit.KG)
                                },
                                shape = ExpressiveShapes.Pill,
                                color = colors.cardTintedLavender
                            ) {
                                Text(
                                    weightUnit.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.onCardLavender,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    val places = EquipmentPlace.entries
                                    onSetEquipmentPlace(places[(places.indexOf(equipmentPlace) + 1) % places.size])
                                },
                                shape = ExpressiveShapes.Pill,
                                color = colors.surfaceContainer
                            ) {
                                Text(
                                    equipmentPlace.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Sync,
                    title = "Auto Sync",
                    index = 2,
                    totalCount = 7,
                    trailingContent = {
                        ExpressiveSwitch(checked = state.backgroundSyncEnabled, onCheckedChange = onToggleBackgroundSync)
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Reminders",
                    trailingText = run {
                        val cnt = (if (state.reminderPrefs.morningSleepEnabled) 1 else 0) +
                            (if (state.reminderPrefs.eveningStepsEnabled) 1 else 0)
                        if (cnt == 0) "Off" else "$cnt on"
                    },
                    index = 3,
                    totalCount = 7,
                    iconBgColor = colors.cardTintedAmber,
                    iconTint = colors.calorieAccent,
                    onClick = { showRemindersSheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.HealthAndSafety,
                    title = "Health Connect",
                    index = 4,
                    totalCount = 7,
                    iconBgColor = colors.cardTintedMint,
                    iconTint = colors.positiveGreen,
                    onClick = {
                        when (state.healthConnectAvailability) {
                            HealthConnectAvailability.AVAILABLE -> showHealthSheet = true
                            HealthConnectAvailability.UPDATE_REQUIRED -> {
                                val storeIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("market://details?id=com.google.android.apps.healthdata")
                                )
                                runCatching { context.startActivity(storeIntent) }.onFailure {
                                    onShowError("Install Health Connect from the Play Store.")
                                }
                            }
                            HealthConnectAvailability.UNAVAILABLE -> {
                                onShowError("Health Connect isn't available on this phone.")
                            }
                        }
                    },
                    trailingContent = {
                        if (state.healthConnectSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.positiveGreen
                            )
                        } else {
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = if (state.healthConnectAvailability == HealthConnectAvailability.AVAILABLE) {
                                    colors.cardTintedMint
                                } else {
                                    colors.surfaceContainer
                                }
                            ) {
                                Text(
                                    text = when {
                                        state.healthConnectAvailability == HealthConnectAvailability.UPDATE_REQUIRED -> "Update"
                                        state.healthConnectAvailability == HealthConnectAvailability.UNAVAILABLE -> "Unavailable"
                                        state.healthConnectGranted -> "Manage"
                                        else -> "Connect"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.healthConnectAvailability == HealthConnectAvailability.AVAILABLE) {
                                        colors.onCardMint
                                    } else {
                                        colors.textSecondary
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Restaurant,
                    title = "Nutrition (Beta)",
                    subtitle = "Shows inside Workout Tools",
                    index = 5,
                    totalCount = 7,
                    iconBgColor = colors.cardTintedMint,
                    iconTint = colors.positiveGreen,
                    trailingContent = {
                        ExpressiveSwitch(checked = nutritionEnabled, onCheckedChange = onToggleNutrition)
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Welcome Tour",
                    index = 6,
                    totalCount = 7,
                    onClick = onReplayOnboarding
                )
            }
        }

        // YOUR DATA & PRIVACY
        item { SettingsSectionLabel("YOUR DATA & PRIVACY") }
        item {
            Column(
                modifier = Modifier.expressiveEnter(index = 4),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Download,
                    title = "Export Backup",
                    trailingText = "JSON",
                    index = 0,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedSky,
                    iconTint = colors.distanceAccent,
                    onClick = {
                        scope.launch {
                            val ok = DataExportHelper.shareTextFile(
                                context = context,
                                fileName = "qore_health_backup.json",
                                mimeType = "application/json",
                                content = onExportJson(),
                                chooserTitle = "Save Backup"
                            )
                            if (!ok) onShowError("Couldn't share backup file.")
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.TableChart,
                    title = "Export Spreadsheet",
                    trailingText = "CSV",
                    index = 1,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedSky,
                    iconTint = colors.distanceAccent,
                    onClick = {
                        scope.launch {
                            val ok = DataExportHelper.shareTextFile(
                                context = context,
                                fileName = "qore_health_summary.csv",
                                mimeType = "text/csv",
                                content = onExportCsv(),
                                chooserTitle = "Save Spreadsheet"
                            )
                            if (!ok) onShowError("Couldn't share spreadsheet file.")
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Lock,
                    title = "Privacy",
                    index = 2,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedMint,
                    iconTint = colors.positiveGreen,
                    onClick = { showPrivacySheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "Check for updates",
                    trailingText = "v${BuildConfig.VERSION_NAME}",
                    index = 3,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedLavender,
                    iconTint = colors.accentPrimary,
                    onClick = {
                        showUpdateSheet = true
                        onCheckForUpdates()
                    }
                )
            }
        }

        // ISOLATED DANGER ZONE (prevents accidental taps)
        item {
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 5),
                containerColor = colors.cardTintedRose.copy(alpha = 0.7f),
                shape = RoundedCornerShape(24.dp),
                contentPadding = 16.dp,
                onClick = { showDeleteConfirm = true }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.heartAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = colors.heartAccent, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("Delete All Data", style = MaterialTheme.typography.titleMedium, color = colors.onCardRose, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onCardRose)
                }
            }
        }

        // Brand footer pill
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = ExpressiveShapes.Pill,
                    color = colors.surfaceContainer,
                    modifier = Modifier
                        .clip(ExpressiveShapes.Pill)
                        .clickable {
                            showUpdateSheet = true
                            onCheckForUpdates()
                        }
                ) {
                    Text(
                        text = "Qore Health · v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Track. Understand. Improve.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }

    // RICH M3 EXPRESSIVE PROFILE & DAILY GOALS SHEET (with live sliders!)
    if (showGoalsSheet) {
        var name by remember { mutableStateOf(state.goals.userName) }
        var stepGoal by remember { mutableFloatStateOf(state.goals.dailySteps.toFloat().coerceIn(3_000f, 20_000f)) }
        var activeMin by remember { mutableFloatStateOf(state.goals.dailyActiveMinutes.toFloat().coerceIn(15f, 120f)) }
        var calorieGoal by remember { mutableFloatStateOf(state.goals.dailyCaloriesKcal.toFloat().coerceIn(200f, 4_000f)) }
        var sleepHrs by remember { mutableIntStateOf((state.goals.dailySleepMinutes / 60).coerceIn(6, 9)) }

        ModalBottomSheet(
            onDismissRequest = { showGoalsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Profile & Daily Goals", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.card,
                        unfocusedContainerColor = colors.card,
                        focusedBorderColor = colors.accentPrimary,
                        unfocusedBorderColor = colors.surfaceHigh
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                val roundedSteps = (stepGoal / 500f).roundToInt() * 500
                GoalSliderRow(
                    label = "Daily steps",
                    valueText = FormatUtils.steps(roundedSteps),
                    value = stepGoal,
                    range = 3_000f..20_000f,
                    accent = colors.accentPrimary,
                    onChange = { stepGoal = it }
                )

                val roundedMin = (activeMin / 5f).roundToInt() * 5
                GoalSliderRow(
                    label = "Active minutes",
                    valueText = "$roundedMin min",
                    value = activeMin,
                    range = 15f..120f,
                    accent = colors.distanceAccent,
                    onChange = { activeMin = it }
                )

                val roundedKcal = (calorieGoal / 50f).roundToInt() * 50
                GoalSliderRow(
                    label = "Daily kcal goal",
                    valueText = "${FormatUtils.steps(roundedKcal)} kcal",
                    value = calorieGoal,
                    range = 200f..4_000f,
                    accent = colors.calorieAccent,
                    onChange = { calorieGoal = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sleep", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary, modifier = Modifier.weight(1f))
                    listOf(6, 7, 8, 9).forEach { hrs ->
                        val selected = sleepHrs == hrs
                        Surface(
                            shape = if (selected) ExpressiveShapes.Pill else RoundedCornerShape(12.dp),
                            color = if (selected) colors.accentPrimary else colors.surfaceContainer,
                            modifier = Modifier
                                .clip(if (selected) ExpressiveShapes.Pill else RoundedCornerShape(12.dp))
                                .clickable { sleepHrs = hrs }
                        ) {
                            Text(
                                text = "${hrs}h",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.onAccentPrimary else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        onUpdateGoals(
                            state.goals.copy(
                                userName = name.trim().ifBlank { "Friend" },
                                dailySteps = roundedSteps,
                                dailyActiveMinutes = roundedMin,
                                dailyCaloriesKcal = roundedKcal,
                                dailySleepMinutes = sleepHrs * 60
                            )
                        )
                        showGoalsSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = ExpressiveShapes.Pill
                ) { Text("Save changes", style = MaterialTheme.typography.labelLarge) }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showRemindersSheet) {
        var rem by remember { mutableStateOf(state.reminderPrefs) }
        fun ensureNotifPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showRemindersSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Reminders", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)

                QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Morning sleep check-in", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text("Daily at %02d:%02d".format(rem.morningHour, rem.morningMinute), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        }
                        ExpressiveSwitch(
                            checked = rem.morningSleepEnabled,
                            onCheckedChange = { checked ->
                                if (checked) ensureNotifPermission()
                                rem = rem.copy(morningSleepEnabled = checked)
                            }
                        )
                    }
                    if (rem.morningSleepEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(7 to 30, 8 to 30, 9 to 30).forEach { (h, m) ->
                                val active = rem.morningHour == h && rem.morningMinute == m
                                Surface(
                                    shape = ExpressiveShapes.Pill,
                                    color = if (active) colors.accentPrimary else colors.surfaceContainer,
                                    modifier = Modifier.weight(1f).clip(ExpressiveShapes.Pill).clickable {
                                        rem = rem.copy(morningHour = h, morningMinute = m)
                                    }
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            "%02d:%02d".format(h, m),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) colors.onAccentPrimary else colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Evening step check-in", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text("Daily at %02d:%02d".format(rem.eveningHour, rem.eveningMinute), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        }
                        ExpressiveSwitch(
                            checked = rem.eveningStepsEnabled,
                            onCheckedChange = { checked ->
                                if (checked) ensureNotifPermission()
                                rem = rem.copy(eveningStepsEnabled = checked)
                            }
                        )
                    }
                    if (rem.eveningStepsEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(18 to 0, 20 to 0, 21 to 30).forEach { (h, m) ->
                                val active = rem.eveningHour == h && rem.eveningMinute == m
                                Surface(
                                    shape = ExpressiveShapes.Pill,
                                    color = if (active) colors.accentPrimary else colors.surfaceContainer,
                                    modifier = Modifier.weight(1f).clip(ExpressiveShapes.Pill).clickable {
                                        rem = rem.copy(eveningHour = h, eveningMinute = m)
                                    }
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            "%02d:%02d".format(h, m),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) colors.onAccentPrimary else colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onUpdateReminders(rem)
                        showRemindersSheet = false
                    },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("Save reminders", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showHealthSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHealthSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            val hcPrefs = state.healthConnectPrefs
            val grantedCount = state.healthConnectPermissionStatuses.count { it.granted }
            val totalPerms = state.healthConnectPermissionStatuses.size
            val lastSyncText = FormatUtils.relativeSyncTime(state.latestCheckpoint?.lastSyncEpochMs)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Health Connect", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(
                            text = state.healthConnectSyncStage
                                ?: if (state.healthConnectGranted) "Last sync: $lastSyncText" else "Connect to read local health data",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    if (state.healthConnectSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = colors.positiveGreen
                        )
                    }
                }

                // Primary sync / permission actions
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (state.healthConnectGranted) {
                                onSyncHealthConnect()
                            } else {
                                healthPermissionLauncher.launch(state.healthConnectPermissions)
                            }
                        },
                        enabled = !state.healthConnectSyncing,
                        shape = ExpressiveShapes.Pill,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text(
                            if (state.healthConnectGranted) "Sync now" else "Connect",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    TextButton(
                        onClick = onOpenHealthConnectSettings,
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text("System settings", style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Source app selector & today's per-app breakdown
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SOURCE APP", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    QoreCard(
                        containerColor = if (hcPrefs.preferredSourcePackage == null) colors.cardTintedMint else colors.card,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = 12.dp,
                        onClick = {
                            onUpdateHealthConnectPrefs(hcPrefs.copy(preferredSourcePackage = null), true)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("All apps (auto deduplicated)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text("Uses Health Connect's merged totals", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            }
                            if (hcPrefs.preferredSourcePackage == null) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.positiveGreen)
                            }
                        }
                    }

                    state.healthConnectSources.forEach { src ->
                        val selected = hcPrefs.preferredSourcePackage == src.packageName
                        QoreCard(
                            containerColor = if (selected) colors.cardTintedMint else colors.card,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = 12.dp,
                            onClick = {
                                onUpdateHealthConnectPrefs(hcPrefs.copy(preferredSourcePackage = src.packageName), true)
                            }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(src.displayName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.positiveGreen)
                                    }
                                }
                                val parts = buildList {
                                    if (src.todaySteps > 0) add("${FormatUtils.steps(src.todaySteps)} steps")
                                    if (src.todayDistanceMeters > 0) add(FormatUtils.distanceKm(src.todayDistanceMeters))
                                    if (src.todaySleepMinutes > 0) add(FormatUtils.durationHoursMinutes(src.todaySleepMinutes))
                                }
                                Text(
                                    text = if (parts.isNotEmpty()) "Today: ${parts.joinToString(" · ")}" else "No data recorded today",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                                src.warningNote?.let { note ->
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.heartAccent
                                    )
                                }
                            }
                        }
                    }
                }

                // Calorie mode picker
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CALORIES METRIC (USING ${state.healthConnectResolvedCalorieMode.name})",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            CalorieMode.AUTO to "Auto",
                            CalorieMode.ACTIVE to "Active",
                            CalorieMode.TOTAL to "Total"
                        ).forEach { (mode, label) ->
                            val selected = hcPrefs.calorieMode == mode
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = if (selected) colors.accentPrimary else colors.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(ExpressiveShapes.Pill)
                                    .clickable {
                                        onUpdateHealthConnectPrefs(hcPrefs.copy(calorieMode = mode), true)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) colors.onAccentPrimary else colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Active shows movement and workouts only. Total includes resting burn.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                // History window picker
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SYNC WINDOW", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 14, 30).forEach { d ->
                            val selected = hcPrefs.syncWindowDays == d
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = if (selected) colors.accentPrimary else colors.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(ExpressiveShapes.Pill)
                                    .clickable {
                                        onUpdateHealthConnectPrefs(hcPrefs.copy(syncWindowDays = d), true)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${d}d",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) colors.onAccentPrimary else colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Granular permissions chip list
                if (state.healthConnectPermissionStatuses.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PERMISSIONS ($grantedCount/$totalPerms)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            if (grantedCount < totalPerms) {
                                TextButton(
                                    onClick = { healthPermissionLauncher.launch(state.healthConnectPermissions) }
                                ) {
                                    Text("Grant missing", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.healthConnectPermissionStatuses.forEach { perm ->
                                Surface(
                                    shape = ExpressiveShapes.Pill,
                                    color = if (perm.granted) colors.cardTintedMint else colors.surfaceContainer
                                ) {
                                    Text(
                                        text = perm.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (perm.granted) colors.onCardMint else colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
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
                Text("Privacy Promise", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                Text("• No account or sign-in required.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("• No tracking, ads, or forced cloud uploads.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("• Your health history stays right on this phone.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("• Export or delete everything anytime.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Spacer(Modifier.height(6.dp))
                Text("Open-Source Credits", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    "Exercise library: yuhonas/free-exercise-db (Unlicense).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Text(
                    "Animated exercise drawings: Workout Guide by Bryl Lim, Everkinetic, and Open Exercise Art by Alex Mollard (CC BY-SA 4.0).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Text(
                    "Typography: Roboto Flex (SIL Open Font License 1.1).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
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

    if (showUpdateSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showUpdateSheet = false
                onDismissUpdateSheet()
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (val upd = state.updateState) {
                    AppUpdateState.Idle,
                    AppUpdateState.Checking -> {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.heroCardBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(28.dp))
                        }
                        Text("Checking for updates", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text("Looking for the latest release on GitHub…", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(ExpressiveShapes.Pill),
                            color = colors.accentPrimary,
                            trackColor = colors.accentSoft
                        )
                        Spacer(Modifier.height(14.dp))
                    }

                    is AppUpdateState.UpdateAvailable -> {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.accentPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.onAccentPrimary, modifier = Modifier.size(28.dp))
                        }
                        Surface(shape = ExpressiveShapes.Pill, color = colors.heroCardBg) {
                            Text(
                                text = "New version ${upd.latestVersion}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.heroCardText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                        Text(upd.title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        QoreCard(containerColor = colors.card, shape = RoundedCornerShape(20.dp), contentPadding = 14.dp) {
                            Text(upd.notes.take(400), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        }
                        if (upd.hasApkAsset) {
                            Button(
                                onClick = { onDownloadUpdate(upd.latestVersion, upd.downloadUrl) },
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                                shape = ExpressiveShapes.Pill
                            ) {
                                Text("Download and install", style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            Text(
                                text = "No APK attached to this release yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        TextButton(onClick = {
                            showUpdateSheet = false
                            onDismissUpdateSheet()
                        }) { Text("Later") }
                    }

                    is AppUpdateState.Downloading -> {
                        val knownPct = upd.progress?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
                        val sizeText = if (upd.totalMb != null) {
                            String.format(Locale.US, "%.1f / %.1f MB", upd.downloadedMb, upd.totalMb)
                        } else {
                            String.format(Locale.US, "%.1f MB downloaded", upd.downloadedMb)
                        }
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.heroCardBg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (knownPct != null) {
                                Text(
                                    text = "$knownPct%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.accentPrimary
                                )
                            } else {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 3.dp,
                                    color = colors.accentPrimary
                                )
                            }
                        }
                        Text("Downloading ${upd.latestVersion}", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(sizeText, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        if (upd.progress != null) {
                            ExpressiveWavyLinearProgress(progress = upd.progress.coerceIn(0.03f, 1f))
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(ExpressiveShapes.Pill),
                                color = colors.accentPrimary,
                                trackColor = colors.accentSoft
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = onCancelUpdateDownload) {
                            Text("Cancel", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                        }
                    }

                    is AppUpdateState.ReadyToInstall -> {
                        LaunchedEffect(upd.apkFile.absolutePath) {
                            installDownloadedApk(context, upd.apkFile, onShowToast)
                        }
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.positiveGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Text("Ready to install", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(
                            "Downloaded ${upd.latestVersion}. Tap Install now to update Qore Health.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Button(
                            onClick = { installDownloadedApk(context, upd.apkFile, onShowToast) },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = ExpressiveShapes.Pill
                        ) {
                            Text("Install now", style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(onClick = {
                            showUpdateSheet = false
                            onDismissUpdateSheet()
                        }) { Text("Close") }
                    }

                    is AppUpdateState.DownloadFailed -> {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.cardTintedRose),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.heartAccent, modifier = Modifier.size(28.dp))
                        }
                        Text("Download failed", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(upd.message, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        Button(
                            onClick = { onDownloadUpdate(upd.latestVersion, upd.downloadUrl) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = ExpressiveShapes.Pill
                        ) { Text("Try again", style = MaterialTheme.typography.labelLarge) }
                        TextButton(onClick = {
                            showUpdateSheet = false
                            onDismissUpdateSheet()
                        }) { Text("Close") }
                    }

                    is AppUpdateState.UpToDate -> {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.positiveGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Text("You're up to date", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(
                            "Running ${upd.currentVersion} (latest: ${upd.latestTag}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                showUpdateSheet = false
                                onDismissUpdateSheet()
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = ExpressiveShapes.Pill
                        ) { Text("Nice!", style = MaterialTheme.typography.labelLarge) }
                    }

                    is AppUpdateState.NoReleasesYet -> {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.surfaceContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(28.dp))
                        }
                        Text("No releases yet", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(
                            "You're running v${BuildConfig.VERSION_NAME}. No public releases are published yet at ${upd.repoSlug}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Button(
                            onClick = {
                                showUpdateSheet = false
                                onDismissUpdateSheet()
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = ExpressiveShapes.Pill
                        ) { Text("Close", style = MaterialTheme.typography.labelLarge) }
                    }

                    is AppUpdateState.Error -> {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.cardTintedRose),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.heartAccent, modifier = Modifier.size(28.dp))
                        }
                        Text("Couldn't check", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                        Text(upd.message, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        Button(
                            onClick = onCheckForUpdates,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = ExpressiveShapes.Pill
                        ) { Text("Try again", style = MaterialTheme.typography.labelLarge) }
                        TextButton(onClick = {
                            showUpdateSheet = false
                            onDismissUpdateSheet()
                        }) { Text("Close") }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all data?") },
            text = { Text("Deletes all activity, heart rate, sleep, and workout history from this phone. You can't undo this.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllData()
                        showDeleteConfirm = false
                    },
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.heartAccent)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.Bold
        ),
        color = QoreTheme.colors.accentPrimary,
        modifier = Modifier.padding(start = 8.dp, top = 4.dp)
    )
}

@Composable
private fun ThemeConnectedPicker(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit
) {
    val colors = QoreTheme.colors
    val items = listOf(
        Triple(ThemeMode.SYSTEM, "Auto", Icons.Rounded.BrightnessAuto),
        Triple(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
        Triple(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        items.forEachIndexed { idx, (mode, label, icon) ->
            val isSelected = mode == selected
            val inner by animateDpAsState(
                targetValue = if (isSelected) 22.dp else 8.dp,
                animationSpec = QoreMotion.spatialDefault(),
                label = "themeCorner"
            )
            val shape = RoundedCornerShape(
                topStart = if (idx == 0) 22.dp else inner,
                bottomStart = if (idx == 0) 22.dp else inner,
                topEnd = if (idx == items.lastIndex) 22.dp else inner,
                bottomEnd = if (idx == items.lastIndex) 22.dp else inner
            )
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.accentPrimary else colors.surfaceContainer,
                animationSpec = QoreMotion.effectsDefault(220),
                label = "themeBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.onAccentPrimary else colors.textPrimary,
                animationSpec = QoreMotion.effectsDefault(220),
                label = "themeFg"
            )
            Column(
                modifier = Modifier
                    .weight(if (isSelected) 1.16f else 1f)
                    .clip(shape)
                    .background(bg)
                    .clickable { onSelect(mode) }
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
            }
        }
    }
}

@Composable
private fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        }
    )
}

@Composable
private fun StatusMiniChip(
    icon: ImageVector,
    label: String,
    bg: Color,
    fg: Color
) {
    Surface(shape = ExpressiveShapes.Pill, color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@Composable
private fun ColorSwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun GoalSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = QoreTheme.colors.textPrimary)
            Text(valueText, style = MaterialTheme.typography.titleMedium, color = accent)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = accent.copy(alpha = 0.2f)
            )
        )
    }
}

private fun installDownloadedApk(
    context: Context,
    apkFile: File,
    onShowToast: (String) -> Unit
) {
    if (!apkFile.exists()) {
        onShowToast("Downloaded update file is missing. Try again.")
        return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        val permIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(permIntent) }
        onShowToast("Allow app installs for Qore Health, then tap Install now.")
        return
    }
    val apkUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(installIntent) }.onFailure {
        onShowToast("Couldn't open the installer on this device.")
    }
}
