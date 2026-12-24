package com.qorehealth.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ble.AndroidBleManager
import com.qorehealth.android.data.DataExportHelper
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.ExpressiveGroupRow
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.ScreenlessBandHero
import com.qorehealth.android.ui.components.SectionHeader
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.protocol.BleConnectionState
import com.qorehealth.core.protocol.BleScanResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceScreen(
    state: QoreUiState,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (BleScanResult) -> Unit,
    onDisconnectDevice: () -> Unit,
    onUnpairDevice: () -> Unit,
    onReadStandardInfo: () -> Unit,
    onExportGattJson: () -> String?,
    onClearBleError: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    var showGattSheet by remember { mutableStateOf(false) }
    var showTroubleshootSheet by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) onStartScan()
    }

    val isConnected = state.bleConnectionState == BleConnectionState.CONNECTED
    val isScanning = state.bleConnectionState == BleConnectionState.SCANNING
    val statusLabel = when (state.bleConnectionState) {
        BleConnectionState.CONNECTED -> "Connected"
        BleConnectionState.CONNECTING -> "Connecting…"
        BleConnectionState.DISCOVERING_SERVICES -> "Discovering GATT…"
        BleConnectionState.SCANNING -> "Scanning…"
        BleConnectionState.RECONNECTING -> "Reconnecting…"
        BleConnectionState.ERROR -> "Error"
        BleConnectionState.DISCONNECTED -> "Not Connected"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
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

        // Prominent Pebble Qore device hero card with rotating scalloped halo
        item {
            QoreCard(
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
                            ?: "Pebble Qore",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Model PFB94",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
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

        // Side-by-side Battery & Last Sync tiles
        item {
            val battery = state.pairedDevice?.batteryPercent
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QoreCard(
                    modifier = Modifier.weight(1f),
                    containerColor = colors.cardTintedMint,
                    shape = ExpressiveShapes.AsymmetricStart,
                    contentPadding = 16.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BatteryStd, contentDescription = null, tint = colors.positiveGreen, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Battery", style = MaterialTheme.typography.labelMedium, color = colors.onCardMint.copy(alpha = 0.78f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = battery?.let { "$it%" } ?: "—",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.onCardMint
                    )
                    if (battery != null) {
                        Spacer(Modifier.height(6.dp))
                        ExpressiveWavyLinearProgress(
                            progress = battery / 100f,
                            trackColor = colors.positiveGreen.copy(alpha = 0.22f),
                            progressColor = colors.positiveGreen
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
                        Text("Last Sync", style = MaterialTheme.typography.labelMedium, color = colors.onCardLavender.copy(alpha = 0.78f))
                        FilledTonalIconButton(
                            onClick = { if (isConnected) onReadStandardInfo() },
                            enabled = isConnected,
                            modifier = Modifier.size(34.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.accentPrimary.copy(alpha = 0.16f),
                                contentColor = colors.accentPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Sync info", modifier = Modifier.size(18.dp))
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

        // Honest protocol badge
        item {
            QoreCard(containerColor = colors.cardTintedAmber, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.cautionAmber, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Protocol Status: ${state.protocolStatus.name.replace('_', ' ')}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onCardAmber
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Real Android BLE scanner & GATT inspector below. No fake connections or guessed commands are ever sent.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onCardAmber.copy(alpha = 0.82f)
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
                        Text(err.code, style = MaterialTheme.typography.labelLarge, color = colors.heartAccent)
                        Text(err.message, style = MaterialTheme.typography.bodyMedium, color = colors.onCardRose)
                        TextButton(onClick = onClearBleError) { Text("Dismiss") }
                    }
                }
            }
        }

        // Primary Scan / Disconnect actions
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { if (isScanning) onStopScan() else showPermissionDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isScanning) "Stop Scan" else "Scan BLE Devices", style = MaterialTheme.typography.labelLarge)
                }
                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnectDevice,
                        modifier = Modifier.height(54.dp),
                        shape = ExpressiveShapes.Pill
                    ) { Text("Disconnect") }
                }
            }
        }

        // Nearby real BLE devices
        if (state.bleScanResults.isNotEmpty()) {
            item { SectionHeader(title = "Nearby Devices (${state.bleScanResults.size})") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    state.bleScanResults.forEachIndexed { idx, dev ->
                        ExpressiveGroupRow(
                            icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
                            title = dev.name ?: "Unnamed BLE Device",
                            subtitle = "${dev.address} · ${dev.rssi} dBm",
                            trailingText = "Connect",
                            index = idx,
                            totalCount = state.bleScanResults.size,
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
                    title = "Read Standard Info",
                    subtitle = "SIG services 0x180A / 0x180F if present",
                    index = 0,
                    totalCount = 6,
                    enabled = isConnected,
                    onClick = onReadStandardInfo
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Code,
                    title = "BLE GATT Inspector",
                    subtitle = "${state.latestGattCapture?.services?.size ?: 0} discovered services",
                    index = 1,
                    totalCount = 6,
                    enabled = state.latestGattCapture != null,
                    onClick = { showGattSheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Share,
                    title = "Export Raw GATT JSON",
                    subtitle = "Share capture to verify PFB94 protocol",
                    index = 2,
                    totalCount = 6,
                    enabled = state.latestGattCapture != null,
                    onClick = {
                        val dump = onExportGattJson() ?: return@ExpressiveGroupRow
                        DataExportHelper.shareTextFile(
                            context = context,
                            fileName = "pfb94_gatt_capture.json",
                            mimeType = "application/json",
                            content = dump,
                            chooserTitle = "Export GATT Capture"
                        )
                    }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Memory,
                    title = "Firmware Version",
                    subtitle = "Read-only (no unverified OTA writes)",
                    trailingText = state.pairedDevice?.firmwareVersion ?: "Unknown",
                    index = 3,
                    totalCount = 6,
                    enabled = false
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.Info,
                    title = "Connection Troubleshooting",
                    subtitle = "Tips for pairing & permissions",
                    index = 4,
                    totalCount = 6,
                    onClick = { showTroubleshootSheet = true }
                )
                ExpressiveGroupRow(
                    icon = Icons.Rounded.LinkOff,
                    title = "Unpair Device",
                    subtitle = "Remove saved address from this phone",
                    index = 5,
                    totalCount = 6,
                    iconBgColor = colors.cardTintedRose,
                    iconTint = colors.heartAccent,
                    titleColor = colors.heartAccent,
                    enabled = state.pairedDevice != null || isConnected,
                    onClick = onUnpairDevice
                )
            }
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("Bluetooth Permission") },
            text = {
                Text("Qore Health requests Bluetooth scan and connect permission solely to discover your Pebble Qore band locally. Location is never tracked or uploaded.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDialog = false
                        permissionLauncher.launch(AndroidBleManager.REQUIRED_PERMISSIONS)
                    },
                    shape = ExpressiveShapes.Pill
                ) { Text("Allow & Scan") }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTroubleshootSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTroubleshootSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Connection Troubleshooting", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                Text("1. Force-stop the official Pebble Qore app so it releases the BLE connection.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("2. Keep Bluetooth ON and place the band within 2 meters.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("3. On Android 11 or older, location permission is required by Android for BLE scanning.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Text("4. Firmware updates are intentionally disabled until verified protocol docs exist.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { showTroubleshootSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveShapes.Pill
                ) { Text("Got it") }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showGattSheet && state.latestGattCapture != null) {
        val gatt = state.latestGattCapture
        ModalBottomSheet(
            onDismissRequest = { showGattSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text("GATT Services", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                Text(
                    "${gatt.deviceName ?: "Unnamed"} (${gatt.deviceAddress}) · Bond: ${gatt.bondState}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(gatt.services) { _, svc ->
                        QoreCard(containerColor = colors.card, shape = RoundedCornerShape(20.dp), contentPadding = 14.dp) {
                            Text(svc.displayLabel ?: "Custom Service", style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary)
                            Text(
                                svc.uuid,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            svc.characteristics.forEach { ch ->
                                Text(
                                    "• ${ch.uuid.takeLast(12)} [${ch.properties.joinToString(",")}]" +
                                        (ch.readValueUtf8?.let { " = \"$it\"" } ?: ch.readValueHex?.let { " = 0x$it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal),
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
