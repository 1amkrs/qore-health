package com.qorehealth.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import com.qorehealth.core.domain.model.ThemeMode
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.protocol.BleConnectionState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    state: QoreUiState,
    onNavigateHeart: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleBackgroundSync: (Boolean) -> Unit,
    onUpdateGoals: (UserGoals) -> Unit,
    onReplayOnboarding: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDismissUpdateSheet: () -> Unit,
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

    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isConnected = state.bleConnectionState == BleConnectionState.CONNECTED
    val initial = state.goals.userName.trim().firstOrNull()?.uppercase() ?: "Q"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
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
                        label = if (isConnected) "Band connected" else "No band yet",
                        bg = if (isConnected) colors.cardTintedMint else colors.card.copy(alpha = 0.72f),
                        fg = if (isConnected) colors.onCardMint else colors.heroCardText
                    )
                    if (state.demoModeEnabled) {
                        StatusMiniChip(
                            icon = Icons.Rounded.AutoAwesome,
                            label = "Sample data",
                            bg = colors.accentPrimary.copy(alpha = 0.14f),
                            fg = colors.heroCardText
                        )
                    }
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
                        Text("Heart rate, HRV, SpO₂ & stress trends", style = MaterialTheme.typography.bodyMedium, color = colors.onCardRose.copy(alpha = 0.8f))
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
                                Text("Wallpaper match", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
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
            val healthConnectLabel = when (state.healthConnectAvailability) {
                HealthConnectAvailability.AVAILABLE -> "Ready to connect"
                HealthConnectAvailability.UPDATE_REQUIRED -> "Update needed"
                HealthConnectAvailability.UNAVAILABLE -> "Not on this phone"
            }
            Column(
                modifier = Modifier.expressiveEnter(index = 3),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Flag,
                    title = "Daily Goals",
                    subtitle = "${FormatUtils.steps(state.goals.dailySteps)} steps · ${state.goals.dailyActiveMinutes}m active · ${state.goals.dailySleepMinutes / 60}h sleep",
                    index = 0,
                    totalCount = 5,
                    onClick = { showGoalsSheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Sync,
                    title = "Auto Sync",
                    subtitle = "Keep your stats fresh in the background",
                    index = 1,
                    totalCount = 5,
                    trailingContent = {
                        ExpressiveSwitch(checked = state.backgroundSyncEnabled, onCheckedChange = onToggleBackgroundSync)
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.HealthAndSafety,
                    title = "Health Connect",
                    subtitle = healthConnectLabel,
                    index = 2,
                    totalCount = 5,
                    iconBgColor = colors.cardTintedMint,
                    iconTint = colors.positiveGreen,
                    trailingContent = {
                        if (state.healthConnectAvailability == HealthConnectAvailability.AVAILABLE) {
                            Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedMint) {
                                Text(
                                    text = "Ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onCardMint,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Science,
                    title = "Sample Data",
                    subtitle = "Explore with example activity & sleep stats",
                    index = 3,
                    totalCount = 5,
                    iconBgColor = colors.cardTintedAmber,
                    iconTint = colors.cautionAmber,
                    trailingContent = {
                        ExpressiveSwitch(checked = state.demoModeEnabled, onCheckedChange = onToggleDemoMode)
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Welcome Tour",
                    subtitle = "Replay the intro & setup flow",
                    index = 4,
                    totalCount = 5,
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
                    subtitle = "Save a full copy of your history (JSON)",
                    index = 0,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedSky,
                    iconTint = colors.distanceAccent,
                    onClick = {
                        scope.launch {
                            DataExportHelper.shareTextFile(
                                context = context,
                                fileName = "qore_health_backup.json",
                                mimeType = "application/json",
                                content = onExportJson(),
                                chooserTitle = "Save Backup"
                            )
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.TableChart,
                    title = "Export Spreadsheet",
                    subtitle = "Save a simple summary (CSV)",
                    index = 1,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedSky,
                    iconTint = colors.distanceAccent,
                    onClick = {
                        scope.launch {
                            DataExportHelper.shareTextFile(
                                context = context,
                                fileName = "qore_health_summary.csv",
                                mimeType = "text/csv",
                                content = onExportCsv(),
                                chooserTitle = "Save Spreadsheet"
                            )
                        }
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Lock,
                    title = "Privacy Promise",
                    subtitle = "No account · Always stays on your phone",
                    index = 2,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedMint,
                    iconTint = colors.positiveGreen,
                    onClick = { showPrivacySheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "Check for updates",
                    subtitle = "Current version ${BuildConfig.VERSION_NAME}",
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Delete All Data", style = MaterialTheme.typography.titleMedium, color = colors.onCardRose)
                        Text("Clear everything saved on this phone", style = MaterialTheme.typography.bodyMedium, color = colors.onCardRose.copy(alpha = 0.78f))
                    }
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
        var calorieGoal by remember { mutableFloatStateOf(state.goals.dailyCaloriesKcal.toFloat().coerceIn(200f, 1_200f)) }
        var sleepHrs by remember { mutableIntStateOf((state.goals.dailySleepMinutes / 60).coerceIn(6, 9)) }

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

                val roundedKcal = (calorieGoal / 25f).roundToInt() * 25
                GoalSliderRow(
                    label = "Calories burned",
                    valueText = "$roundedKcal kcal",
                    value = calorieGoal,
                    range = 200f..1_200f,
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
                        ExpressiveWavyLinearProgress(progress = 0.62f)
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
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upd.downloadUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = ExpressiveShapes.Pill
                        ) {
                            Text("Download update", style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(onClick = {
                            showUpdateSheet = false
                            onDismissUpdateSheet()
                        }) { Text("Later") }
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
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(state.appRepoUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = ExpressiveShapes.Pill
                        ) { Text("Open GitHub", style = MaterialTheme.typography.labelLarge) }
                        TextButton(onClick = {
                            showUpdateSheet = false
                            onDismissUpdateSheet()
                        }) { Text("Close") }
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
            text = { Text("This removes all saved activity, heart rate, sleep, and workout history from this phone. This can't be undone.") },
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
