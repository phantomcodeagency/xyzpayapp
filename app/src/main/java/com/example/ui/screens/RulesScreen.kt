package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.ForwardingFilterMode
import com.example.ui.RelayUiState
import com.example.ui.RelayViewModel
import com.example.ui.components.RelaySectionCard
import com.example.ui.components.relayTextFieldColors
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.DarkNavyElevated
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    uiState: RelayUiState,
    viewModel: RelayViewModel,
    isAdminUnlocked: Boolean,
    onOpenAdminLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = uiState.config
    val context = LocalContext.current
    var newKeyword by remember { mutableStateOf("") }
    var newBlockedSender by remember { mutableStateOf("") }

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
            // Admin Login Card inside Rules Section
            item {
                RelaySectionCard(
                    title = "Admin Login & Device Control",
                    icon = Icons.Default.AdminPanelSettings,
                    accentColor = NeonPurple,
                ) {
                    Text(
                        text = if (isAdminUnlocked) {
                            "Admin session verified. Open the Connected Devices Admin Panel to search phones by number or remove devices."
                        } else {
                            "Sign in with your Admin User ID, Password, and Security Question to view connected devices, search by phone number, and remove devices."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Button(
                        onClick = onOpenAdminLogin,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAdminUnlocked) ActiveEmerald else NeonPurple,
                            contentColor = if (isAdminUnlocked) DeepBlack else TextWhite,
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("open_admin_login_button"),
                    ) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isAdminUnlocked) "OPEN ADMIN PANEL" else "ADMIN LOGIN",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            // Forwarding Filter Mode
            item {
                RelaySectionCard(
                    title = "Forwarding Filter Mode",
                    icon = Icons.Default.FilterAlt,
                    accentColor = ElectricBlue,
                ) {
                    ForwardingFilterMode.entries.forEach { mode ->
                        val selected = config.filterMode == mode
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { viewModel.setFilterMode(mode) }
                                .testTag("filter_mode_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) ElectricBlue.copy(alpha = 0.12f) else DarkNavyElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) ElectricBlue else BorderSubtle,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { viewModel.setFilterMode(mode) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = ElectricBlue,
                                        unselectedColor = TextSecondary,
                                    ),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextWhite,
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }
                    }

                    if (config.filterMode == ForwardingFilterMode.KEYWORD_MATCH) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Matching Keywords",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newKeyword,
                                onValueChange = { newKeyword = it },
                                label = { Text("Add keyword (e.g. HDFC, OTP)") },
                                singleLine = true,
                                colors = relayTextFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_keyword_input"),
                            )
                            IconButton(
                                onClick = {
                                    viewModel.addKeyword(newKeyword)
                                    newKeyword = ""
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("add_keyword_button"),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add keyword", tint = ActiveEmerald)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            config.customKeywords.forEach { keyword ->
                                InputChip(
                                    selected = true,
                                    onClick = { viewModel.removeKeyword(keyword) },
                                    label = { Text(keyword) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove $keyword",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = DarkNavyElevated,
                                        selectedLabelColor = TextWhite,
                                        selectedTrailingIconColor = TextSecondary,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Blocked Senders
            item {
                RelaySectionCard(
                    title = "Blocked Senders (Exclusions)",
                    icon = Icons.Default.Block,
                    accentColor = ErrorCrimson,
                ) {
                    Text(
                        text = "Skip forwarding SMS from spam or promotional sender IDs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newBlockedSender,
                            onValueChange = { newBlockedSender = it },
                            label = { Text("Sender name or number") },
                            singleLine = true,
                            colors = relayTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("blocked_sender_input"),
                        )
                        IconButton(
                            onClick = {
                                viewModel.addBlockedSender(newBlockedSender)
                                newBlockedSender = ""
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_blocked_sender_button"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add blocked sender", tint = ErrorCrimson)
                        }
                    }
                    if (config.blockedSenders.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            config.blockedSenders.forEach { blocked ->
                                InputChip(
                                    selected = true,
                                    onClick = { viewModel.removeBlockedSender(blocked) },
                                    label = { Text(blocked) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Unblock $blocked",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = ErrorCrimson.copy(alpha = 0.14f),
                                        selectedLabelColor = TextWhite,
                                        selectedTrailingIconColor = ErrorCrimson,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Message Formatting & Background Reliability
            item {
                RelaySectionCard(
                    title = "Message Formatting & Reliability",
                    icon = Icons.Default.FormatListBulleted,
                    accentColor = ActiveEmerald,
                ) {
                    RuleToggleRow(
                        title = "Pin Extracted OTP at Top",
                        subtitle = "Highlights the 4–8 digit verification code for instant reading",
                        checked = config.pinOtpAtTop,
                        onCheckedChange = {
                            viewModel.updateFormattingAndBoot(
                                includeSenderId = config.includeSenderId,
                                includeSimTag = config.includeSimTag,
                                pinOtpAtTop = it,
                                autoStartOnBoot = config.autoStartOnBoot,
                            )
                        },
                        testTag = "toggle_pin_otp",
                    )
                    RuleToggleRow(
                        title = "Include Sender ID",
                        subtitle = "Attach the original sender number or short code",
                        checked = config.includeSenderId,
                        onCheckedChange = {
                            viewModel.updateFormattingAndBoot(
                                includeSenderId = it,
                                includeSimTag = config.includeSimTag,
                                pinOtpAtTop = config.pinOtpAtTop,
                                autoStartOnBoot = config.autoStartOnBoot,
                            )
                        },
                        testTag = "toggle_include_sender",
                    )
                    RuleToggleRow(
                        title = "Include SIM Number Tag",
                        subtitle = "Show which SIM number / slot received the SMS",
                        checked = config.includeSimTag,
                        onCheckedChange = {
                            viewModel.updateFormattingAndBoot(
                                includeSenderId = config.includeSenderId,
                                includeSimTag = it,
                                pinOtpAtTop = config.pinOtpAtTop,
                                autoStartOnBoot = config.autoStartOnBoot,
                            )
                        },
                        testTag = "toggle_include_sim",
                    )
                    RuleToggleRow(
                        title = "Auto-Resume on Reboot",
                        subtitle = "Restart the relay service automatically if the SIM phone reboots",
                        checked = config.autoStartOnBoot,
                        onCheckedChange = {
                            viewModel.updateFormattingAndBoot(
                                includeSenderId = config.includeSenderId,
                                includeSimTag = config.includeSimTag,
                                pinOtpAtTop = config.pinOtpAtTop,
                                autoStartOnBoot = it,
                            )
                        },
                        testTag = "toggle_auto_boot",
                    )
                }
            }

            // Battery Optimization Advice
            item {
                RelaySectionCard(
                    title = "24/7 Leave-At-Home Reliability",
                    icon = Icons.Default.BatteryChargingFull,
                    accentColor = WarningAmber,
                ) {
                    Text(
                        text = "For phones left at home, disable battery optimization for XYZ Gateway so Android does not pause background forwarding.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    },
                                )
                            }
                        },
                        border = BorderStroke(1.dp, WarningAmber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("battery_settings_button"),
                    ) {
                        Text("Open Battery Optimization Settings", color = WarningAmber)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun RuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextWhite,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DeepBlack,
                checkedTrackColor = ActiveEmerald,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
