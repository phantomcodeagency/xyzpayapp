package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ConnectedDeviceEntity
import com.example.domain.ElapsedTimeFormatter
import com.example.ui.AdminDevicesViewModel
import com.example.ui.DeviceFilter
import com.example.ui.UiState
import com.example.ui.components.relayTextFieldColors
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.DarkNavyElevated
import com.example.ui.theme.DarkNavySurface
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay

@Composable
fun AdminPanelScreen(
    adminViewModel: AdminDevicesViewModel,
    onBackToRules: () -> Unit,
    onLockAdminSession: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val devicesState by adminViewModel.devicesState.collectAsStateWithLifecycle()
    val selectedFilter by adminViewModel.selectedFilter.collectAsStateWithLifecycle()
    val searchQuery by adminViewModel.searchQuery.collectAsStateWithLifecycle()
    val isSyncing by adminViewModel.isSyncing.collectAsStateWithLifecycle()
    val actionMessage by adminViewModel.actionMessage.collectAsStateWithLifecycle()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var devicePendingRemoval by remember { mutableStateOf<ConnectedDeviceEntity?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(10_000L)
        }
    }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage ?: return@LaunchedEffect
        onShowMessage(msg)
        adminViewModel.clearActionMessage()
    }

    if (devicePendingRemoval != null) {
        val target = devicePendingRemoval!!
        AlertDialog(
            onDismissRequest = { devicePendingRemoval = null },
            containerColor = DarkNavySurface,
            titleContentColor = TextWhite,
            textContentColor = TextSecondary,
            title = { Text("Remove Connected Device?") },
            text = {
                Text(
                    "Removing ${target.deviceName.ifBlank { "this device" }} (${target.simNumber.ifBlank { "No SIM set" }}) removes it from the Admin Panel and blocks it from creating new messages or status updates.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        adminViewModel.removeDevice(target)
                        devicePendingRemoval = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorCrimson),
                    modifier = Modifier.testTag("confirm_remove_device_button"),
                ) {
                    Text("Remove & Block")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { devicePendingRemoval = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = TextSecondary),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Admin Header + Summary Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = DarkNavyElevated,
                border = BorderStroke(1.dp, BorderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            IconButton(
                                onClick = onBackToRules,
                                modifier = Modifier.testTag("admin_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to User Panel",
                                    tint = ElectricBlue,
                                )
                            }
                            Column {
                                Text(
                                    text = "Connected Devices Admin",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextWhite,
                                )
                                Text(
                                    text = "Local Admin Vault Active (No Email Required)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }

                        TextButton(
                            onClick = onLockAdminSession,
                            modifier = Modifier.testTag("lock_admin_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Lock Admin Panel",
                                tint = WarningAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Lock", color = WarningAmber)
                        }
                    }

                    val allDevices = (devicesState as? UiState.Success)?.data.orEmpty()
                    val onlineCount = allDevices.count { it.isCurrentlyOnline(nowMillis) }
                    val offlineCount = allDevices.size - onlineCount

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AdminCountTile(
                            label = "Online",
                            value = onlineCount.toString(),
                            accent = ActiveEmerald,
                            modifier = Modifier.weight(1f),
                        )
                        AdminCountTile(
                            label = "Offline",
                            value = offlineCount.toString(),
                            accent = if (offlineCount > 0) WarningAmber else TextMuted,
                            modifier = Modifier.weight(1f),
                        )
                        AdminCountTile(
                            label = "Total",
                            value = allDevices.size.toString(),
                            accent = ElectricBlue,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedButton(
                        onClick = { adminViewModel.sendHeartbeatNow(silent = false) },
                        enabled = !isSyncing,
                        border = BorderStroke(1.dp, ElectricBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_heartbeat_button"),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ElectricBlue,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Refresh This Device Status", color = ElectricBlue)
                    }
                }
            }

            // Phone Number & Device Search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = adminViewModel::setSearchQuery,
                label = { Text("Search device by phone number or name") },
                placeholder = { Text("e.g. 9876543210 or Pixel") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = ElectricBlue,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { adminViewModel.setSearchQuery("") },
                            modifier = Modifier.testTag("clear_device_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = TextSecondary,
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                colors = relayTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_device_search_input"),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DeviceFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { adminViewModel.selectFilter(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue,
                            labelColor = TextSecondary,
                        ),
                        modifier = Modifier.testTag("device_filter_${filter.name.lowercase()}"),
                    )
                }
            }

            when (val state = devicesState) {
                UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = ElectricBlue)
                    }
                }

                is UiState.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = ErrorCrimson.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Unable to load devices",
                                style = MaterialTheme.typography.titleMedium,
                                color = ErrorCrimson,
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val cleanQuery = searchQuery.trim()
                    val queryDigits = cleanQuery.filter { it.isDigit() }

                    val filtered = state.data.filter { device ->
                        val online = device.isCurrentlyOnline(nowMillis)
                        val matchesStatus = when (selectedFilter) {
                            DeviceFilter.ALL -> true
                            DeviceFilter.ONLINE -> online
                            DeviceFilter.OFFLINE -> !online
                        }
                        val matchesQuery = if (cleanQuery.isEmpty()) {
                            true
                        } else {
                            val simDigits = device.simNumber.filter { it.isDigit() }
                            device.simNumber.contains(cleanQuery, ignoreCase = true) ||
                                (queryDigits.isNotEmpty() && simDigits.contains(queryDigits)) ||
                                device.deviceName.contains(cleanQuery, ignoreCase = true) ||
                                device.simLabel.contains(cleanQuery, ignoreCase = true)
                        }
                        matchesStatus && matchesQuery
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Devices,
                                    contentDescription = null,
                                    tint = ElectricBlue.copy(alpha = 0.6f),
                                    modifier = Modifier.size(56.dp),
                                )
                                Text(
                                    text = if (cleanQuery.isNotEmpty()) {
                                        "No Devices Matching \"$cleanQuery\""
                                    } else {
                                        "No Active Devices"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextWhite,
                                )
                                Text(
                                    text = if (cleanQuery.isNotEmpty()) {
                                        "Try searching with a different phone number, SIM label, or device name."
                                    } else {
                                        "Removed devices stay blocked from posting status updates or forwarding messages."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(filtered, key = { it.id }) { device ->
                                ConnectedDeviceCard(
                                    device = device,
                                    isCurrentDevice = device.id == adminViewModel.currentDeviceId,
                                    isOnline = device.isCurrentlyOnline(nowMillis),
                                    nowMillis = nowMillis,
                                    onRemove = { devicePendingRemoval = device },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectedDeviceCard(
    device: ConnectedDeviceEntity,
    isCurrentDevice: Boolean,
    isOnline: Boolean,
    nowMillis: Long,
    onRemove: () -> Unit,
) {
    val statusColor by animateColorAsState(
        targetValue = if (isOnline) ActiveEmerald else ErrorCrimson,
        label = "device_status_color",
    )
    val transition = rememberInfiniteTransition(label = "online_dot")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "online_pulse",
    )

    val lastSeenText = formatRelativeHeartbeat(device.lastHeartbeatAtMillis, nowMillis)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_card_${device.id}"),
        shape = MaterialTheme.shapes.large,
        color = DarkNavySurface,
        border = BorderStroke(
            1.dp,
            if (isOnline) ActiveEmerald.copy(alpha = 0.4f) else BorderSubtle,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = device.deviceName.ifBlank { "Android Device" },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextWhite,
                        )
                        if (isCurrentDevice) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ElectricBlue.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = "This Phone",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "Last seen: $lastSeenText",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .scale(if (isOnline) pulse else 1f)
                                .clip(CircleShape)
                                .background(statusColor),
                        )
                        Text(
                            text = if (isOnline) "ONLINE" else "OFFLINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.SimCard,
                    contentDescription = "SIM",
                    tint = ElectricBlue,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = buildString {
                        append(device.simNumber.ifBlank { "SIM number not set" })
                        if (device.simLabel.isNotBlank()) append(" · ${device.simLabel}")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TelemetryChip(
                    text = if (device.isGatewayActive) "Gateway: ACTIVE" else "Gateway: STANDBY",
                    color = if (device.isGatewayActive) ActiveEmerald else WarningAmber,
                )
                TelemetryChip(
                    text = "Forwarded: ${device.forwardedCount}",
                    color = ElectricBlue,
                )
                TelemetryChip(
                    text = "${device.batteryLevel}%",
                    color = TextSecondary,
                    icon = Icons.Default.BatteryStd,
                )
                TelemetryChip(
                    text = device.networkType.ifBlank { "Unknown" },
                    color = TextSecondary,
                    icon = Icons.Default.Wifi,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onRemove,
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorCrimson),
                    modifier = Modifier.testTag("remove_device_${device.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Remove Device")
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    text: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = DarkNavyElevated,
        border = BorderStroke(1.dp, BorderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
    }
}

@Composable
private fun AdminCountTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = DeepBlack.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, BorderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
    }
}

private fun formatRelativeHeartbeat(heartbeatMs: Long, nowMillis: Long): String {
    if (heartbeatMs <= 0L) return "Never"
    val diffSeconds = ((nowMillis - heartbeatMs).coerceAtLeast(0L)) / 1000L
    return when {
        diffSeconds < 15L -> "Just now"
        diffSeconds < 60L -> "${diffSeconds}s ago"
        diffSeconds < 3600L -> "${diffSeconds / 60L}m ago"
        else -> ElapsedTimeFormatter.formatDateTime(heartbeatMs)
    }
}
