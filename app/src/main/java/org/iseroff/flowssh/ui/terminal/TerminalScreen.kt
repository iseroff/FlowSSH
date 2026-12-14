package org.iseroff.flowssh.ui.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.iseroff.flowssh.domain.model.TerminalConnectionState
import org.iseroff.flowssh.ui.components.ConnectionErrorCard
import org.iseroff.flowssh.ui.theme.LocalAppSettings
import org.iseroff.flowssh.ui.theme.LocalHapticsEnabled
import org.iseroff.flowssh.ui.theme.MonospaceBodyStyle
import org.iseroff.flowssh.ui.theme.StatusOnline
import org.iseroff.flowssh.ui.theme.StatusWarning
import org.iseroff.flowssh.ui.theme.TerminalFontFamily
import org.iseroff.flowssh.ui.theme.terminalPaletteFor
import kotlin.math.roundToInt

private data class TerminalAccessoryKey(
    val label: String,
    val isDanger: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun TerminalScreen(
    viewModel: TerminalViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val verticalScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    val density = LocalDensity.current
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val appSettings = LocalAppSettings.current
    val terminalPalette = terminalPaletteFor(appSettings.terminalTheme)
    val commandInputFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(uiState.renderedOutput.text.length) {
        verticalScrollState.animateScrollTo(verticalScrollState.maxValue)
    }

    LaunchedEffect(viewportSize, uiState.fontSizeSp) {
        if (viewportSize.width > 0 && viewportSize.height > 0) {
            val horizontalPadPx = with(density) { 24.dp.toPx() }
            val verticalPadPx = with(density) { 24.dp.toPx() }
            val usableWidth = (viewportSize.width - horizontalPadPx).toInt().coerceAtLeast(1)
            val usableHeight = (viewportSize.height - verticalPadPx).toInt().coerceAtLeast(1)
            val charWidthPx = with(density) { (uiState.fontSizeSp * 0.6f).sp.toPx() }
            val lineHeightPx = with(density) { (uiState.fontSizeSp * 1.35f).sp.toPx() }
            viewModel.onViewportResized(
                widthPx = usableWidth,
                heightPx = usableHeight,
                charWidthPx = charWidthPx,
                lineHeightPx = lineHeightPx
            )
        }
    }

    val isConnected = uiState.connectionState == TerminalConnectionState.CONNECTED
    val isConnecting = uiState.connectionState == TerminalConnectionState.CONNECTING

    val accessoryKeys = listOf(
        TerminalAccessoryKey("Tab") { viewModel.sendTab() },
        TerminalAccessoryKey("Ctrl+C", isDanger = true) { viewModel.sendControlSequence("\u0003") },
        TerminalAccessoryKey("Esc") { viewModel.sendControlSequence("\u001B") },
        TerminalAccessoryKey("↑") { viewModel.sendControlSequence("\u001B[A") },
        TerminalAccessoryKey("↓") { viewModel.sendControlSequence("\u001B[B") },
        TerminalAccessoryKey("/") { viewModel.appendSymbolToInput("/") },
        TerminalAccessoryKey("|") { viewModel.appendSymbolToInput("|") },
        TerminalAccessoryKey("-") { viewModel.appendSymbolToInput("-") },
        TerminalAccessoryKey("Ctrl+D") { viewModel.sendControlSequence("\u0004") },
        TerminalAccessoryKey("Ctrl+L") { viewModel.sendControlSequence("\u000C") }
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Session status strip with compact font zoom controls
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val (dotColor, statusDescription) = when (uiState.connectionState) {
                    TerminalConnectionState.CONNECTED -> StatusOnline to "PTY подключен"
                    TerminalConnectionState.CONNECTING -> StatusWarning to "Подключение PTY"
                    TerminalConnectionState.ERROR -> MaterialTheme.colorScheme.error to "Ошибка подключения PTY"
                    TerminalConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.outline to "PTY отключен"
                }
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                        .semantics { contentDescription = statusDescription }
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = viewModel::decreaseFontSize,
                        enabled = uiState.fontSizeSp > TerminalUiState.MIN_FONT_SIZE_SP,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Уменьшить шрифт",
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Text(
                        text = "${uiState.fontSizeSp.roundToInt()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )

                    IconButton(
                        onClick = viewModel::increaseFontSize,
                        enabled = uiState.fontSizeSp < TerminalUiState.MAX_FONT_SIZE_SP,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Увеличить шрифт",
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = viewModel::openHistorySheet,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "История команд",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = viewModel::clearTerminal,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = "Очистить экран терминала",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            if (isConnected || isConnecting) {
                                viewModel.disconnect()
                            } else {
                                viewModel.connect()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (isConnected || isConnecting) {
                                Icons.Rounded.LinkOff
                            } else {
                                Icons.Rounded.Link
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isConnected || isConnecting) "Откл." else "Подкл.",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        val terminalError = uiState.error
        if (terminalError != null) {
            ConnectionErrorCard(error = terminalError)
        }

        // Terminal output viewport with both vertical and horizontal scroll
        Surface(
            color = terminalPalette.background,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { viewportSize = it }
                .pointerInput(isConnected, hapticsEnabled) {
                    detectTapGestures(
                        onTap = {
                            if (isConnected) {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                commandInputFocusRequester.requestFocus()
                                keyboardController?.show()
                            }
                        }
                    )
                }
        ) {
            SelectionContainer {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScrollState)
                        .horizontalScroll(horizontalScrollState)
                        .padding(12.dp)
                ) {
                    if (uiState.renderedOutput.isEmpty()) {
                        Text(
                            text = if (isConnecting) {
                                "Инициализация интерактивной PTY-сессии..."
                            } else {
                                "Ожидание вывода терминала..."
                            },
                            style = MonospaceBodyStyle.copy(
                                fontSize = uiState.fontSizeSp.sp,
                                lineHeight = (uiState.fontSizeSp * 1.35f).sp
                            ),
                            color = terminalPalette.muted
                        )
                    } else {
                        Text(
                            text = uiState.renderedOutput,
                            softWrap = false,
                            style = MonospaceBodyStyle.copy(
                                fontSize = uiState.fontSizeSp.sp,
                                lineHeight = (uiState.fontSizeSp * 1.35f).sp
                            ),
                            color = terminalPalette.foreground
                        )
                    }
                }
            }
        }

        // Special characters accessory bar
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(accessoryKeys, key = { it.label }) { key ->
                Surface(
                    onClick = key.onClick,
                    enabled = isConnected,
                    shape = RoundedCornerShape(10.dp),
                    color = if (key.isDanger) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.height(38.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = key.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = TerminalFontFamily
                            ),
                            color = if (key.isDanger) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        // Command input row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = uiState.commandInput,
                onValueChange = viewModel::updateCommandInput,
                placeholder = {
                    Text(
                        text = when {
                            isConnected -> "Введите команду..."
                            isConnecting -> "Подключение..."
                            else -> "Сессия отключена"
                        }
                    )
                },
                singleLine = true,
                enabled = isConnected,
                textStyle = MonospaceBodyStyle,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = { viewModel.submitCommand() }
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(commandInputFocusRequester)
            )

            FilledIconButton(
                onClick = viewModel::submitCommand,
                enabled = isConnected,
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Отправить команду"
                )
            }
        }
    }

    if (uiState.isHistorySheetVisible) {
        CommandHistorySheet(
            items = uiState.historyItems,
            query = uiState.historyQuery,
            filter = uiState.historyFilter,
            onQueryChange = viewModel::updateHistoryQuery,
            onFilterChange = viewModel::selectHistoryFilter,
            onSelectCommand = viewModel::selectHistoryCommand,
            onDeleteItem = viewModel::deleteHistoryItem,
            onClearHistory = viewModel::clearHistory,
            onDismiss = viewModel::dismissHistorySheet
        )
    }
}
