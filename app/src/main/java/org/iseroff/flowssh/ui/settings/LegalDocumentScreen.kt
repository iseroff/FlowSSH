package org.iseroff.flowssh.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.iseroff.flowssh.ui.theme.LocalHapticsEnabled
import org.iseroff.flowssh.ui.theme.TerminalFontFamily

enum class LegalDocumentType(
    val routeArg: String,
    val title: String,
    val assetFileName: String
) {
    GPL_LICENSE(
        routeArg = "gpl",
        title = "Лицензия GPLv3",
        assetFileName = "LICENSE"
    ),
    THIRD_PARTY(
        routeArg = "third_party",
        title = "Открытые библиотеки",
        assetFileName = "THIRD_PARTY_LICENSES.md"
    );

    companion object {
        fun fromRouteArg(arg: String?): LegalDocumentType =
            entries.firstOrNull { it.routeArg == arg } ?: GPL_LICENSE
    }
}

sealed interface DocInlineSpan {
    data class Plain(val text: String) : DocInlineSpan
    data class Bold(val text: String) : DocInlineSpan
    data class Code(val text: String) : DocInlineSpan
    data class Link(val label: String, val url: String) : DocInlineSpan
}

sealed interface LegalDocBlock {
    data class Heading1(val spans: List<DocInlineSpan>) : LegalDocBlock
    data class Heading2(val spans: List<DocInlineSpan>) : LegalDocBlock
    data class Heading3(val spans: List<DocInlineSpan>) : LegalDocBlock
    data class Paragraph(val spans: List<DocInlineSpan>) : LegalDocBlock
    data class BulletItem(val spans: List<DocInlineSpan>) : LegalDocBlock
    data class LicenseCard(val text: String) : LegalDocBlock
    data object Divider : LegalDocBlock
}

object LegalDocumentParser {

    private val sectionHeaderRegex = Regex("""^\d+\.\s+\S.*""")
    private val numberedItemRegex = Regex("""^\d+\.\s+.*""")
    private val inlineTokenRegex = Regex("""\[([^\]]+)]\(([^)]+)\)|\*\*([^*]+)\*\*|`([^`]+)`""")

    private val gplTitleLines = setOf(
        "GNU GENERAL PUBLIC LICENSE",
        "Version 3, 29 June 2007",
        "Preamble",
        "TERMS AND CONDITIONS",
        "END OF TERMS AND CONDITIONS",
        "How to Apply These Terms to Your New Programs"
    )

    fun parseMarkdown(raw: String): List<LegalDocBlock> {
        val lines = raw.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<LegalDocBlock>()
        val paragraphLines = mutableListOf<String>()
        var i = 0

        fun flushParagraph() {
            if (paragraphLines.isNotEmpty()) {
                val joined = paragraphLines.joinToString(" ") { it.trim() }
                if (joined.isNotBlank()) {
                    blocks.add(LegalDocBlock.Paragraph(parseInlineMarkdown(joined)))
                }
                paragraphLines.clear()
            }
        }

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            when {
                trimmed.isEmpty() -> {
                    flushParagraph()
                    i++
                }

                trimmed.startsWith("```") -> {
                    flushParagraph()
                    i++
                    val fencedLines = mutableListOf<String>()
                    while (i < lines.size && !lines[i].trim().startsWith("```")) {
                        fencedLines.add(lines[i])
                        i++
                    }
                    if (i < lines.size && lines[i].trim().startsWith("```")) {
                        i++
                    }
                    val formatted = formatFencedNotice(fencedLines)
                    if (formatted.isNotEmpty()) {
                        blocks.add(LegalDocBlock.LicenseCard(formatted))
                    }
                }

                trimmed == "---" || trimmed == "***" -> {
                    flushParagraph()
                    blocks.add(LegalDocBlock.Divider)
                    i++
                }

                trimmed.startsWith("### ") -> {
                    flushParagraph()
                    blocks.add(LegalDocBlock.Heading3(parseInlineMarkdown(trimmed.removePrefix("### ").trim())))
                    i++
                }

                trimmed.startsWith("## ") -> {
                    flushParagraph()
                    blocks.add(LegalDocBlock.Heading2(parseInlineMarkdown(trimmed.removePrefix("## ").trim())))
                    i++
                }

                trimmed.startsWith("# ") -> {
                    flushParagraph()
                    blocks.add(LegalDocBlock.Heading1(parseInlineMarkdown(trimmed.removePrefix("# ").trim())))
                    i++
                }

                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    flushParagraph()
                    blocks.add(LegalDocBlock.BulletItem(parseInlineMarkdown(trimmed.drop(2).trim())))
                    i++
                }

                else -> {
                    paragraphLines.add(trimmed)
                    i++
                }
            }
        }

        flushParagraph()
        return blocks
    }

    fun parseGplLicense(raw: String): List<LegalDocBlock> {
        val lines = raw.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<LegalDocBlock>()
        val paragraphLines = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphLines.isNotEmpty()) {
                val joined = paragraphLines.joinToString(" ") { it.trim() }
                if (joined.isNotBlank()) {
                    blocks.add(LegalDocBlock.Paragraph(listOf(DocInlineSpan.Plain(joined))))
                }
                paragraphLines.clear()
            }
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    flushParagraph()
                }

                trimmed == "GNU GENERAL PUBLIC LICENSE" ||
                    trimmed == "TERMS AND CONDITIONS" ||
                    trimmed == "END OF TERMS AND CONDITIONS" ||
                    trimmed == "How to Apply These Terms to Your New Programs" -> {
                    flushParagraph()
                    blocks.add(LegalDocBlock.Heading1(listOf(DocInlineSpan.Plain(trimmed))))
                }

                trimmed == "Version 3, 29 June 2007" || trimmed == "Preamble" -> {
                    flushParagraph()
                    blocks.add(LegalDocBlock.Heading2(listOf(DocInlineSpan.Plain(trimmed))))
                }

                gplTitleLines.contains(trimmed) || sectionHeaderRegex.matches(trimmed) -> {
                    flushParagraph()
                    blocks.add(LegalDocBlock.Heading2(listOf(DocInlineSpan.Plain(trimmed))))
                }

                else -> {
                    paragraphLines.add(trimmed)
                }
            }
        }

        flushParagraph()
        return blocks
    }

    fun parseInlineMarkdown(input: String): List<DocInlineSpan> {
        val spans = mutableListOf<DocInlineSpan>()
        var lastIndex = 0

        for (match in inlineTokenRegex.findAll(input)) {
            if (match.range.first > lastIndex) {
                spans.add(DocInlineSpan.Plain(input.substring(lastIndex, match.range.first)))
            }

            val linkLabel = match.groups[1]?.value
            val linkUrl = match.groups[2]?.value
            val boldText = match.groups[3]?.value
            val codeText = match.groups[4]?.value

            when {
                linkLabel != null && linkUrl != null -> {
                    val cleanLabel = linkLabel.trim().removeSurrounding("`")
                    spans.add(DocInlineSpan.Link(label = cleanLabel, url = linkUrl.trim()))
                }
                boldText != null -> {
                    spans.add(DocInlineSpan.Bold(boldText))
                }
                codeText != null -> {
                    spans.add(DocInlineSpan.Code(codeText))
                }
            }

            lastIndex = match.range.last + 1
        }

        if (lastIndex < input.length) {
            spans.add(DocInlineSpan.Plain(input.substring(lastIndex)))
        }

        return spans
    }

    private fun formatFencedNotice(rawLines: List<String>): String {
        val cleaned = rawLines.map { line ->
            val t = line.trim()
            when {
                t == "/*" || t == "*/" -> ""
                t.startsWith("* ") -> t.removePrefix("* ")
                t == "*" -> ""
                else -> t
            }
        }

        val paragraphs = mutableListOf<String>()
        val current = mutableListOf<String>()

        fun flushCurrent() {
            if (current.isNotEmpty()) {
                paragraphs.add(current.joinToString(" "))
                current.clear()
            }
        }

        for (line in cleaned) {
            when {
                line.isEmpty() -> {
                    flushCurrent()
                }
                line.all { it == '-' || it == '=' } && line.length >= 8 -> {
                    flushCurrent()
                }
                line.startsWith("Copyright") ||
                    line.startsWith("All rights reserved") ||
                    numberedItemRegex.matches(line) ||
                    line == line.uppercase() && line.any { it.isLetter() } -> {
                    flushCurrent()
                    paragraphs.add(line)
                }
                else -> {
                    current.add(line)
                }
            }
        }
        flushCurrent()

        return paragraphs.joinToString("\n\n")
    }
}

@Composable
fun LegalDocumentScreen(
    docType: LegalDocumentType,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    var rawText by remember(docType) { mutableStateOf<String?>(null) }
    var blocks by remember(docType) { mutableStateOf<List<LegalDocBlock>?>(null) }

    LaunchedEffect(docType) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(docType.assetFileName).bufferedReader().use { it.readText() }
            }.getOrNull()
        }
        rawText = loaded
        blocks = if (loaded == null) {
            listOf(
                LegalDocBlock.Paragraph(
                    listOf(DocInlineSpan.Plain("Не удалось загрузить файл ${docType.assetFileName}."))
                )
            )
        } else {
            withContext(Dispatchers.Default) {
                when (docType) {
                    LegalDocumentType.GPL_LICENSE -> LegalDocumentParser.parseGplLicense(loaded)
                    LegalDocumentType.THIRD_PARTY -> LegalDocumentParser.parseMarkdown(loaded)
                }
            }
        }
    }

    ExpressiveSubScreenScaffold(
        title = docType.title,
        onNavigateBack = onNavigateBack,
        snackbarHostState = snackbarHostState,
        actions = {
            IconButton(
                onClick = {
                    val textToCopy = rawText ?: return@IconButton
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText(docType.title, textToCopy))
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Текст скопирован")
                    }
                },
                enabled = rawText != null
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Копировать текст"
                )
            }
        }
    ) { innerPadding ->
        val loadedBlocks = blocks
        if (loadedBlocks == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val primaryColor = MaterialTheme.colorScheme.primary
            val codeBackground = MaterialTheme.colorScheme.surfaceContainerHigh
            val codeForeground = MaterialTheme.colorScheme.onSurface

            SelectionContainer {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        items = loadedBlocks,
                        key = { index, _ -> "${docType.routeArg}_$index" }
                    ) { _, block ->
                        when (block) {
                            is LegalDocBlock.Heading1 -> {
                                Text(
                                    text = buildInlineAnnotatedString(
                                        spans = block.spans,
                                        linkColor = primaryColor,
                                        codeBackground = codeBackground,
                                        codeForeground = codeForeground
                                    ),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                )
                            }

                            is LegalDocBlock.Heading2 -> {
                                Text(
                                    text = buildInlineAnnotatedString(
                                        spans = block.spans,
                                        linkColor = primaryColor,
                                        codeBackground = codeBackground,
                                        codeForeground = codeForeground
                                    ),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }

                            is LegalDocBlock.Heading3 -> {
                                Text(
                                    text = buildInlineAnnotatedString(
                                        spans = block.spans,
                                        linkColor = primaryColor,
                                        codeBackground = codeBackground,
                                        codeForeground = codeForeground
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }

                            is LegalDocBlock.Paragraph -> {
                                Text(
                                    text = buildInlineAnnotatedString(
                                        spans = block.spans,
                                        linkColor = primaryColor,
                                        codeBackground = codeBackground,
                                        codeForeground = codeForeground
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            is LegalDocBlock.BulletItem -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = buildInlineAnnotatedString(
                                            spans = block.spans,
                                            linkColor = primaryColor,
                                            codeBackground = codeBackground,
                                            codeForeground = codeForeground
                                        ),
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            is LegalDocBlock.LicenseCard -> {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = block.text,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = TerminalFontFamily,
                                                fontSize = 11.5.sp,
                                                lineHeight = 17.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            LegalDocBlock.Divider -> {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }

                    item(key = "legal_bottom_spacer") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

private fun buildInlineAnnotatedString(
    spans: List<DocInlineSpan>,
    linkColor: Color,
    codeBackground: Color,
    codeForeground: Color
): AnnotatedString = buildAnnotatedString {
    spans.forEach { span ->
        when (span) {
            is DocInlineSpan.Plain -> append(span.text)
            is DocInlineSpan.Bold -> {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = codeForeground)) {
                    append(span.text)
                }
            }
            is DocInlineSpan.Code -> {
                withStyle(
                    SpanStyle(
                        fontFamily = TerminalFontFamily,
                        background = codeBackground,
                        color = codeForeground
                    )
                ) {
                    append(" ${span.text} ")
                }
            }
            is DocInlineSpan.Link -> {
                withLink(
                    LinkAnnotation.Url(
                        url = span.url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    )
                ) {
                    append(span.label)
                }
            }
        }
    }
}
