package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ElapsedTimeFormatter
import com.example.domain.SimSlotFilter
import com.example.ui.RelayUiState
import com.example.ui.RelayViewModel
import com.example.ui.components.CountryCodeFieldButton
import com.example.ui.components.PermissionStatusPill
import com.example.ui.components.RelaySectionCard
import com.example.ui.components.StatusPulseBadge
import com.example.ui.components.relayTextFieldColors
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.DarkNavyElevated
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelayDashboardScreen(
    uiState: RelayUiState,
    viewModel: RelayViewModel,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = uiState.config
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(config.isRelayActive) {
        while (config.isRelayActive) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (config.isDeviceRevoked) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = ErrorCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Block, contentDescription = null, tint = ErrorCrimson)
                            Column {
                                Text(
                                    text = "Device Removed by Admin",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ErrorCrimson,
                                )
                                Text(
                                    text = "Forwarding is disabled on this phone and it can no longer post messages to the panel.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Hero Relay Banner + Live Controls
            item {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = DarkNavyElevated,
                    border = BorderStroke(
                        1.dp,
                        if (config.isRelayActive) ActiveEmerald.copy(alpha = 0.5f) else BorderSubtle,
                    ),
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_relay_hero_1795856267981),
                                contentDescription = "XYZ Gateway Dual Phone Bridge",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                DeepBlack.copy(alpha = 0.25f),
                                                DarkNavyElevated.copy(alpha = 0.96f),
                                            ),
                                        ),
                                    ),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                StatusPulseBadge(isActive = config.isRelayActive)
                                if (config.isRelayActive) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = DeepBlack.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, BorderSubtle),
                                    ) {
                                        Text(
                                            text = ElapsedTimeFormatter.formatElapsedHhMmSs(
                                                config.activatedAtMillis,
                                                nowMillis,
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ElectricBlue,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    text = "XYZ GATEWAY",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextWhite,
                                )
                                Text(
                                    text = if (config.isRelayActive) {
                                        "Forwarding via ${config.activeDestinationSummary()}"
                                    } else {
                                        "Configure your SIM card below and activate forwarding"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MetricMiniTile(
                                    label = "Forwarded",
                                    value = uiState.totalForwardedCount.toString(),
                                    accent = ActiveEmerald,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricMiniTile(
                                    label = "OTPs",
                                    value = uiState.totalOtpCount.toString(),
                                    accent = ElectricBlue,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricMiniTile(
                                    label = "Failed",
                                    value = uiState.totalFailedCount.toString(),
                                    accent = if (uiState.totalFailedCount > 0) ErrorCrimson else TextMuted,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Button(
                                onClick = viewModel::toggleRelayActive,
                                enabled = !config.isDeviceRevoked,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (config.isRelayActive) ErrorCrimson else ActiveEmerald,
                                    contentColor = if (config.isRelayActive) TextWhite else DeepBlack,
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("toggle_relay_button"),
                            ) {
                                Icon(
                                    imageVector = if (config.isRelayActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (config.isRelayActive) "PAUSE GATEWAY" else "ACTIVATE GATEWAY",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }

            // Permissions Status Card
            item {
                val allCoreGranted = uiState.permissions.receiveSmsGranted &&
                    uiState.permissions.notificationsGranted

                RelaySectionCard(
                    title = "Device Permissions",
                    icon = Icons.Default.Security,
                    accentColor = if (allCoreGranted) ActiveEmerald else WarningAmber,
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PermissionStatusPill(
                            label = "Receive SMS",
                            granted = uiState.permissions.receiveSmsGranted,
                        )
                        PermissionStatusPill(
                            label = "SIM Slot Info",
                            granted = uiState.permissions.readPhoneStateGranted,
                        )
                        PermissionStatusPill(
                            label = "Notifications",
                            granted = uiState.permissions.notificationsGranted,
                        )
                    }
                    if (!allCoreGranted || !uiState.permissions.readPhoneStateGranted) {
                        OutlinedButton(
                            onClick = onRequestPermissions,
                            border = BorderStroke(1.dp, ElectricBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_permissions_button"),
                        ) {
                            Text("Grant SMS & SIM Permissions", color = ElectricBlue)
                        }
                    }
                }
            }

            // Source SIM Card Section
            item {
                RelaySectionCard(
                    title = "Source SIM Card (This Phone)",
                    icon = Icons.Default.SimCard,
                    accentColor = ElectricBlue,
                ) {
                    if (uiState.detectedSims.isNotEmpty()) {
                        Text(
                            text = "Detected SIMs — tap to fill:",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.detectedSims.forEach { sim ->
                                SuggestionChip(
                                    onClick = { viewModel.applyDetectedSim(sim) },
                                    label = { Text(sim.displayLabel, color = TextWhite) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = DarkNavyElevated,
                                    ),
                                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CountryCodeFieldButton(
                            selectedDialCode = config.simCountryCode,
                            onSelectCountry = { option ->
                                viewModel.updateSimConfig(
                                    countryCode = option.dialCode,
                                    number = config.simNumber,
                                    label = config.simLabel,
                                    slotFilter = config.simSlotFilter,
                                )
                            },
                            testTag = "sim_country_picker",
                        )
                        OutlinedTextField(
                            value = config.simNumber,
                            onValueChange = { input ->
                                viewModel.updateSimConfig(
                                    countryCode = config.simCountryCode,
                                    number = input,
                                    label = config.simLabel,
                                    slotFilter = config.simSlotFilter,
                                )
                            },
                            label = { Text("SIM Card Number") },
                            placeholder = { Text("e.g. 9876543210") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            colors = relayTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sim_number_input"),
                        )
                    }

                    OutlinedTextField(
                        value = config.simLabel,
                        onValueChange = { label ->
                            viewModel.updateSimConfig(
                                countryCode = config.simCountryCode,
                                number = config.simNumber,
                                label = label,
                                slotFilter = config.simSlotFilter,
                            )
                        },
                        label = { Text("SIM Label (shown in Telegram messages)") },
                        placeholder = { Text("e.g. Home Phone Jio SIM") },
                        singleLine = true,
                        colors = relayTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sim_label_input"),
                    )

                    Text(
                        text = "Listen on SIM Slot:",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SimSlotFilter.entries.forEach { slot ->
                            val selected = config.simSlotFilter == slot
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    viewModel.updateSimConfig(
                                        countryCode = config.simCountryCode,
                                        number = config.simNumber,
                                        label = config.simLabel,
                                        slotFilter = slot,
                                    )
                                },
                                label = { Text(slot.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                    selectedLabelColor = ElectricBlue,
                                    labelColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("sim_slot_${slot.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Built-in Encrypted Telegram Channel Status (Bot Token & Chat ID hidden from User Panel)
            item {
                val configured = config.hasValidTelegramDestination
                RelaySectionCard(
                    title = "Built-in Telegram Gateway",
                    icon = Icons.AutoMirrored.Filled.Send,
                    accentColor = if (configured) ActiveEmerald else WarningAmber,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DeepBlack.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (configured) ActiveEmerald.copy(alpha = 0.4f) else WarningAmber.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (configured) Icons.Default.CheckCircle else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (configured) ActiveEmerald else WarningAmber,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (configured) {
                                        "Telegram Bot & Channel Pre-Configured"
                                    } else {
                                        "Telegram Gateway Secrets Required"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextWhite,
                                )
                                Text(
                                    text = if (configured) {
                                        "Bot token and destination chat ID are embedded in build configuration and hidden from the user panel."
                                    } else {
                                        "Add TELEGRAM_BOT_TOKEN and TELEGRAM_CHAT_ID in AI Studio Secrets and rebuild so users never enter credentials."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = viewModel::testTelegramConnection,
                        enabled = !uiState.isTestingTelegram && !config.isDeviceRevoked,
                        border = BorderStroke(1.dp, ElectricBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_telegram_button"),
                    ) {
                        if (uiState.isTestingTelegram) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ElectricBlue,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Test Built-in Telegram Gateway", color = ElectricBlue)
                    }
                }
            }

            // End-to-End Pipeline Test
            item {
                RelaySectionCard(
                    title = "Verify Gateway Pipeline",
                    icon = Icons.Default.Bolt,
                    accentColor = WarningAmber,
                ) {
                    Text(
                        text = "Send a sample OTP message (code 482910) through the built-in Telegram channel and log it in Inbox.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Button(
                        onClick = viewModel::sendTestRelay,
                        enabled = !uiState.isSendingTestRelay && !config.isDeviceRevoked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DarkNavyElevated,
                            contentColor = ElectricBlue,
                        ),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_test_relay_button"),
                    ) {
                        if (uiState.isSendingTestRelay) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ElectricBlue,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Send Test OTP to Telegram")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun MetricMiniTile(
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
