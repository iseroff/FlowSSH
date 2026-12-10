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
    fun `strips OSC title sequences without leaving 0-title remnant`() {
        val input = "\u001B]0;root@server: ~\u0007\u001B[?2004hroot@server:~# ls\r\nfile.txt\n"
        val result = AnsiTextParser.parse(input)

        assertEquals("root@server:~# ls\nfile.txt\n", result.text)
    }

    @Test
    fun `strips ST-terminated OSC and 3-byte charset sequences`() {
        val input = "\u001B]0;window title\u001B\\\u001B(B┌───┐\n│ok │\n└───┘"
        val result = AnsiTextParser.parse(input)

        assertEquals("┌───┐\n│ok │\n└───┘", result.text)
    }

    @Test
    fun `handles bare carriage return line overwrite and backspace`() {
        val input = "loading 10%\rloading 100%\nabx\bc"
        val result = AnsiTextParser.parse(input)

        assertEquals("loading 100%\nabc", result.text)
    }
}
