package com.qorehealth.android.ui.screens

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qorehealth.android.ble.AndroidBleManager
import com.qorehealth.android.data.DataExportHelper
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.ExpressiveGroupRow
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.components.ScreenlessBandHero
import com.qorehealth.android.ui.components.SectionHeader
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
    onExportGattJson: () -> String?,
    onClearBleError: () -> Unit,
    onShowError: (String) -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showHelpSheet by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showForgetConfirm by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            onStartScan()
        } else {
            onShowError("Bluetooth permission is required to find nearby devices.")
        }
    }

    fun hasAllBlePermissions(): Boolean = AndroidBleManager.REQUIRED_PERMISSIONS.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    val isConnected = state.bleConnectionState == BleConnectionState.CONNECTED
    val isScanning = state.bleConnectionState == BleConnectionState.SCANNING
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

        // Universal health device hero (shows actual Bluetooth name only after connecting)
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
                            if (state.bleConnectionState == BleConnectionState.RECONNECTING ||
                                state.bleConnectionState == BleConnectionState.CONNECTING ||
                                state.bleConnectionState == BleConnectionState.DISCOVERING_SERVICES
                            ) {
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
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp))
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

        // Live Heart Rate & SpO2 checks (manual + 30-minute auto schedule while connected)
        if (isConnected) {
            item {
                val measuringHr = liveSensor.activeType == RealTimeReadingType.HEART_RATE
                val measuringSpo2 = liveSensor.activeType == RealTimeReadingType.SPO2
                QoreCard(
                    modifier = Modifier.expressiveEnter(index = 2),
                    containerColor = colors.card,
                    shape = RoundedCornerShape(26.dp),
                    contentPadding = 16.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Live Health Checks", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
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
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = androidx.compose.ui.graphics.Color.White)
                                    } else {
                                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = colors.heartAccent, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        if (measuringHr) "Stop HR" else (liveSensor.lastHrBpm?.let { "HR · $it bpm" } ?: "Check HR"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (measuringHr) androidx.compose.ui.graphics.Color.White else colors.onCardRose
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
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = androidx.compose.ui.graphics.Color.White)
                                    } else {
                                        Icon(Icons.Rounded.Bloodtype, contentDescription = null, tint = colors.distanceAccent, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        if (measuringSpo2) "Stop SpO₂" else (liveSensor.lastSpo2Percent?.let { "SpO₂ · $it%" } ?: "Check SpO₂"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (measuringSpo2) androidx.compose.ui.graphics.Color.White else colors.onCardSky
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
                                Text("Runs while connected in the foreground.", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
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

        // Friendly pairing tip card (sleek M3 Expressive tonal surface, no jarring yellow alert)
        item {
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 2),
                containerColor = colors.surfaceContainer,
                shape = RoundedCornerShape(24.dp),
                contentPadding = 14.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.accentPrimary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Ready to pair", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            text = "Keep your device nearby and close any other companion app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Error card
        state.bleError?.let { err ->
            item {
                QoreCard(containerColor = colors.cardTintedRose, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
                    Column {
                        Text("Connection issue", style = MaterialTheme.typography.labelLarge, color = colors.heartAccent)
                        Text(err.message, style = MaterialTheme.typography.bodyMedium, color = colors.onCardRose)
                        TextButton(onClick = onClearBleError) { Text("Dismiss") }
                    }
                }
            }
        }

        // Primary Find / Disconnect actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEnter(index = 1),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        when {
                            isScanning -> onStopScan()
                            hasAllBlePermissions() -> onStartScan()
                            else -> showPermissionDialog = true
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary)
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.onAccentPrimary
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if (isScanning) "Stop Searching" else "Find Devices", style = MaterialTheme.typography.labelLarge)
                }
                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnectDevice,
                        modifier = Modifier.height(54.dp),
                        shape = ExpressiveShapes.Pill
                    ) { Text("Disconnect") }
                } else if (state.pairedDevice != null &&
                    state.bleConnectionState != BleConnectionState.CONNECTING &&
                    state.bleConnectionState != BleConnectionState.DISCOVERING_SERVICES &&
                    state.bleConnectionState != BleConnectionState.RECONNECTING
                ) {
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

        // Nearby / Paired devices (hide whichever device is already actively connected above)
        val selectableDevices = state.bleScanResults.filterNot {
            isConnected && it.address.equals(state.bleConnectedDevice?.address, ignoreCase = true)
        }
        if (selectableDevices.isNotEmpty()) {
            item { SectionHeader(title = "Available Devices (${selectableDevices.size})") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    selectableDevices.forEachIndexed { idx, dev ->
                        ExpressiveGroupRow(
                            icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
                            title = dev.name ?: "Unnamed Device",
                            subtitle = if (dev.rssi == 0) "${dev.address} · Paired" else "${dev.address} · ${dev.rssi} dBm",
                            trailingText = "Connect",
                            index = idx,
                            totalCount = selectableDevices.size,
                            onClick = { onConnectDevice(dev) }
                        )
                    }
                }
            }
        }

        // Connected expressive device action group
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Sync,
                    title = "Refresh Info",
                    subtitle = null,
                    index = 0,
                    totalCount = 6,
                    enabled = isConnected,
                    onClick = onReadStandardInfo
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Code,
                    title = "Device Details",
                    subtitle = null,
                    index = 1,
                    totalCount = 6,
                    enabled = state.latestGattCapture != null,
                    onClick = { showDetailsSheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Share,
                    title = "Share Diagnostics",
                    subtitle = null,
                    index = 2,
                    totalCount = 6,
                    enabled = state.latestGattCapture != null,
                    onClick = {
                        val dump = onExportGattJson() ?: return@ExpressiveGroupRow
                        val ok = DataExportHelper.shareTextFile(
                            context = context,
                            fileName = "qore_device_diagnostics.json",
                            mimeType = "application/json",
                            content = dump,
                            chooserTitle = "Share Diagnostics"
                        )
                        if (!ok) onShowError("Couldn't share diagnostics file.")
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Memory,
                    title = "Software Version",
                    trailingText = state.pairedDevice?.firmwareVersion ?: "–",
                    index = 3,
                    totalCount = 6,
                    enabled = false
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Info,
                    title = "Pairing Help",
                    index = 4,
                    totalCount = 6,
                    onClick = { showHelpSheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.LinkOff,
                    title = "Forget Device",
                    index = 5,
                    totalCount = 6,
                    iconBgColor = colors.cardTintedRose,
                    iconTint = colors.heartAccent,
                    titleColor = colors.heartAccent,
                    enabled = state.pairedDevice != null || isConnected,
                    onClick = { showForgetConfirm = true }
                )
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
                    "Disconnects ${state.bleConnectedDevice?.name ?: state.pairedDevice?.name ?: "your device"} and removes its pairing from Qore Health.",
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
            title = { Text("Allow Nearby Devices") },
            text = {
                Text("Qore Health uses Bluetooth to find and connect your health device. Nothing leaves your phone.")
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
                TextButton(onClick = { showPermissionDialog = false }) { Text("Not now") }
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
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { showHelpSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveShapes.Pill
                ) { Text("Got it") }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showDetailsSheet && state.latestGattCapture != null) {
        val gatt = state.latestGattCapture
        QoreModalBottomSheet(
            onDismissRequest = { showDetailsSheet = false },
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text("Device Details", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                Text(
                    "${gatt.deviceName ?: "Unnamed"} · ${gatt.deviceAddress}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(gatt.services) { _, svc ->
                        QoreCard(containerColor = colors.card, shape = RoundedCornerShape(20.dp), contentPadding = 14.dp) {
                            Text(svc.displayLabel ?: "Device Feature", style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary)
                            Text(
                                svc.uuid,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            svc.characteristics.forEach { ch ->
                                Text(
                                    "• ${ch.uuid} [${ch.properties.joinToString(",")}]" +
                                        (ch.readValueUtf8?.let { " = \"$it\"" } ?: ch.readValueHex?.let { " = 0x$it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal),
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                    if (state.rawPackets.isNotEmpty()) {
                        item {
                            QoreCard(containerColor = colors.surfaceContainer, shape = RoundedCornerShape(20.dp), contentPadding = 14.dp) {
                                Text("Recent Packets (${state.rawPackets.size})", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Spacer(Modifier.height(6.dp))
                                state.rawPackets.take(12).forEach { pkt ->
                                    Text(
                                        "${pkt.direction.name}: ${pkt.payloadHex}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal),
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
