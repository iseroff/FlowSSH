package org.iseroff.flowssh

import org.iseroff.flowssh.data.diagnostics.AppLogger
import org.iseroff.flowssh.data.diagnostics.LogSanitizer
import org.iseroff.flowssh.domain.model.AppLogLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AppLoggerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `sanitizer masks PEM private keys, key-value secrets, JSON secrets, and sudo or sshpass commands`() {
        val raw = """
            Connecting with key:
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAABG5vbmUAAAAEbm9uZQAAAAAAAAABAAAAMwAAAAtzc2gtZW
            secretkeydata1234567890
            -----END OPENSSH PRIVATE KEY-----
            {"password":"MySecretPassword!","passphrase":"my-key-phrase","token":"ghp_abc123XYZ"}
            params: password=superSecret123, passphrase='quoted phrase', privateKey=rawKeyData, secret: topSecretVal
            cmd: echo MySudoPass | sudo -S systemctl restart nginx
            cmd2: sshpass -p 'SshPassWord!' ssh root@10.0.0.1
            header: Authorization: Bearer eyJhbGciOiJIUzI1NiJ9
        """.trimIndent()

        val sanitized = LogSanitizer.sanitize(raw)

        assertFalse(sanitized.contains("b3BlbnNzaC1rZXktdjE"))
        assertFalse(sanitized.contains("secretkeydata1234567890"))
        assertFalse(sanitized.contains("MySecretPassword!"))
        assertFalse(sanitized.contains("my-key-phrase"))
        assertFalse(sanitized.contains("ghp_abc123XYZ"))
        assertFalse(sanitized.contains("superSecret123"))
        assertFalse(sanitized.contains("quoted phrase"))
        assertFalse(sanitized.contains("rawKeyData"))
        assertFalse(sanitized.contains("topSecretVal"))
        assertFalse(sanitized.contains("MySudoPass"))
        assertFalse(sanitized.contains("SshPassWord!"))
        assertFalse(sanitized.contains("eyJhbGciOiJIUzI1NiJ9"))

        assertTrue(sanitized.contains("[REDACTED]"))
        assertTrue(sanitized.contains("systemctl restart nginx"))
        assertTrue(sanitized.contains("ssh root@10.0.0.1"))
    }

    @Test
    fun `logger filters by level, masks secrets on disk, rotates ring buffer, and clears logs`() {
        val logDir = tempFolder.newFolder("logs")
        AppLogger.initForTest(logDir, maxBytesPerFile = 512L)
        AppLogger.clearLogs()
        AppLogger.configure(enabled = true, level = AppLogLevel.WARN)

        // INFO and DEBUG must be ignored when level is WARN
        AppLogger.d("Test", "debug message")
        AppLogger.i("Test", "info message")
        AppLogger.w("Test", "warning password=TopSecret99")
        AppLogger.e("Test", "error occurred")

        val currentFile = File(logDir, "flowssh.log")
        assertTrue(currentFile.exists())
        val content = currentFile.readText()
        assertFalse(content.contains("debug message"))
        assertFalse(content.contains("info message"))
        assertFalse(content.contains("TopSecret99"))
        assertTrue(content.contains("warning password=[REDACTED]"))
        assertTrue(content.contains("error occurred"))

        // Trigger rotation past 512 bytes
        repeat(20) { idx ->
            AppLogger.w("Ring", "Repeated diagnostic entry #$idx to trigger log file rotation cleanly")
        }
        val prevFile = File(logDir, "flowssh.prev.log")
        assertTrue(prevFile.exists())
        assertTrue(AppLogger.getLogSizeBytes() > 0L)

        // Disabled logging writes nothing
        AppLogger.clearLogs()
        assertEquals(0L, AppLogger.getLogSizeBytes())

        AppLogger.configure(enabled = false, level = AppLogLevel.DEBUG)
        AppLogger.e("Test", "should not write when disabled")
        assertEquals(0L, AppLogger.getLogSizeBytes())
    }
}
