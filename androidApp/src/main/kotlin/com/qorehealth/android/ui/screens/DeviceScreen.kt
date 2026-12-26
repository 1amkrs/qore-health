package com.qorehealth.android.ui.screens

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.qorehealth.android.ble.AndroidBleManager
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.ExpressiveGroupRow
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.components.ScreenlessBandHero
import com.qorehealth.android.ui.components.expressiveEnter
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.protocol.BleConnectionState
import com.qorehealth.core.protocol.BleScanResult
import com.qorehealth.core.protocol.LiveSensorStatus
import com.qorehealth.core.protocol.RealTimeReadingType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceScreen(
    state: QoreUiState,
    liveSensor: LiveSensorStatus = LiveSensorStatus(),
    autoVitalsEnabled: Boolean = true,
    bottomContentPadding: Dp = 108.dp,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (BleScanResult) -> Unit,
    onReconnectDevice: () -> Unit = {},
    onDisconnectDevice: () -> Unit,
    onUnpairDevice: () -> Unit,
    onReadStandardInfo: () -> Unit,
    onCheckHeartRate: () -> Unit = {},
    onCheckSpo2: () -> Unit = {},
    onStopLiveCheck: () -> Unit = {},
    onToggleAutoVitals: (Boolean) -> Unit = {},
    onClearBleError: () -> Unit,
    onShowError: (String) -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    var showFinderSheet by remember { mutableStateOf(false) }
    var connectingAddress by remember { mutableStateOf<String?>(null) }
    var showHelpSheet by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showForgetConfirm by remember { mutableStateOf(false) }

    fun hasAllBlePermissions(): Boolean = AndroidBleManager.REQUIRED_PERMISSIONS.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    val isConnected = state.bleConnectionState == BleConnectionState.CONNECTED
    val isScanning = state.bleConnectionState == BleConnectionState.SCANNING
    val isBusyConnecting = state.bleConnectionState == BleConnectionState.CONNECTING ||
        state.bleConnectionState == BleConnectionState.DISCOVERING_SERVICES ||
        state.bleConnectionState == BleConnectionState.RECONNECTING

    LaunchedEffect(state.bleConnectionState) {
        if (state.bleConnectionState == BleConnectionState.CONNECTED) {
            connectingAddress = null
            if (showFinderSheet) {
                showFinderSheet = false
            }
        } else if (state.bleConnectionState == BleConnectionState.ERROR || state.bleConnectionState == BleConnectionState.DISCONNECTED) {
            connectingAddress = null
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            showFinderSheet = true
            onStartScan()
        } else {
            onShowError("Bluetooth permission is required to find nearby devices.")
        }
    }

    val statusLabel = when (state.bleConnectionState) {
        BleConnectionState.CONNECTED -> "Connected"
        BleConnectionState.CONNECTING -> "Connecting…"
        BleConnectionState.DISCOVERING_SERVICES -> "Setting up…"
        BleConnectionState.SCANNING -> "Searching…"
        BleConnectionState.RECONNECTING -> "Reconnecting…"
        BleConnectionState.ERROR -> "Couldn't connect"
        BleConnectionState.DISCONNECTED -> "Not connected"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Device",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Universal health device hero
        item {
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 0),
                containerColor = colors.card,
                shape = RoundedCornerShape(32.dp),
                contentPadding = 22.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ScreenlessBandHero(isConnected = isConnected)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.bleConnectedDevice?.name
                            ?: state.pairedDevice?.name
                            ?: "No device paired",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = if (isConnected) colors.cardTintedMint else colors.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isBusyConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(11.dp),
                                    strokeWidth = 1.8.dp,
                                    color = colors.accentPrimary
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isConnected -> colors.positiveGreen
                                                state.bleConnectionState == BleConnectionState.ERROR -> colors.heartAccent
                                                else -> colors.textSecondary.copy(alpha = 0.55f)
                                            }
                                        )
                                )
                            }
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isConnected) colors.onCardMint else colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Battery & Last Sync pair
        item {
            val battery = state.pairedDevice?.batteryPercent
            val isCharging = state.batteryIsCharging
            val isLowBattery = battery != null && battery <= 20 && !isCharging
            val isCriticalBattery = battery != null && battery <= 10 && !isCharging
            val battBg = if (isLowBattery) colors.cardTintedRose else colors.cardTintedMint
            val battFg = if (isLowBattery) colors.onCardRose else colors.onCardMint
            val battAccent = if (isLowBattery) colors.heartAccent else colors.positiveGreen
            val battIcon = when {
                isCharging -> Icons.Rounded.BatteryChargingFull
                isLowBattery -> Icons.Rounded.BatteryAlert
                else -> Icons.Rounded.BatteryStd
            }
            val battLabel = when {
                isCharging -> "Charging"
                isCriticalBattery -> "Critical"
                isLowBattery -> "Low battery"
                else -> "Battery"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEnter(index = 1),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QoreCard(
                    modifier = Modifier.weight(1f),
                    containerColor = battBg,
                    shape = ExpressiveShapes.AsymmetricStart,
                    contentPadding = 16.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(battIcon, contentDescription = null, tint = battAccent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(battLabel, style = MaterialTheme.typography.labelMedium, color = battFg.copy(alpha = 0.82f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = battery?.let { "$it%" } ?: "–",
                        style = MaterialTheme.typography.displaySmall,
                        color = battFg
                    )
                    if (battery != null) {
                        Spacer(Modifier.height(6.dp))
                        ExpressiveWavyLinearProgress(
                            progress = battery / 100f,
                            trackColor = battAccent.copy(alpha = 0.22f),
                            progressColor = battAccent
                        )
                    }
                }

                QoreCard(
                    modifier = Modifier.weight(1f),
                    containerColor = colors.cardTintedLavender,
                    shape = ExpressiveShapes.AsymmetricEnd,
                    contentPadding = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Last sync", style = MaterialTheme.typography.labelMedium, color = colors.onCardLavender.copy(alpha = 0.78f))
                        FilledTonalIconButton(
                            onClick = { if (isConnected) onReadStandardInfo() },
                            enabled = isConnected,
                            modifier = Modifier.size(34.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.accentPrimary.copy(alpha = 0.16f),
                                contentColor = colors.accentPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Sync now", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = FormatUtils.relativeSyncTime(state.latestCheckpoint?.lastSyncEpochMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onCardLavender
                    )
                }
            }
        }

        // Friendly error card (plain language only)
        state.bleError?.let {
            item {
                QoreCard(containerColor = colors.cardTintedRose, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Couldn't connect", style = MaterialTheme.typography.labelLarge, color = colors.heartAccent)
                            Text(
                                "Keep your device nearby, close its other app, and try again.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onCardRose
                            )
                        }
                        TextButton(onClick = onClearBleError) { Text("Dismiss", color = colors.heartAccent) }
                    }
                }
            }
        }

        // Primary Find / Disconnect / Reconnect actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEnter(index = 2),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (hasAllBlePermissions()) {
                            showFinderSheet = true
                            onStartScan()
                        } else {
                            showPermissionDialog = true
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Find Devices", style = MaterialTheme.typography.labelLarge)
                }
                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnectDevice,
                        modifier = Modifier.height(54.dp),
                        shape = ExpressiveShapes.Pill
                    ) { Text("Disconnect") }
                } else if (state.pairedDevice != null && !isBusyConnecting) {
                    OutlinedButton(
                        onClick = {
                            if (hasAllBlePermissions()) onReconnectDevice() else showPermissionDialog = true
                        },
                        modifier = Modifier.height(54.dp),
                        shape = ExpressiveShapes.Pill
                    ) { Text("Reconnect") }
                }
            }
        }

        // Live Heart Rate & SpO2 checks (shown when connected)
        item {
            AnimatedVisibility(visible = isConnected, enter = fadeIn(), exit = fadeOut()) {
                val measuringHr = liveSensor.activeType == RealTimeReadingType.HEART_RATE
                val measuringSpo2 = liveSensor.activeType == RealTimeReadingType.SPO2
                QoreCard(
                    containerColor = colors.card,
                    shape = RoundedCornerShape(26.dp),
                    contentPadding = 16.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Quick Health Checks", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = { if (measuringHr) onStopLiveCheck() else onCheckHeartRate() },
                                shape = ExpressiveShapes.Pill,
                                color = if (measuringHr) colors.heartAccent else colors.cardTintedRose,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (measuringHr) {
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = colors.heartAccent, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        if (measuringHr) "Stop HR" else (liveSensor.lastHrBpm?.let { "HR · $it bpm" } ?: "Check HR"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (measuringHr) Color.White else colors.onCardRose
                                    )
                                }
                            }
                            Surface(
                                onClick = { if (measuringSpo2) onStopLiveCheck() else onCheckSpo2() },
                                shape = ExpressiveShapes.Pill,
                                color = if (measuringSpo2) colors.distanceAccent else colors.cardTintedSky,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (measuringSpo2) {
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(Icons.Rounded.Bloodtype, contentDescription = null, tint = colors.distanceAccent, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        if (measuringSpo2) "Stop SpO₂" else (liveSensor.lastSpo2Percent?.let { "SpO₂ · $it%" } ?: "Check SpO₂"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (measuringSpo2) Color.White else colors.onCardSky
                                    )
                                }
                            }
                        }
                        liveSensor.statusMessage?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.bodySmall, color = colors.accentPrimary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto check every 30 min", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text("Runs while connected.", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            Switch(checked = autoVitalsEnabled, onCheckedChange = onToggleAutoVitals)
                        }
                        Text(
                            "Wellness readings only, not for medical diagnosis.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }

        // Clean consumer-only device actions (zero technical jargon / UUIDs / packet dumps)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Sync,
                    title = "Sync Now",
                    index = 0,
                    totalCount = 4,
                    enabled = isConnected,
                    onClick = onReadStandardInfo
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Memory,
                    title = "Software Version",
                    trailingText = state.pairedDevice?.firmwareVersion ?: "–",
                    index = 1,
                    totalCount = 4,
                    enabled = false
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Info,
                    title = "Pairing Help",
                    index = 2,
                    totalCount = 4,
                    onClick = { showHelpSheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.LinkOff,
                    title = "Forget Device",
                    index = 3,
                    totalCount = 4,
                    iconBgColor = colors.cardTintedRose,
                    iconTint = colors.heartAccent,
                    titleColor = colors.heartAccent,
                    enabled = state.pairedDevice != null || isConnected,
                    onClick = { showForgetConfirm = true }
                )
            }
        }
    }

    // Smooth dedicated Find Devices radar bottom sheet
    if (showFinderSheet) {
        val nearby = state.bleScanResults.filterNot {
            isConnected && it.address.equals(state.bleConnectedDevice?.address, ignoreCase = true)
        }
        val pairedList = nearby.filter { it.rssi == 0 }
        val discoveredList = nearby.filter { it.rssi != 0 }.sortedByDescending { it.rssi }

        QoreModalBottomSheet(
            onDismissRequest = {
                showFinderSheet = false
                connectingAddress = null
                onStopScan()
            },
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Find Devices", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                        Text(
                            if (isScanning) "Keep your device close by." else "Tap a device to connect.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    FinderRadarBadge(isScanning = isScanning)
                }

                if (pairedList.isEmpty() && discoveredList.isEmpty()) {
                    QoreCard(
                        containerColor = colors.surfaceContainer,
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = 22.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isScanning) "Looking around you…" else "No devices found",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Close any other companion app on your phone and keep the device awake.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.height((nearby.size * 72).coerceIn(72, 320).dp)
                    ) {
                        if (pairedList.isNotEmpty()) {
                            item {
                                Text(
                                    "PAIRED",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            itemsIndexed(pairedList, key = { _, d -> "p_${d.address}" }) { _, dev ->
                                DevicePickerRow(
                                    device = dev,
                                    subtitle = "Previously paired",
                                    isConnecting = connectingAddress == dev.address,
                                    onClick = {
                                        connectingAddress = dev.address
                                        onConnectDevice(dev)
                                    }
                                )
                            }
                        }
                        if (discoveredList.isNotEmpty()) {
                            item {
                                Text(
                                    "NEARBY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)
                                )
                            }
                            itemsIndexed(discoveredList, key = { _, d -> "n_${d.address}" }) { _, dev ->
                                val strength = when {
                                    dev.rssi >= -60 -> "Strong signal"
                                    dev.rssi >= -78 -> "Good signal"
                                    else -> "Nearby"
                                }
                                DevicePickerRow(
                                    device = dev,
                                    subtitle = strength,
                                    isConnecting = connectingAddress == dev.address,
                                    onClick = {
                                        connectingAddress = dev.address
                                        onConnectDevice(dev)
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { if (isScanning) onStopScan() else onStartScan() },
                        shape = ExpressiveShapes.Pill,
                        colors = ButtonDefaults.buttonColors(containerColor = if (isScanning) colors.surfaceContainer else colors.accentPrimary),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(
                            if (isScanning) "Stop" else "Search again",
                            color = if (isScanning) colors.textPrimary else colors.onAccentPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showFinderSheet = false
                            connectingAddress = null
                            onStopScan()
                        },
                        shape = ExpressiveShapes.Pill,
                        modifier = Modifier.height(48.dp)
                    ) { Text("Done") }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showForgetConfirm) {
        AlertDialog(
            onDismissRequest = { showForgetConfirm = false },
            containerColor = colors.surfaceLow,
            title = { Text("Forget device?", color = colors.textPrimary) },
            text = {
                Text(
                    "Disconnects ${state.bleConnectedDevice?.name ?: state.pairedDevice?.name ?: "your device"} and removes it from Qore Health.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showForgetConfirm = false
                        onUnpairDevice()
                    },
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.heartAccent)
                ) { Text("Forget") }
            },
            dismissButton = {
                TextButton(onClick = { showForgetConfirm = false }) { Text("Cancel", color = colors.textPrimary) }
            }
        )
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            containerColor = colors.surfaceLow,
            title = { Text("Allow Nearby Devices", color = colors.textPrimary) },
            text = {
                Text("Qore Health uses Bluetooth to find and connect your health device. Nothing leaves your phone.", color = colors.textSecondary)
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDialog = false
                        permissionLauncher.launch(AndroidBleManager.REQUIRED_PERMISSIONS)
                    },
                    shape = ExpressiveShapes.Pill
                ) { Text("Allow & Search") }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) { Text("Not now", color = colors.textPrimary) }
            }
        )
    }

    if (showHelpSheet) {
        QoreModalBottomSheet(
            onDismissRequest = { showHelpSheet = false },
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Pairing Help", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                Text("1. Close any other app connected to your device.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("2. Keep Bluetooth on and stay within a couple of meters.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("3. Toggle Bluetooth off and back on, then try again.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showHelpSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveShapes.Pill
                ) { Text("Got it") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun FinderRadarBadge(isScanning: Boolean) {
    val colors = QoreTheme.colors
    val inf = rememberInfiniteTransition(label = "radar")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "radarPulse"
    )
    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        if (isScanning) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        val s = 0.72f + pulse * 0.55f
                        scaleX = s
                        scaleY = s
                        alpha = (1f - pulse) * 0.45f
                    }
                    .clip(CircleShape)
                    .background(colors.accentPrimary)
            )
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isScanning) colors.accentPrimary else colors.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.BluetoothSearching,
                contentDescription = null,
                tint = if (isScanning) colors.onAccentPrimary else colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun DevicePickerRow(
    device: BleScanResult,
    subtitle: String,
    isConnecting: Boolean,
    onClick: () -> Unit
) {
    val colors = QoreTheme.colors
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.card,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(enabled = !isConnecting, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.cardTintedLavender),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Watch, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name ?: "Health Device",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = if (isConnecting) "Connecting…" else subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isConnecting) colors.accentPrimary else colors.textSecondary
                )
            }
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = colors.accentPrimary
                )
            } else {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
            }
        }
    }
}
