package org.iseroff.flowssh.domain.parser

import org.iseroff.flowssh.domain.model.ServerMetrics

object MetricsParser {

    const val METRICS_COMMAND =
        "echo '===LOAD==='; cat /proc/loadavg 2>/dev/null; " +
            "echo '===CORES==='; nproc 2>/dev/null || grep -c ^processor /proc/cpuinfo 2>/dev/null || echo 1; " +
            "echo '===MEM==='; LC_ALL=C free -m 2>/dev/null; " +
            "echo '===DISK==='; LC_ALL=C df -h / 2>/dev/null; " +
            "echo '===UPTIME==='; LC_ALL=C uptime -p 2>/dev/null || LC_ALL=C uptime 2>/dev/null; " +
            "echo '===HOST==='; hostname 2>/dev/null"

    private val whitespaceRegex = Regex("\\s+")
    private val uptimeTokenRegex = Regex("(\\d+)\\s+(week|weeks|day|days|hour|hours|minute|minutes)")
    private val rawUptimeRegex = Regex("up\\s+([^,]+(?:,\\s*[^,]+)?),\\s+\\d+\\s+user")

    fun parse(rawOutput: String, collectedAtMillis: Long = System.currentTimeMillis()): ServerMetrics {
        val sections = splitSections(rawOutput)

        val (load1, load5, load15) = parseLoadAverage(sections["LOAD"].orEmpty())
        val cores = parseCores(sections["CORES"].orEmpty())
        val (ramUsed, ramTotal) = parseMemory(sections["MEM"].orEmpty())
        val disk = parseDisk(sections["DISK"].orEmpty())
        val uptime = parseUptime(sections["UPTIME"].orEmpty())
        val hostname = sections["HOST"]
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotEmpty() }
            ?: "—"

        return ServerMetrics(
            cpuLoad1m = load1,
            cpuLoad5m = load5,
            cpuLoad15m = load15,
            cpuCores = cores,
            ramUsedMb = ramUsed,
            ramTotalMb = ramTotal,
            diskUsed = disk.used,
            diskTotal = disk.total,
            diskPercent = disk.percent,
            diskMountPoint = disk.mountPoint,
            uptimeText = uptime,
            hostname = hostname,
            collectedAtMillis = collectedAtMillis
        )
    }

    private fun splitSections(rawOutput: String): Map<String, String> {
        val result = mutableMapOf<String, StringBuilder>()
        var currentKey: String? = null

        rawOutput.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("===") && trimmed.endsWith("===") && trimmed.length > 6) {
                currentKey = trimmed.removeSurrounding("===")
                result.getOrPut(currentKey!!) { StringBuilder() }
            } else if (currentKey != null) {
                result[currentKey]?.appendLine(line)
            }
        }
        return result.mapValues { it.value.toString().trim() }
    }

    private fun parseLoadAverage(section: String): Triple<Float, Float, Float> {
        val tokens = section.trim().split(whitespaceRegex)
        if (tokens.size < 3) return Triple(0f, 0f, 0f)
        val l1 = tokens[0].replace(',', '.').toFloatOrNull() ?: 0f
        val l5 = tokens[1].replace(',', '.').toFloatOrNull() ?: 0f
        val l15 = tokens[2].replace(',', '.').toFloatOrNull() ?: 0f
        return Triple(l1, l5, l15)
    }

    private fun parseCores(section: String): Int {
        return section.lineSequence()
            .mapNotNull { it.trim().toIntOrNull() }
            .firstOrNull { it > 0 }
            ?: 1
    }

    private fun parseMemory(section: String): Pair<Long, Long> {
        val memLine = section.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("Mem:", ignoreCase = true) }
            ?: return 0L to 0L

        val tokens = memLine.split(whitespaceRegex)
        val total = tokens.getOrNull(1)?.toLongOrNull() ?: 0L
        val used = tokens.getOrNull(2)?.toLongOrNull() ?: 0L
        return used to total
    }

    private data class DiskInfo(
        val used: String,
        val total: String,
        val percent: Float,
        val mountPoint: String
    )

    private fun parseDisk(section: String): DiskInfo {
        val dataLines = section.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .drop(1) // Skip header ("Filesystem Size Used Avail Use% Mounted on")
            .toList()

        if (dataLines.isEmpty()) {
            return DiskInfo(used = "—", total = "—", percent = 0f, mountPoint = "/")
        }

        // Handle wrapped 2-line `df -h` output where device name is on line 1 and metrics are on line 2
        val combinedTokens = dataLines.joinToString(" ").split(whitespaceRegex)
        // Standard columns: Filesystem(0) Size(1) Used(2) Avail(3) Use%(4) MountedOn(5)
        if (combinedTokens.size < 6) {
            return DiskInfo(used = "—", total = "—", percent = 0f, mountPoint = "/")
        }

        val percentIdx = combinedTokens.indexOfFirst { it.endsWith("%") }
        if (percentIdx >= 3) {
            val total = combinedTokens.getOrNull(percentIdx - 3) ?: "—"
            val used = combinedTokens.getOrNull(percentIdx - 2) ?: "—"
            val pctValue = combinedTokens[percentIdx].removeSuffix("%").toFloatOrNull() ?: 0f
            val mount = combinedTokens.getOrNull(percentIdx + 1) ?: "/"
            return DiskInfo(
                used = used,
                total = total,
                percent = (pctValue / 100f).coerceIn(0f, 1f),
                mountPoint = mount
            )
        }

        return DiskInfo(used = "—", total = "—", percent = 0f, mountPoint = "/")
    }

    private fun parseUptime(section: String): String {
        val line = section.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: return "—"

        if (line.startsWith("up ", ignoreCase = true)) {
            val parts = uptimeTokenRegex.findAll(line.lowercase()).mapNotNull { match ->
                val value = match.groupValues[1]
                when (match.groupValues[2]) {
                    "week", "weeks" -> "$value нед."
                    "day", "days" -> "$value д."
                    "hour", "hours" -> "$value ч."
                    "minute", "minutes" -> "$value мин."
                    else -> null
                }
            }.toList()

            if (parts.isNotEmpty()) {
                return parts.joinToString(" ")
            }
        }

        val rawMatch = rawUptimeRegex.find(line)
        if (rawMatch != null) {
            return rawMatch.groupValues[1].trim()
        }

        return line
    }
}
