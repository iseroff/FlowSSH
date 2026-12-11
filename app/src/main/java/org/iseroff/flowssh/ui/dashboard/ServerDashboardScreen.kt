package org.iseroff.flowssh.ui.dashboard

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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.model.ServerMetrics
import org.iseroff.flowssh.ui.components.ConnectionErrorCard
import org.iseroff.flowssh.ui.theme.MonospaceBodyStyle
import org.iseroff.flowssh.ui.theme.StatusOffline
import org.iseroff.flowssh.ui.theme.StatusOnline
import org.iseroff.flowssh.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerDashboardScreen(
    viewModel: ServerDashboardViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = uiState.isLoadingMetrics,
            onRefresh = viewModel::refreshMetrics,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val metricsError = uiState.metricsError
                if (metricsError != null) {
                    item(key = "error_banner") {
                        ConnectionErrorCard(
                            error = metricsError,
                            onRetry = viewModel::refreshMetrics
                        )
                    }
                }

                val metrics = uiState.metrics
                if (metrics != null) {
                    item(key = "metrics_cpu") {
                        CpuLoadCard(metrics = metrics)
                    }
                    item(key = "metrics_ram_disk") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RamCard(
                                metrics = metrics,
                                modifier = Modifier.weight(1f)
                            )
                            DiskCard(
                                metrics = metrics,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item(key = "metrics_uptime") {
                        UptimeCard(metrics = metrics)
                    }
                } else if (uiState.isLoadingMetrics) {
                    item(key = "metrics_loading") {
                        ElevatedCard(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Сбор метрик по SSH...",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "Выполняется чтение /proc/loadavg, free -m, df -h / и uptime -p",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                val containersStatus = uiState.containersStatus
                if (containersStatus != null) {
                    item(key = "containers_section") {
                        ContainersSectionCard(
                            status = containersStatus,
                            busyTargetKey = uiState.busyTargetKey,
                            onAction = viewModel::requestContainerAction,
                            onViewLogs = viewModel::openContainerLogs
                        )
                    }
                }

                val servicesStatus = uiState.servicesStatus
                if (servicesStatus != null) {
                    item(key = "services_section") {
                        SystemdServicesSectionCard(
                            status = servicesStatus,
                            searchQuery = uiState.serviceSearchQuery,
                            busyTargetKey = uiState.busyTargetKey,
                            onSearchChange = viewModel::updateServiceSearchQuery,
                            onRestart = viewModel::requestServiceRestart,
                            onViewLogs = viewModel::openServiceLogs
                        )
                    }
                }

                item(key = "quick_commands_header") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Быстрые команды",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Нажмите на карточку для запуска по SSH",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FilledTonalButton(
                            onClick = viewModel::openAddCommandDialog,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.wrapContentWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Добавить",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                items(
                    items = uiState.quickCommands,
                    key = { it.id }
                ) { command ->
                    QuickCommandCard(
                        command = command,
                        onRun = { viewModel.executeQuickCommand(command) },
                        onDelete = { viewModel.deleteQuickCommand(command) }
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    ActionConfirmationDialog(
        confirmation = uiState.pendingConfirmation,
        onDismiss = viewModel::dismissConfirmation,
        onConfirm = viewModel::confirmPendingAction
    )

    CommandOutputBottomSheet(
        state = uiState.commandSheetState,
        onDismiss = viewModel::dismissCommandSheet
    )

    AddQuickCommandDialog(
        state = uiState.addCommandDialog,
        onDismiss = viewModel::dismissAddCommandDialog,
        onUpdate = viewModel::updateAddCommandDialog,
        onSave = viewModel::saveQuickCommand
    )
}

@Composable
private fun CpuLoadCard(metrics: ServerMetrics) {
    val loadColor = progressColorForRatio(metrics.cpuLoadRatio)
    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricHeaderRow(
                icon = Icons.Rounded.Speed,
                title = "Нагрузка CPU",
                badgeText = "Ядер: ${metrics.cpuCores}",
                accentColor = MaterialTheme.colorScheme.primary
            )

            LinearProgressIndicator(
                progress = { metrics.cpuLoadRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = loadColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LoadColumn(
                    label = "1 мин",
                    value = formatLoadPercent(metrics.cpuLoad1m, metrics.cpuCores)
                )
                LoadColumn(
                    label = "5 мин",
                    value = formatLoadPercent(metrics.cpuLoad5m, metrics.cpuCores)
                )
                LoadColumn(
                    label = "15 мин",
                    value = formatLoadPercent(metrics.cpuLoad15m, metrics.cpuCores)
                )
            }
        }
    }
}

@Composable
private fun LoadColumn(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun RamCard(
    metrics: ServerMetrics,
    modifier: Modifier = Modifier
) {
    val pct = (metrics.ramPercent * 100f).roundToInt()
    val barColor = progressColorForRatio(metrics.ramPercent)

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricHeaderRow(
                icon = Icons.Rounded.Memory,
                title = "Память",
                badgeText = "$pct%",
                accentColor = MaterialTheme.colorScheme.secondary
            )

            LinearProgressIndicator(
                progress = { metrics.ramPercent },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            Text(
                text = "${metrics.ramUsedMb} / ${metrics.ramTotalMb} МБ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DiskCard(
    metrics: ServerMetrics,
    modifier: Modifier = Modifier
) {
    val pct = (metrics.diskPercent * 100f).roundToInt()
    val barColor = progressColorForRatio(metrics.diskPercent)

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricHeaderRow(
                icon = Icons.Rounded.Storage,
                title = "Диск ${metrics.diskMountPoint}",
                badgeText = "$pct%",
                accentColor = MaterialTheme.colorScheme.tertiary
            )

            LinearProgressIndicator(
                progress = { metrics.diskPercent },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            Text(
                text = "${metrics.diskUsed} / ${metrics.diskTotal}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UptimeCard(metrics: ServerMetrics) {
    val formattedTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        .format(Date(metrics.collectedAtMillis))

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Время работы (Uptime)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = metrics.uptimeText,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Хост: ${metrics.hostname} • Обновлено в $formattedTime",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricHeaderRow(
    icon: ImageVector,
    title: String,
    badgeText: String,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun QuickCommandCard(
    command: QuickCommand,
    onRun: () -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(
        onClick = onRun,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = command.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = command.command,
                    style = MonospaceBodyStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onRun) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Выполнить команду",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить команду",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun progressColorForRatio(ratio: Float): Color = when {
    ratio >= 0.85f -> StatusOffline
    ratio >= 0.65f -> StatusWarning
    else -> StatusOnline
}

private fun formatLoadPercent(load: Float, cores: Int): String {
    val percent = ((load / cores.coerceAtLeast(1).toFloat()) * 100f)
        .roundToInt()
        .coerceAtLeast(0)
    return "$percent%"
}
