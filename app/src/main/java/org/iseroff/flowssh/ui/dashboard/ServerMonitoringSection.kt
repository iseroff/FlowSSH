package org.iseroff.flowssh.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.iseroff.flowssh.domain.model.ContainerAction
import org.iseroff.flowssh.domain.model.ContainerEngine
import org.iseroff.flowssh.domain.model.ContainerInfo
import org.iseroff.flowssh.domain.model.ContainersStatus
import org.iseroff.flowssh.domain.model.ServicesStatus
import org.iseroff.flowssh.domain.model.SystemdServiceInfo
import org.iseroff.flowssh.ui.theme.MonospaceBodyStyle
import org.iseroff.flowssh.ui.theme.StatusOffline
import org.iseroff.flowssh.ui.theme.StatusOnline
import org.iseroff.flowssh.ui.theme.StatusWarning
import org.iseroff.flowssh.ui.theme.TerminalFontFamily

@Composable
fun ContainersSectionCard(
    status: ContainersStatus,
    busyTargetKey: String?,
    onAction: (ContainerEngine, ContainerInfo, ContainerAction) -> Unit,
    onViewLogs: (ContainerEngine, ContainerInfo) -> Unit
) {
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
            when (status) {
                is ContainersStatus.Unavailable -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Контейнеры",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Docker / Podman не обнаружен",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is ContainersStatus.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Контейнеры (${status.engine.displayName})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is ContainersStatus.Available -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Контейнеры (${status.engine.displayName})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "Запущено: ${status.runningCount} / ${status.containers.size}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (status.containers.isEmpty()) {
                        Text(
                            text = "Контейнеры не найдены",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            status.containers.forEachIndexed { index, container ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                ContainerRow(
                                    container = container,
                                    isBusy = busyTargetKey == ServerDashboardViewModel.containerBusyKey(container.id),
                                    onAction = { action -> onAction(status.engine, container, action) },
                                    onViewLogs = { onViewLogs(status.engine, container) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContainerRow(
    container: ContainerInfo,
    isBusy: Boolean,
    onAction: (ContainerAction) -> Unit,
    onViewLogs: () -> Unit
) {
    var menuExpanded by remember(container.id) { mutableStateOf(false) }

    val statusColor = when {
        container.isRunning -> StatusOnline
        container.state.contains("paused", ignoreCase = true) ||
            container.state.contains("restarting", ignoreCase = true) -> StatusWarning
        container.state.contains("dead", ignoreCase = true) ||
            container.state.contains("exited", ignoreCase = true) -> StatusOffline
        else -> MaterialTheme.colorScheme.outline
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(statusColor)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = container.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = container.image,
                style = MonospaceBodyStyle.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = container.status,
                style = MaterialTheme.typography.bodySmall,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(20.dp),
                strokeWidth = 2.dp
            )
        } else {
            IconButton(
                onClick = onViewLogs,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = "Логи контейнера ${container.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Управление контейнером"
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (!container.isRunning) {
                        DropdownMenuItem(
                            text = { Text(ContainerAction.START.label) },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAction(ContainerAction.START)
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text(ContainerAction.STOP.label) },
                            leadingIcon = { Icon(Icons.Rounded.Stop, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAction(ContainerAction.STOP)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(ContainerAction.RESTART.label) },
                        leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onAction(ContainerAction.RESTART)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SystemdServicesSectionCard(
    status: ServicesStatus,
    searchQuery: String,
    busyTargetKey: String?,
    onSearchChange: (String) -> Unit,
    onRestart: (SystemdServiceInfo) -> Unit,
    onViewLogs: (SystemdServiceInfo) -> Unit
) {
    var showAll by remember { mutableStateOf(false) }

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
            when (status) {
                is ServicesStatus.Unavailable -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SettingsSuggest,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Сервисы (systemd)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "systemd не обнаружен",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is ServicesStatus.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SettingsSuggest,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Сервисы (systemd)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is ServicesStatus.Available -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SettingsSuggest,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Сервисы (systemd)",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = StatusOnline.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Активно: ${status.activeCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusOnline,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            if (status.failedCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = "Сбои: ${status.failedCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (status.services.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Поиск сервиса...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Сбросить поиск",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val filtered = remember(status.services, searchQuery) {
                        val q = searchQuery.trim()
                        if (q.isEmpty()) {
                            status.services
                        } else {
                            status.services.filter {
                                it.unitName.contains(q, ignoreCase = true) ||
                                    it.description.contains(q, ignoreCase = true)
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "Сервисы не найдены"
                            } else {
                                "Совпадений не найдено"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val visibleServices = if (searchQuery.isNotBlank() || showAll) {
                            filtered
                        } else {
                            filtered.take(DEFAULT_VISIBLE_SERVICES)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibleServices.forEachIndexed { index, service ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                SystemdServiceRow(
                                    service = service,
                                    isBusy = busyTargetKey == ServerDashboardViewModel.serviceBusyKey(service.unitName),
                                    onRestart = { onRestart(service) },
                                    onViewLogs = { onViewLogs(service) }
                                )
                            }
                        }

                        if (searchQuery.isBlank() && filtered.size > DEFAULT_VISIBLE_SERVICES) {
                            TextButton(
                                onClick = { showAll = !showAll },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = if (showAll) {
                                        Icons.Rounded.ExpandLess
                                    } else {
                                        Icons.Rounded.ExpandMore
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (showAll) {
                                        "Свернуть"
                                    } else {
                                        "Показать все (${filtered.size})"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemdServiceRow(
    service: SystemdServiceInfo,
    isBusy: Boolean,
    onRestart: () -> Unit,
    onViewLogs: () -> Unit
) {
    val dotColor = when {
        service.isFailed -> StatusOffline
        service.isRunning -> StatusOnline
        service.isActive -> StatusWarning
        else -> MaterialTheme.colorScheme.outline
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = service.unitName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = TerminalFontFamily
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = dotColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${service.activeState}/${service.subState}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = dotColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (service.description.isNotBlank()) {
                Text(
                    text = service.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(20.dp),
                strokeWidth = 2.dp
            )
        } else {
            IconButton(
                onClick = onViewLogs,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = "Логи сервиса ${service.unitName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onRestart,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Перезапустить ${service.unitName}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ActionConfirmationDialog(
    confirmation: PendingActionConfirmation?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    if (confirmation == null) return

    val (title, message, confirmLabel) = when (confirmation) {
        is PendingActionConfirmation.ContainerActionConfirm -> Triple(
            "${confirmation.action.label} контейнер?",
            "Контейнер «${confirmation.container.name}» (${confirmation.engine.displayName}) будет " +
                if (confirmation.action == ContainerAction.STOP) "остановлен." else "перезапущен.",
            confirmation.action.label
        )

        is PendingActionConfirmation.ServiceRestartConfirm -> Triple(
            "Перезапустить сервис?",
            "Юнит «${confirmation.service.fullUnitName}» будет перезапущен через systemctl restart.",
            "Перезапустить"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

private const val DEFAULT_VISIBLE_SERVICES = 8
