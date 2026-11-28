package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ForwardedMessageEntity
import com.example.domain.DeliveryStatus
import com.example.domain.ElapsedTimeFormatter
import com.example.ui.LogFilterChip
import com.example.ui.RelayUiState
import com.example.ui.RelayViewModel
import com.example.ui.components.relayTextFieldColors
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.DarkNavyElevated
import com.example.ui.theme.DarkNavySurface
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber

@Composable
fun LogsScreen(
    uiState: RelayUiState,
    viewModel: RelayViewModel,
    onOtpCopied: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Forwarded Inbox",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhite,
                    )
                    Text(
                        text = "${uiState.allMessages.size} recorded messages",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                if (uiState.allMessages.isNotEmpty()) {
                    TextButton(
                        onClick = viewModel::clearLogs,
                        modifier = Modifier.testTag("clear_logs_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear history",
                            tint = ErrorCrimson,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", color = ErrorCrimson)
                    }
                }
            }

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text("Search sender, OTP code, or text...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search logs",
                        tint = TextMuted,
                    )
                },
                singleLine = true,
                colors = relayTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("logs_search_input"),
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(LogFilterChip.entries) { chip ->
                    FilterChip(
                        selected = uiState.logFilter == chip,
                        onClick = { viewModel.setLogFilter(chip) },
                        label = { Text(chip.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue,
                            labelColor = TextSecondary,
                        ),
                        modifier = Modifier.testTag("log_filter_${chip.name.lowercase()}"),
                    )
                }
            }

            if (uiState.filteredMessages.isEmpty()) {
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
                            imageVector = Icons.Default.MarkEmailRead,
                            contentDescription = null,
                            tint = ElectricBlue.copy(alpha = 0.6f),
                            modifier = Modifier.size(56.dp),
                        )
                        Text(
                            text = if (uiState.allMessages.isEmpty()) {
                                "No Forwarded SMS Yet"
                            } else {
                                "No Matching Messages"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite,
                        )
                        Text(
                            text = if (uiState.allMessages.isEmpty()) {
                                "Activate Relay on the first tab or tap 'Send Test OTP Relay' to see incoming OTPs and delivery logs here."
                            } else {
                                "Try switching filters or clearing your search query."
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
                    items(uiState.filteredMessages, key = { it.id }) { item ->
                        ForwardedMessageCard(
                            item = item,
                            onOtpCopied = onOtpCopied,
                            onRetry = { viewModel.retryMessage(item.id) },
                            onDelete = { viewModel.deleteMessage(item.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ForwardedMessageCard(
    item: ForwardedMessageEntity,
    onOtpCopied: (String) -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val statusColor = when (item.deliveryStatus) {
        DeliveryStatus.FORWARDED -> ActiveEmerald
        DeliveryStatus.FAILED -> ErrorCrimson
        DeliveryStatus.FILTERED -> TextMuted
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = DarkNavySurface,
        border = BorderStroke(1.dp, BorderSubtle),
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
                    Text(
                        text = item.sender,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextWhite,
                    )
                    Text(
                        text = "${ElapsedTimeFormatter.formatDateTime(item.receivedAtMillis)} • ${item.simNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = item.deliveryStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (!item.extractedOtp.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(item.extractedOtp))
                            onOtpCopied(item.extractedOtp)
                        }
                        .testTag("copy_otp_${item.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = ElectricBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "OTP: ${item.extractedOtp}",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricBlue,
                            fontWeight = FontWeight.Bold,
                        )
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy OTP",
                            tint = ElectricBlue,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Text(
                text = item.body,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.telegramDelivered) ChannelPill("Telegram ✓", ElectricBlue)
            }

            if (!item.errorDetail.isNullOrBlank()) {
                Text(
                    text = item.errorDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.deliveryStatus == DeliveryStatus.FILTERED) TextMuted else ErrorCrimson,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.deliveryStatus == DeliveryStatus.FAILED) {
                    OutlinedButton(
                        onClick = onRetry,
                        border = BorderStroke(1.dp, ElectricBlue),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("retry_message_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry",
                            tint = ElectricBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry", color = ElectricBlue)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_message_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete log entry",
                        tint = TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelPill(label: String, tint: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(DarkNavyElevated)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}
