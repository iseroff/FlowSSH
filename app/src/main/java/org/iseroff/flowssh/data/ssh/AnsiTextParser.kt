package org.iseroff.flowssh.data.ssh

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

object AnsiTextParser {

    // Match CSI sequences (\u001B[...finalByte), OSC sequences (\u001B]...\u0007 or \u001B\\), and 2-byte ESC sequences
    private val escapeRegex = Regex(
        """\u001B\[[0-9;?]*[ -/]*[@-~]|\u001B\][^\u0007\u001B]*(?:\u0007|\u001B\\)|\u001B[@-Z\\-_]"""
    )

    private val DefaultForeground = Color(0xFFE6EDF3)

    private val StandardColors = mapOf(
        30 to Color(0xFF6E7681),
        31 to Color(0xFFFF7B72),
        32 to Color(0xFF3FB950),
        33 to Color(0xFFD29922),
        34 to Color(0xFF58A6FF),
        35 to Color(0xFFBC8CFF),
        36 to Color(0xFF39C5CF),
        37 to Color(0xFFD0D7DE)
    )

    private val BrightColors = mapOf(
        90 to Color(0xFF8B949E),
        91 to Color(0xFFFFA198),
        92 to Color(0xFF56D364),
        93 to Color(0xFFE3B341),
        94 to Color(0xFF79C0FF),
        95 to Color(0xFFD2A8FF),
        96 to Color(0xFF56D4DD),
        97 to Color(0xFFFFFFFF)
    )

    fun normalizeControlChars(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '\r' -> {
                    // Carriage return overwrites current line if followed by non-LF content;
                    // preserve \n boundary by stripping bare \r before \n or resetting current line.
                    // Simple safe handling: ignore \r when part of \r\n, or keep newline semantics clean.
                }
                '\b' -> {
                    if (sb.isNotEmpty() && sb.last() != '\n') {
                        sb.deleteCharAt(sb.length - 1)
                    }
                }
                '\u0007' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parse(raw: String): AnnotatedString {
        val normalized = normalizeControlChars(raw)
        return buildAnnotatedString {
            var currentColor: Color? = null
            var isBold = false
            var lastIndex = 0

            fun appendStyled(text: String) {
                if (text.isEmpty()) return
                val start = length
                append(text)
                val color = currentColor
                if (color != null || isBold) {
                    addStyle(
                        style = SpanStyle(
                            color = color ?: DefaultForeground,
                            fontWeight = if (isBold) FontWeight.Bold else null
                        ),
                        start = start,
                        end = length
                    )
                }
            }

            for (match in escapeRegex.findAll(normalized)) {
                if (match.range.first > lastIndex) {
                    appendStyled(normalized.substring(lastIndex, match.range.first))
                }
                val seq = match.value
                if (seq.startsWith("\u001B[") && seq.endsWith("m")) {
                    val paramsStr = seq.substring(2, seq.length - 1)
                    val codes = if (paramsStr.isEmpty()) {
                        listOf(0)
                    } else {
                        paramsStr.split(';').mapNotNull { it.toIntOrNull() }
                    }
                    for (code in codes) {
                        when (code) {
                            0 -> {
                                currentColor = null
                                isBold = false
                            }
                            1 -> isBold = true
                            22 -> isBold = false
                            39 -> currentColor = null
                            in 30..37 -> currentColor = StandardColors[code]
                            in 90..97 -> currentColor = BrightColors[code]
                        }
                    }
                }
                lastIndex = match.range.last + 1
            }

            if (lastIndex < normalized.length) {
                appendStyled(normalized.substring(lastIndex))
            }
        }
    }
}
