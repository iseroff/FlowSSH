package org.iseroff.flowssh.data.diagnostics

import android.content.Context
import android.os.Build
import com.jcraft.jsch.JSch
import org.iseroff.flowssh.BuildConfig
import org.iseroff.flowssh.domain.model.AppLogLevel
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object LogSanitizer {

    private val pemFullRegex = Regex(
        """-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z0-9 ]*PRIVATE KEY-----""",
        RegexOption.IGNORE_CASE
    )
    private val pemPartialRegex = Regex(
        """-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[\s\S]*$""",
        RegexOption.IGNORE_CASE
    )
    private val jsonSecretRegex = Regex(
        """("?(?:password|passphrase|secret|token|privateKey|private_key|masterPassword|master_password)"?\s*:\s*")([^"\\]*(?:\\.[^"\\]*)*)(")""",
        RegexOption.IGNORE_CASE
    )
    private val quotedKvSecretRegex = Regex(
        """(\b(?:password|passphrase|secret|token|privateKey|private_key|masterPassword|master_password)\b\s*[:=]\s*["'])([^"']+)(["'])""",
        RegexOption.IGNORE_CASE
    )
    private val plainKvSecretRegex = Regex(
        """(\b(?:password|passphrase|secret|token|privateKey|private_key|masterPassword|master_password)\b\s*[:=]\s*)([^\s,;'"}\]]+)""",
        RegexOption.IGNORE_CASE
    )
    private val sudoPipePasswordRegex = Regex(
        """((?:echo|printf)\s+)(.+?)(\s*\|\s*sudo(?:\s+[^\n|]*?)?\s+-S\b)""",
        RegexOption.IGNORE_CASE
    )
    private val sshpassRegex = Regex(
        """(\bsshpass\s+-p\s*["']?)([^\s"']+)(["']?)""",
        RegexOption.IGNORE_CASE
    )
    private val authHeaderRegex = Regex(
        """(\bAuthorization\s*:\s*(?:Bearer|Basic|Token)\s+)([^\s,;]+)""",
        RegexOption.IGNORE_CASE
    )

    fun sanitize(raw: String): String {
        if (raw.isEmpty()) return raw
        var result = raw
        result = pemFullRegex.replace(result, "[REDACTED]")
        result = pemPartialRegex.replace(result, "[REDACTED]")
        result = jsonSecretRegex.replace(result) { match ->
            "${match.groupValues[1]}[REDACTED]${match.groupValues[3]}"
        }
        result = quotedKvSecretRegex.replace(result) { match ->
            "${match.groupValues[1]}[REDACTED]${match.groupValues[3]}"
        }
        result = plainKvSecretRegex.replace(result) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }
        result = sudoPipePasswordRegex.replace(result) { match ->
            "${match.groupValues[1]}[REDACTED]${match.groupValues[3]}"
        }
        result = sshpassRegex.replace(result) { match ->
            "${match.groupValues[1]}[REDACTED]${match.groupValues[3]}"
        }
        result = authHeaderRegex.replace(result) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }
        return result
    }
}

object AppLogger {

    private const val LOGS_DIR_NAME = "logs"
    private const val CURRENT_LOG_FILE = "flowssh.log"
    private const val PREV_LOG_FILE = "flowssh.prev.log"
    private const val DEFAULT_MAX_FILE_BYTES = 256L * 1024L // 256 KB * 2 files = ~512 KB cap

    private val timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
    private val exportNameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")

    private val lock = Any()

    @Volatile
    private var logsDir: File? = null

    @Volatile
    private var maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES

    @Volatile
    private var loggingEnabled: Boolean = false

    @Volatile
    private var currentLevel: AppLogLevel = AppLogLevel.INFO

    private val jschBridge = object : com.jcraft.jsch.Logger {
        override fun isEnabled(level: Int): Boolean {
            return loggingEnabled && currentLevel == AppLogLevel.DEBUG
        }

        override fun log(level: Int, message: String?) {
            if (message.isNullOrBlank()) return
            val mappedLevel = when (level) {
                com.jcraft.jsch.Logger.FATAL,
                com.jcraft.jsch.Logger.ERROR -> AppLogLevel.ERROR
                com.jcraft.jsch.Logger.WARN -> AppLogLevel.WARN
                com.jcraft.jsch.Logger.INFO -> AppLogLevel.INFO
                else -> AppLogLevel.DEBUG
            }
            writeRecord(mappedLevel, "JSch", message)
        }
    }

    fun init(context: Context) {
        synchronized(lock) {
            logsDir = File(context.applicationContext.cacheDir, LOGS_DIR_NAME).apply {
                mkdirs()
            }
            maxFileBytes = DEFAULT_MAX_FILE_BYTES
        }
    }

    internal fun initForTest(dir: File, maxBytesPerFile: Long = DEFAULT_MAX_FILE_BYTES) {
        synchronized(lock) {
            dir.mkdirs()
            logsDir = dir
            maxFileBytes = maxBytesPerFile.coerceAtLeast(256L)
        }
    }

    fun configure(enabled: Boolean, level: AppLogLevel) {
        synchronized(lock) {
            loggingEnabled = enabled
            currentLevel = level
            runCatching {
                if (enabled && level == AppLogLevel.DEBUG) {
                    JSch.setLogger(jschBridge)
                } else {
                    JSch.setLogger(null)
                }
            }
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val fullMessage = if (throwable != null) {
            val detail = throwable.message ?: throwable::class.java.simpleName
            "$message (${throwable::class.java.simpleName}: $detail)"
        } else {
            message
        }
        writeRecord(AppLogLevel.ERROR, tag, fullMessage)
    }

    fun w(tag: String, message: String) {
        writeRecord(AppLogLevel.WARN, tag, message)
    }

    fun i(tag: String, message: String) {
        writeRecord(AppLogLevel.INFO, tag, message)
    }

    fun d(tag: String, message: String) {
        writeRecord(AppLogLevel.DEBUG, tag, message)
    }

    fun getLogSizeBytes(): Long {
        synchronized(lock) {
            val dir = logsDir ?: return 0L
            val current = File(dir, CURRENT_LOG_FILE)
            val prev = File(dir, PREV_LOG_FILE)
            val currentLen = if (current.exists()) current.length() else 0L
            val prevLen = if (prev.exists()) prev.length() else 0L
            return currentLen + prevLen
        }
    }

    fun clearLogs() {
        synchronized(lock) {
            val dir = logsDir ?: return
            File(dir, CURRENT_LOG_FILE).delete()
            File(dir, PREV_LOG_FILE).delete()
        }
    }

    fun exportLogFile(context: Context): File {
        val dir = synchronized(lock) {
            (logsDir ?: File(context.applicationContext.cacheDir, LOGS_DIR_NAME)).apply {
                mkdirs()
                logsDir = this
            }
        }

        // Remove stale bugreport files before generating a fresh one
        dir.listFiles { file ->
            file.isFile && file.name.startsWith("flowssh-bugreport-") && file.name.endsWith(".txt")
        }?.forEach { it.delete() }

        val now = LocalDateTime.now()
        val exportName = "flowssh-bugreport-${now.format(exportNameFormatter)}.txt"
        val outFile = File(dir, exportName)

        val header = buildString {
            appendLine("=== FlowSSH Diagnostic Report ===")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android SDK: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Logging Enabled: $loggingEnabled")
            appendLine("Log Level: ${currentLevel.name}")
            appendLine("Exported At: ${now.format(timestampFormatter)}")
            appendLine("=================================")
            appendLine()
        }

        synchronized(lock) {
            outFile.bufferedWriter(StandardCharsets.UTF_8).use { writer ->
                writer.write(header)
                val prev = File(dir, PREV_LOG_FILE)
                val current = File(dir, CURRENT_LOG_FILE)
                var hasContent = false
                if (prev.exists() && prev.length() > 0L) {
                    writer.write(prev.readText(StandardCharsets.UTF_8))
                    hasContent = true
                }
                if (current.exists() && current.length() > 0L) {
                    writer.write(current.readText(StandardCharsets.UTF_8))
                    hasContent = true
                }
                if (!hasContent) {
                    writer.write("(Журнал пуст)\n")
                }
            }
        }

        return outFile
    }

    private fun writeRecord(level: AppLogLevel, tag: String, rawMessage: String) {
        if (!loggingEnabled || level.priority < currentLevel.priority) return
        val dir = logsDir ?: return

        val sanitized = LogSanitizer.sanitize(rawMessage).replace('\r', ' ')
        val timestamp = LocalDateTime.now().format(timestampFormatter)
        val line = "$timestamp [${level.shortLabel}] [$tag] $sanitized\n"
        val lineBytes = line.toByteArray(StandardCharsets.UTF_8)

        synchronized(lock) {
            val current = File(dir, CURRENT_LOG_FILE)
            val prev = File(dir, PREV_LOG_FILE)
            if (!dir.exists()) dir.mkdirs()

            if (current.exists() && current.length() + lineBytes.size > maxFileBytes) {
                if (prev.exists()) {
                    prev.delete()
                }
                current.renameTo(prev)
            }

            current.appendText(line, StandardCharsets.UTF_8)
        }
    }
}
