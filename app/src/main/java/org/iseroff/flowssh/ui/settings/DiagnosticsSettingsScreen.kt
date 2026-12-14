package org.iseroff.flowssh.ui.settings

import android.content.ClipData
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.iseroff.flowssh.data.diagnostics.AppLogger
import org.iseroff.flowssh.domain.model.AppLogLevel
import org.iseroff.flowssh.domain.model.AppSettings
import org.iseroff.flowssh.domain.repository.SettingsRepository

@Composable
fun DiagnosticsSettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var logSizeBytes by remember { mutableLongStateOf(0L) }
    var isBusy by remember { mutableStateOf(false) }

    LaunchedEffect(settings.loggingEnabled, settings.logLevel) {
        logSizeBytes = withContext(Dispatchers.IO) {
            AppLogger.getLogSizeBytes()
        }
    }

    ExpressiveSubScreenScaffold(
        title = "Диагностика и логи",
        onNavigateBack = onNavigateBack,
        snackbarHostState = snackbarHostState
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "sec_logging_toggle") {
                ExpressiveSectionLabel(text = "Сбор логов")
            }

            item(key = "logging_switch_card") {
                ExpressiveGroupedCard(
                    index = 0,
                    count = 1,
                    onClick = {
                        val next = !settings.loggingEnabled
                        settingsRepository.setLoggingEnabled(next)
                        if (next) {
                            AppLogger.configure(true, settings.logLevel)
                            AppLogger.i("Diagnostics", "Diagnostic logging enabled (level=${settings.logLevel.name})")
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Запись диагностического лога",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Кольцевой буфер до ~512 КБ с автоматическим скрытием паролей и приватных ключей",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ExpressiveIconSwitch(
                            checked = settings.loggingEnabled,
                            onCheckedChange = { next ->
                                settingsRepository.setLoggingEnabled(next)
                                if (next) {
                                    AppLogger.configure(true, settings.logLevel)
                                    AppLogger.i("Diagnostics", "Diagnostic logging enabled (level=${settings.logLevel.name})")
                                }
                            }
                        )
                    }
                }
            }

            item(key = "sec_log_level") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "Уровень детализации")
            }

            val levels = AppLogLevel.entries
            items(levels.size, key = { levels[it].name }) { index ->
                val level = levels[index]
                val selected = settings.logLevel == level
                val enabled = settings.loggingEnabled

                ExpressiveGroupedCard(
                    index = index,
                    count = levels.size,
                    onClick = if (enabled) {
                        {
                            settingsRepository.setLogLevel(level)
                            AppLogger.configure(true, level)
                            AppLogger.i("Diagnostics", "Log level switched to ${level.name}")
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.alpha(if (enabled) 1f else 0.5f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = level.labelRu,
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (level == AppLogLevel.DEBUG) {
                                Text(
                                    text = "Включает низкоуровневый протокол JSch (рекомендуется только для отладки)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(visible = selected) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Выбран",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "sec_log_file") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "Файл журнала")
            }

            item(key = "log_size_card") {
                ExpressiveGroupedCard(index = 0, count = 3) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.BugReport,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Текущий размер лога",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = formatLogSize(logSizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "share_log_card") {
                ExpressiveGroupedCard(
                    index = 1,
                    count = 3,
                    onClick = if (!isBusy) {
                        {
                            coroutineScope.launch {
                                isBusy = true
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val exportFile = AppLogger.exportLogFile(context)
                                        FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            exportFile
                                        ) to exportFile.name
                                    }
                                }
                                isBusy = false
                                result.onSuccess { (uri, fileName) ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "FlowSSH Bugreport: $fileName")
                                        clipData = ClipData.newRawUri(fileName, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Отправить диагностический лог")
                                        )
                                    }.onFailure {
                                        snackbarHostState.showSnackbar("Не найдено приложение для отправки файла")
                                    }
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(
                                        err.localizedMessage ?: "Не удалось подготовить файл лога"
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Отправить логи",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Сформировать bugreport с данными устройства и отправить",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "clear_log_card") {
                ExpressiveGroupedCard(
                    index = 2,
                    count = 3,
                    onClick = if (!isBusy) {
                        {
                            coroutineScope.launch {
                                isBusy = true
                                withContext(Dispatchers.IO) {
                                    AppLogger.clearLogs()
                                }
                                logSizeBytes = 0L
                                isBusy = false
                                snackbarHostState.showSnackbar("Лог очищен")
                            }
                        }
                    } else {
                        null
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Очистить лог",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Удалить накопленные записи перед воспроизведением ошибки",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "diagnostics_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private fun formatLogSize(bytes: Long): String {
    if (bytes <= 0L) return "Лог пуст"
    if (bytes < 1024L) return "< 1 КБ"
    val kb = bytes / 1024.0
    if (kb < 1024.0) {
        return "${kb.toInt().coerceAtLeast(1)} КБ"
    }
    val mb = kb / 1024.0
    return String.format("%.1f МБ", mb)
}
