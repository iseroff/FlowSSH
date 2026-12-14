package org.iseroff.flowssh.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.iseroff.flowssh.BuildConfig
import org.iseroff.flowssh.data.updater.UpdateCheckResult
import org.iseroff.flowssh.data.updater.UpdateDownloadState
import org.iseroff.flowssh.domain.model.AppAccentColor
import org.iseroff.flowssh.domain.model.AppSettings
import org.iseroff.flowssh.domain.model.MotionStyle
import org.iseroff.flowssh.domain.model.TerminalTheme
import org.iseroff.flowssh.domain.model.ThemeMode
import org.iseroff.flowssh.domain.repository.SettingsRepository
import org.iseroff.flowssh.ui.hosts.ExportProfilesDialog
import org.iseroff.flowssh.ui.hosts.ImportPasswordDialog
import org.iseroff.flowssh.ui.theme.LocalAppMotion
import org.iseroff.flowssh.ui.theme.LocalHapticsEnabled
import org.iseroff.flowssh.ui.theme.TerminalFontFamily
import org.iseroff.flowssh.ui.theme.colorSchemeForAccent
import org.iseroff.flowssh.ui.theme.terminalPaletteFor
import kotlin.math.roundToInt

private const val GITHUB_AUTHOR_URL = "https://github.com/iseroff"
private const val GITHUB_REPO_URL = "https://github.com/iseroff/FlowSSH"
private const val TERMINAL_PREVIEW_MIN_SP = 10
private const val TERMINAL_PREVIEW_MAX_SP = 18

@Composable
fun AppearanceSettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    onNavigateBack: () -> Unit
) {
    val motion = LocalAppMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    ExpressiveSubScreenScaffold(
        title = "Внешний вид",
        onNavigateBack = onNavigateBack
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "sec_theme") {
                ExpressiveSectionLabel(text = "Оформление")
            }

            item(key = "theme_mode_card") {
                ExpressiveGroupedCard(index = 0, count = 2) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Тема оформления",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                MorphingOptionPill(
                                    label = mode.labelRu,
                                    selected = settings.themeMode == mode,
                                    onClick = {
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        settingsRepository.setThemeMode(mode)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "amoled_card") {
                ExpressiveGroupedCard(
                    index = 1,
                    count = 2,
                    onClick = { settingsRepository.setAmoledBlack(!settings.amoledBlack) }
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
                                text = "AMOLED чёрный",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Чистый фон #000000 для OLED-экранов в тёмной теме",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ExpressiveIconSwitch(
                            checked = settings.amoledBlack,
                            onCheckedChange = settingsRepository::setAmoledBlack
                        )
                    }
                }
            }

            item(key = "sec_accent") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "Акцентный цвет")
            }

            item(key = "accent_palette_card") {
                ExpressiveGroupedCard(index = 0, count = 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(AppAccentColor.entries, key = { it.name }) { accent ->
                            AccentSwatchItem(
                                accent = accent,
                                selected = settings.accentColor == accent,
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    settingsRepository.setAccentColor(accent)
                                },
                                cornerSpring = motion.spatialDpSpring
                            )
                        }
                    }
                }
            }

            item(key = "sec_motion") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "Физика и отклик")
            }

            item(key = "motion_style_card") {
                ExpressiveGroupedCard(index = 0, count = 2) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Характер анимаций",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = when (settings.motionStyle) {
                                    MotionStyle.EXPRESSIVE -> "Пружинная физика Material 3 Expressive с лёгким отскоком"
                                    MotionStyle.STANDARD -> "Плавные переходы без отскока"
                                    MotionStyle.REDUCED -> "Минимум анимаций для быстрого отклика"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                MotionStyle.EXPRESSIVE to "Expressive",
                                MotionStyle.STANDARD to "Стандарт",
                                MotionStyle.REDUCED to "Минимум"
                            ).forEach { (style, shortLabel) ->
                                MorphingOptionPill(
                                    label = shortLabel,
                                    selected = settings.motionStyle == style,
                                    onClick = {
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        settingsRepository.setMotionStyle(style)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "haptics_card") {
                ExpressiveGroupedCard(
                    index = 1,
                    count = 2,
                    onClick = { settingsRepository.setHapticsEnabled(!settings.hapticsEnabled) }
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
                                text = "Тактильный отклик (Haptics)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Лёгкая вибрация при нажатиях и переключениях",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ExpressiveIconSwitch(
                            checked = settings.hapticsEnabled,
                            onCheckedChange = settingsRepository::setHapticsEnabled
                        )
                    }
                }
            }

            item(key = "appearance_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MorphingOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalAppMotion.current
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 24.dp else 12.dp,
        animationSpec = motion.spatialDpSpring,
        label = "pill_corner"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = motion.effectsColorSpring,
        label = "pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motion.effectsColorSpring,
        label = "pill_fg"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            AnimatedVisibility(visible = selected) {
                Row {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccentSwatchItem(
    accent: AppAccentColor,
    selected: Boolean,
    onClick: () -> Unit,
    cornerSpring: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.Dp>
) {
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 14.dp else 28.dp,
        animationSpec = cornerSpring,
        label = "swatch_corner"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.5.dp else 0.dp,
        animationSpec = cornerSpring,
        label = "swatch_border"
    )
    val shape = RoundedCornerShape(cornerRadius)

    val swatchModifier = if (accent == AppAccentColor.MONET) {
        Modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF2DD4BF),
                    Color(0xFF818CF8),
                    Color(0xFFF472B6),
                    Color(0xFFFBBF24)
                )
            ),
            shape = shape
        )
    } else {
        val solidColor = colorSchemeForAccent(accent, darkTheme = true).primary
        Modifier.background(color = solidColor, shape = shape)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(shape)
                .then(swatchModifier)
                .then(
                    if (borderWidth > 0.dp) {
                        Modifier.border(
                            width = borderWidth,
                            color = MaterialTheme.colorScheme.onSurface,
                            shape = shape
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Text(
            text = accent.labelRu,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun TerminalSettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    onNavigateBack: () -> Unit
) {
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val currentFontSize = settings.defaultTerminalFontSizeSp.coerceIn(
        TERMINAL_PREVIEW_MIN_SP,
        TERMINAL_PREVIEW_MAX_SP
    )

    ExpressiveSubScreenScaffold(
        title = "Терминал",
        onNavigateBack = onNavigateBack
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "sec_preview") {
                ExpressiveSectionLabel(text = "Предпросмотр")
            }

            item(key = "terminal_preview_card") {
                TerminalMiniPreview(
                    theme = settings.terminalTheme,
                    fontSizeSp = currentFontSize
                )
            }

            item(key = "sec_font_size") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "Размер шрифта по умолчанию")
            }

            item(key = "font_size_card") {
                ExpressiveGroupedCard(index = 0, count = 1) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Кегль консоли",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Диапазон: $TERMINAL_PREVIEW_MIN_SP–$TERMINAL_PREVIEW_MAX_SP sp",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "$currentFontSize sp",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Slider(
                            value = currentFontSize.toFloat(),
                            onValueChange = { raw ->
                                val next = raw.roundToInt()
                                if (next != currentFontSize) {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    settingsRepository.setDefaultTerminalFontSizeSp(next)
                                }
                            },
                            valueRange = TERMINAL_PREVIEW_MIN_SP.toFloat()..TERMINAL_PREVIEW_MAX_SP.toFloat(),
                            steps = TERMINAL_PREVIEW_MAX_SP - TERMINAL_PREVIEW_MIN_SP - 1
                        )
                    }
                }
            }

            item(key = "sec_palette") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "Палитра терминала")
            }

            val themes = TerminalTheme.entries
            items(themes.size, key = { themes[it].name }) { index ->
                val theme = themes[index]
                val palette = terminalPaletteFor(theme)
                val selected = settings.terminalTheme == theme

                ExpressiveGroupedCard(
                    index = index,
                    count = themes.size,
                    onClick = { settingsRepository.setTerminalTheme(theme) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Mini color swatch representing console background + foreground + muted
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.background)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(palette.foreground)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(palette.muted)
                                )
                            }
                        }

                        Text(
                            text = theme.labelRu,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )

                        AnimatedVisibility(visible = selected) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Выбрана",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "terminal_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TerminalMiniPreview(
    theme: TerminalTheme,
    fontSizeSp: Int
) {
    val motion = LocalAppMotion.current
    val palette = terminalPaletteFor(theme)
    val bgColor by animateColorAsState(
        targetValue = palette.background,
        animationSpec = motion.effectsColorSpring,
        label = "preview_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = palette.foreground,
        animationSpec = motion.effectsColorSpring,
        label = "preview_fg"
    )
    val mutedColor by animateColorAsState(
        targetValue = palette.muted,
        animationSpec = motion.effectsColorSpring,
        label = "preview_muted"
    )

    val isLightPalette = theme == TerminalTheme.LIGHT
    val promptAccent = if (isLightPalette) Color(0xFF059669) else Color(0xFF34D399)
    val infoAccent = if (isLightPalette) Color(0xFF0284C7) else Color(0xFF38BDF8)
    val warnAccent = if (isLightPalette) Color(0xFFD97706) else Color(0xFFFBBF24)

    val previewText = remember(fgColor, mutedColor, promptAccent, infoAccent, warnAccent) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = promptAccent, fontWeight = FontWeight.Medium)) {
                append("root@flowssh")
            }
            withStyle(SpanStyle(color = mutedColor)) { append(":") }
            withStyle(SpanStyle(color = infoAccent, fontWeight = FontWeight.Medium)) { append("~") }
            withStyle(SpanStyle(color = fgColor)) { append("# htop\n") }
            withStyle(SpanStyle(color = infoAccent)) { append("CPU ") }
            withStyle(SpanStyle(color = promptAccent)) { append("[||||||||||      28.4%] ") }
            withStyle(SpanStyle(color = warnAccent)) { append("Mem 1.4G/4.0G\n") }
            withStyle(SpanStyle(color = mutedColor)) { append("PID   USER   CPU%  MEM%  COMMAND\n") }
            withStyle(SpanStyle(color = fgColor)) {
                append("1042  root    2.1   1.4  sshd: root@pts/0\n")
                append("2189  nginx   0.8   0.6  nginx: worker")
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .height(175.dp)
            .clipToBounds()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                )
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B))
                )
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF10B981))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "pts/0 · ${theme.labelRu}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = TerminalFontFamily),
                    color = mutedColor
                )
            }

            Text(
                text = previewText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = TerminalFontFamily,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.38f).sp
                )
            )
        }
    }
}

@Composable
fun DataSettingsScreen(
    viewModel: DataSettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val createExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) {
            viewModel.clearPendingExport()
            return@rememberLauncherForActivityResult
        }
        viewModel.writePendingExportTo { json ->
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Не удалось открыть файл для записи")
            stream.bufferedWriter().use { it.write(json) }
        }
    }

    val openImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()
                ?.use { it.readText() }
            if (content == null) {
                viewModel.reportTransferError("Не удалось прочитать выбранный файл")
            } else {
                viewModel.handleImportedJson(content)
            }
        } catch (e: Exception) {
            viewModel.reportTransferError(
                "Ошибка чтения файла: ${e.localizedMessage ?: "неизвестный сбой"}"
            )
        }
    }

    ExpressiveSubScreenScaffold(
        title = "Данные и бэкапы",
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
            item(key = "sec_backup") {
                ExpressiveSectionLabel(text = "Резервное копирование профилей")
            }

            item(key = "export_card") {
                ExpressiveActionRowCard(
                    index = 0,
                    count = 2,
                    icon = Icons.Rounded.UploadFile,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Экспорт профилей",
                    subtitle = "Сохранить серверы (${uiState.hostCount}) в JSON с шифрованием AES-GCM",
                    onClick = viewModel::openExportDialog
                )
            }

            item(key = "import_card") {
                ExpressiveActionRowCard(
                    index = 1,
                    count = 2,
                    icon = Icons.Rounded.Download,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Импорт профилей",
                    subtitle = "Загрузить профили серверов из JSON-файла",
                    onClick = {
                        openImportLauncher.launch(
                            arrayOf("application/json", "text/plain", "*/*")
                        )
                    }
                )
            }

            item(key = "sec_history") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "История терминала")
            }

            item(key = "clear_history_card") {
                ExpressiveActionRowCard(
                    index = 0,
                    count = 1,
                    icon = Icons.Rounded.DeleteSweep,
                    iconContainerColor = MaterialTheme.colorScheme.errorContainer,
                    iconTint = MaterialTheme.colorScheme.onErrorContainer,
                    title = "Очистить историю команд",
                    subtitle = "Удалить сохранённые команды для всех серверов",
                    onClick = viewModel::requestClearHistory
                )
            }
        }
    }

    if (uiState.transferState.showExportDialog) {
        ExportProfilesDialog(
            isBusy = uiState.transferState.isBusy,
            onDismiss = viewModel::dismissExportDialog,
            onConfirm = { options ->
                viewModel.prepareExport(options) { suggestedFileName ->
                    createExportLauncher.launch(suggestedFileName)
                }
            }
        )
    }

    if (uiState.transferState.pendingEncryptedImportJson != null) {
        ImportPasswordDialog(
            errorMessage = uiState.transferState.importPasswordError,
            isBusy = uiState.transferState.isBusy,
            onDismiss = viewModel::dismissEncryptedImportDialog,
            onConfirm = viewModel::confirmEncryptedImport
        )
    }

    if (uiState.showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissClearHistoryDialog,
            title = { Text("Очистить историю команд?") },
            text = {
                Text(
                    "Все сохранённые команды PTY-терминала для всех серверов будут удалены без возможности восстановления."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmClearHistory,
                    enabled = !uiState.isClearingHistory
                ) {
                    Text("Очистить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissClearHistoryDialog,
                    enabled = !uiState.isClearingHistory
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
private fun ExpressiveActionRowCard(
    index: Int,
    count: Int,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    ExpressiveGroupedCard(index = index, count = count, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = iconContainerColor,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AboutSettingsScreen(
    updateViewModel: AboutUpdateViewModel,
    onNavigateBack: () -> Unit,
    onOpenDocument: (LegalDocumentType) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var releaseNotesExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(updateViewModel) {
        updateViewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    ExpressiveSubScreenScaffold(
        title = "О приложении",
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
            item(key = "about_hero_card") {
                ExpressiveGroupedCard(index = 0, count = 1) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Terminal,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "FlowSSH",
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "v${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Гибридный SSH-дашборд и PTY-клиент",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "Мониторинг Linux-серверов, Docker/Podman-контейнеров и systemd-сервисов без установки агентов на сервер.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "sec_updater") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "Обновление приложения")
            }

            item(key = "updater_card") {
                AppUpdaterCard(
                    uiState = updateUiState,
                    releaseNotesExpanded = releaseNotesExpanded,
                    onToggleReleaseNotes = { releaseNotesExpanded = !releaseNotesExpanded },
                    onCheckUpdates = updateViewModel::checkForUpdates,
                    onDownloadAndInstall = updateViewModel::startDownloadAndInstall,
                    onInstallApk = updateViewModel::launchInstaller,
                    onOpenGithub = { url -> runCatching { uriHandler.openUri(url) } }
                )
            }

            item(key = "sec_links") {
                Spacer(modifier = Modifier.height(10.dp))
                ExpressiveSectionLabel(text = "Автор, код и лицензии")
            }

            item(key = "author_card") {
                ExpressiveActionRowCard(
                    index = 0,
                    count = 4,
                    icon = Icons.Rounded.Person,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Автор: iseroff",
                    subtitle = "github.com/iseroff",
                    trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = {
                        runCatching { uriHandler.openUri(GITHUB_AUTHOR_URL) }
                    }
                )
            }

            item(key = "github_card") {
                ExpressiveActionRowCard(
                    index = 1,
                    count = 4,
                    icon = Icons.Rounded.Code,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Репозиторий на GitHub",
                    subtitle = "github.com/iseroff/FlowSSH",
                    trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = {
                        runCatching { uriHandler.openUri(GITHUB_REPO_URL) }
                    }
                )
            }

            item(key = "license_card") {
                ExpressiveActionRowCard(
                    index = 2,
                    count = 4,
                    icon = Icons.Rounded.Gavel,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Лицензия приложения",
                    subtitle = "GNU General Public License v3.0 (GPLv3)",
                    onClick = { onOpenDocument(LegalDocumentType.GPL_LICENSE) }
                )
            }

            item(key = "third_party_card") {
                ExpressiveActionRowCard(
                    index = 3,
                    count = 4,
                    icon = Icons.Rounded.Description,
                    iconContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "Открытые библиотеки",
                    subtitle = "JSch, BouncyCastle, AndroidX, Coroutines, Manrope, JetBrains Mono",
                    onClick = { onOpenDocument(LegalDocumentType.THIRD_PARTY) }
                )
            }

            item(key = "about_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AppUpdaterCard(
    uiState: AboutUpdateUiState,
    releaseNotesExpanded: Boolean,
    onToggleReleaseNotes: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstall: (org.iseroff.flowssh.data.updater.ReleaseInfo) -> Unit,
    onInstallApk: (java.io.File) -> Unit,
    onOpenGithub: (String) -> Unit
) {
    ExpressiveGroupedCard(index = 0, count = 1) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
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
                        text = "Проверка обновлений",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Текущая сборка: v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FilledTonalButton(
                onClick = onCheckUpdates,
                enabled = !uiState.isChecking && uiState.downloadState !is UpdateDownloadState.Downloading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Поиск обновлений...")
                } else {
                    Text("Проверить обновления")
                }
            }

            when (val result = uiState.checkResult) {
                is UpdateCheckResult.UpToDate -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Установлена актуальная версия",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is UpdateCheckResult.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is UpdateCheckResult.UpdateAvailable -> {
                    val release = result.release
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "Доступна версия ${release.tagName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (release.apkSizeBytes > 0L) {
                                    Text(
                                        text = formatUpdateSize(release.apkSizeBytes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (release.releaseNotes.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onToggleReleaseNotes)
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Список изменений",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = if (releaseNotesExpanded) {
                                            Icons.Rounded.ExpandLess
                                        } else {
                                            Icons.Rounded.ExpandMore
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                AnimatedVisibility(visible = releaseNotesExpanded) {
                                    Text(
                                        text = release.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            when (val dl = uiState.downloadState) {
                                is UpdateDownloadState.Downloading -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (dl.totalBytes > 0L) {
                                            LinearProgressIndicator(
                                                progress = { (dl.progressPercent / 100f).coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = "Загрузка: ${dl.progressPercent}% (${formatUpdateSize(dl.downloadedBytes)} / ${formatUpdateSize(dl.totalBytes)})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                            Text(
                                                text = "Загрузка: ${formatUpdateSize(dl.downloadedBytes)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                is UpdateDownloadState.Error -> {
                                    Text(
                                        text = dl.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                else -> Unit
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                when (val dl = uiState.downloadState) {
                                    is UpdateDownloadState.ReadyToInstall -> {
                                        Button(
                                            onClick = { onInstallApk(dl.apkFile) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SystemUpdate,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Установить")
                                        }
                                    }

                                    is UpdateDownloadState.Downloading -> {
                                        FilledTonalButton(
                                            onClick = {},
                                            enabled = false,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Загрузка... ${dl.progressPercent}%")
                                        }
                                    }

                                    else -> {
                                        if (release.apkDownloadUrl != null) {
                                            Button(
                                                onClick = { onDownloadAndInstall(release) },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Download,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Скачать и установить")
                                            }
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onOpenGithub(release.htmlUrl) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Открыть на GitHub")
                                }
                            }
                        }
                    }
                }

                null -> Unit
            }
        }
    }
}

private fun formatUpdateSize(bytes: Long): String {
    if (bytes <= 0L) return "0 Б"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format("%.1f МБ", mb)
    } else {
        "${(bytes / 1024L).coerceAtLeast(1L)} КБ"
    }
}
