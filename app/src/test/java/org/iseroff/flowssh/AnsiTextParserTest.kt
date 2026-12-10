package org.iseroff.flowssh

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import org.iseroff.flowssh.data.ssh.AnsiTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnsiTextParserTest {

    @Test
    fun `parses ANSI SGR colors and strips escape codes`() {
        val input = "\u001B[1;32mOK\u001B[0m \u001B[31mERROR\u001B[0m"
        val result = AnsiTextParser.parse(input)

        assertEquals("OK ERROR", result.text)
        assertTrue(result.spanStyles.any {
            it.item.color == Color(0xFF3FB950) &&
                it.item.fontWeight == FontWeight.Bold &&
                it.start == 0 &&
                it.end == 2
        })
        assertTrue(result.spanStyles.any {
            it.item.color == Color(0xFFFF7B72) &&
                it.start == 3 &&
                it.end == 8
        })
    }

    @Test
    fun `strips OSC title sequences and bracketed paste sequences`() {
        val input = "\u001B]0;user@host:~\u0007\u001B[?2004huser@host:~$ ls\r\nfile.txt\n"
        val result = AnsiTextParser.parse(input)

        assertEquals("user@host:~$ ls\nfile.txt\n", result.text)
    }

    @Test
    fun `handles backspace control characters`() {
        val input = "abx\bc"
        val result = AnsiTextParser.parse(input)

        assertEquals("abc", result.text)
    }
}
