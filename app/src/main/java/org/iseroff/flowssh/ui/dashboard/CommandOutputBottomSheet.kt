package org.iseroff.flowssh.ui.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.iseroff.flowssh.ui.components.ConnectionErrorCard
import org.iseroff.flowssh.ui.theme.MonospaceBodyStyle
import org.iseroff.flowssh.ui.theme.StatusOffline
import org.iseroff.flowssh.ui.theme.StatusOnline
import org.iseroff.flowssh.ui.theme.TerminalBackground
import org.iseroff.flowssh.ui.theme.TerminalForeground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandOutputBottomSheet(
    state: CommandSheetState,
    onDismiss: () -> Unit
) {
    if (state is CommandSheetState.Hidden) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    var outputFontSizeSp by rememberSaveable { mutableFloatStateOf(DEFAULT_OUTPUT_FONT_SIZE_SP) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000)
            copied = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state) {
                is CommandSheetState.Running -> {
                    Text(
                        text = state.command.title,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = state.command.command,
                        style = MonospaceBodyStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Выполнение команды по SSH...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is CommandSheetState.Error -> {
                    Text(
                        text = state.command.title,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = state.command.command,
                        style = MonospaceBodyStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ConnectionErrorCard(error = state.error)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(onClick = onDismiss, shape = RoundedCornerShape(14.dp)) {
                            Text("Закрыть")
                        }
                    }
                }

                is CommandSheetState.Result -> {
                    val result = state.result
                    val isSuccess = result.exitCode == 0

                    Text(
                        text = result.commandTitle,
                        style = MaterialTheme.typography.titleLarge
                    )

                    Text(
                        text = result.commandText,
                        style = MonospaceBodyStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = (if (isSuccess) StatusOnline else StatusOffline).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Код выхода: ${result.exitCode}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSuccess) StatusOnline else StatusOffline,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = "${result.durationMs} мс",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        outputFontSizeSp = (outputFontSizeSp - 1f)
                                            .coerceAtLeast(MIN_OUTPUT_FONT_SIZE_SP)
                                    },
                                    enabled = outputFontSizeSp > MIN_OUTPUT_FONT_SIZE_SP,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Уменьшить шрифт вывода",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        outputFontSizeSp = (outputFontSizeSp + 1f)
                                            .coerceAtMost(MAX_OUTPUT_FONT_SIZE_SP)
                                    },
                                    enabled = outputFontSizeSp < MAX_OUTPUT_FONT_SIZE_SP,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Увеличить шрифт вывода",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    val outputTextStyle = MonospaceBodyStyle.copy(
                        fontSize = outputFontSizeSp.sp,
                        lineHeight = (outputFontSizeSp * 1.38f).sp
                    )

                    Surface(
                        color = TerminalBackground,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 380.dp)
                    ) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val stdoutTrimmed = result.stdout.trimEnd()
                                val stderrTrimmed = result.stderr.trimEnd()

                                if (stdoutTrimmed.isNotEmpty()) {
                                    Text(
                                        text = stdoutTrimmed,
                                        style = outputTextStyle,
                                        color = TerminalForeground
                                    )
                                }

                                if (stderrTrimmed.isNotEmpty()) {
                                    Surface(
                                        color = StatusOffline.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Ошибки (stderr):",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StatusOffline
                                            )
                                            Text(
                                                text = stderrTrimmed,
                                                style = outputTextStyle,
                                                color = StatusOffline
                                            )
                                        }
                                    }
                                }

                                if (stdoutTrimmed.isEmpty() && stderrTrimmed.isEmpty()) {
                                    Text(
                                        text = "(Вывод отсутствует)",
                                        style = outputTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val combined = buildString {
                                    if (result.stdout.isNotBlank()) appendLine(result.stdout.trimEnd())
                                    if (result.stderr.isNotBlank()) {
                                        appendLine("[stderr]")
                                        appendLine(result.stderr.trimEnd())
                                    }
                                }.trim()
                                copyToClipboard(context, combined)
                                copied = true
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (copied) "Скопировано" else "Копировать")
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(0.7f)
                        ) {
                            Text("Закрыть")
                        }
                    }
                }

                CommandSheetState.Hidden -> Unit
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("FlowSSH Output", text))
}

private const val DEFAULT_OUTPUT_FONT_SIZE_SP = 12f
private const val MIN_OUTPUT_FONT_SIZE_SP = 8f
private const val MAX_OUTPUT_FONT_SIZE_SP = 22f
