package org.iseroff.flowssh.domain.parser

import org.iseroff.flowssh.domain.model.ContainerEngine
import org.iseroff.flowssh.domain.model.ContainerInfo
import org.iseroff.flowssh.domain.model.ContainersStatus
import org.iseroff.flowssh.domain.model.ServicesStatus
import org.iseroff.flowssh.domain.model.SystemdServiceInfo

object ServicesAndContainersParser {

    const val NO_CONTAINER_ENGINE_MARKER = "__NO_CONTAINER_ENGINE__"
    const val NO_SYSTEMD_MARKER = "__NO_SYSTEMD__"
    private const val ENGINE_PREFIX = "__ENGINE__:"

    const val CONTAINERS_COMMAND =
        "if command -v docker >/dev/null 2>&1; then " +
            "echo '${ENGINE_PREFIX}docker'; " +
            "docker ps -a --format '{{.ID}}|{{.Names}}|{{.Image}}|{{.State}}|{{.Status}}' 2>&1; " +
            "elif command -v podman >/dev/null 2>&1; then " +
            "echo '${ENGINE_PREFIX}podman'; " +
            "podman ps -a --format '{{.ID}}|{{.Names}}|{{.Image}}|{{.State}}|{{.Status}}' 2>&1; " +
            "else echo '$NO_CONTAINER_ENGINE_MARKER'; fi"

    const val SYSTEMD_COMMAND =
        "if command -v systemctl >/dev/null 2>&1; then " +
            "{ LC_ALL=C systemctl list-units --type=service --state=failed --no-pager --no-legend --plain 2>/dev/null; " +
            "LC_ALL=C systemctl list-units --type=service --all --no-pager --no-legend --plain 2>&1 | head -n 40; }; " +
            "else echo '$NO_SYSTEMD_MARKER'; fi"

    const val DASHBOARD_SNAPSHOT_COMMAND =
        "${MetricsParser.METRICS_COMMAND}; " +
            "echo '===CONTAINERS==='; $CONTAINERS_COMMAND; " +
            "echo '===SYSTEMD==='; $SYSTEMD_COMMAND"

    private val whitespaceRegex = Regex("\\s+")
    private val leadingMarkerRegex = Regex("^[*●×•]+\\s*")

    fun shellSingleQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    fun parseDashboardSections(rawOutput: String): Pair<ContainersStatus, ServicesStatus> {
        val sections = splitSections(rawOutput)
        val containers = parseContainers(sections["CONTAINERS"].orEmpty())
        val services = parseSystemdServices(sections["SYSTEMD"].orEmpty())
        return containers to services
    }

    fun parseContainers(rawSection: String): ContainersStatus {
        val lines = rawSection.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        if (lines.any { it.contains(NO_CONTAINER_ENGINE_MARKER) }) {
            return ContainersStatus.Unavailable
        }

        var engine = ContainerEngine.DOCKER
        val payloadLines = mutableListOf<String>()
        for (line in lines) {
            if (line.startsWith(ENGINE_PREFIX)) {
                val rawEngine = line.removePrefix(ENGINE_PREFIX).trim().lowercase()
                engine = if (rawEngine == ContainerEngine.PODMAN.binary) {
                    ContainerEngine.PODMAN
                } else {
                    ContainerEngine.DOCKER
                }
            } else {
                payloadLines += line
            }
        }

        if (payloadLines.isEmpty()) {
            return ContainersStatus.Available(engine = engine, containers = emptyList())
        }

        val joinedLower = payloadLines.joinToString("\n").lowercase()
        when {
            joinedLower.contains("permission denied") ->
                return ContainersStatus.Error(
                    engine = engine,
                    message = "Нет прав для доступа к ${engine.displayName} (добавьте пользователя в группу ${engine.binary} или используйте root)"
                )

            joinedLower.contains("cannot connect to the docker daemon") ||
                joinedLower.contains("is the docker daemon running") ||
                joinedLower.contains("cannot connect to podman") ||
                joinedLower.contains("connect: no such file") ->
                return ContainersStatus.Error(
                    engine = engine,
                    message = "Демон ${engine.displayName} не запущен или недоступен"
                )
        }

        val containers = payloadLines.mapNotNull { line ->
            val parts = line.split('|', limit = 5)
            if (parts.size < 5) return@mapNotNull null
            val id = parts[0].trim()
            val name = parts[1].trim()
            val image = parts[2].trim()
            val state = parts[3].trim().lowercase()
            val status = parts[4].trim()
            if (id.isEmpty() && name.isEmpty()) return@mapNotNull null
            ContainerInfo(
                id = id.ifEmpty { name },
                name = name.ifEmpty { id },
                image = image.ifEmpty { "—" },
                state = state.ifEmpty { "unknown" },
                status = status.ifEmpty { state }
            )
        }.sortedWith(
            compareByDescending<ContainerInfo> { it.isRunning }
                .thenBy { it.name.lowercase() }
        )

        return ContainersStatus.Available(engine = engine, containers = containers)
    }

    fun parseSystemdServices(rawSection: String): ServicesStatus {
        val lines = rawSection.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        if (lines.any { it.contains(NO_SYSTEMD_MARKER) }) {
            return ServicesStatus.Unavailable
        }

        if (lines.isEmpty()) {
            return ServicesStatus.Available(emptyList())
        }

        val joinedLower = lines.joinToString("\n").lowercase()
        when {
            joinedLower.contains("system has not been booted with systemd") ->
                return ServicesStatus.Unavailable

            joinedLower.contains("failed to connect to bus") ||
                joinedLower.contains("access denied") ->
                return ServicesStatus.Error("Нет доступа к системной шине systemd")
        }

        val byUnit = linkedMapOf<String, SystemdServiceInfo>()
        for (rawLine in lines) {
            val cleaned = rawLine.replace(leadingMarkerRegex, "").trim()
            val parts = cleaned.split(whitespaceRegex, limit = 5)
            if (parts.size < 4) continue

            val rawUnit = parts[0].trim()
            if (!rawUnit.endsWith(".service")) continue

            val unitName = rawUnit.removeSuffix(".service")
            val loadState = parts[1].trim().lowercase()
            val activeState = parts[2].trim().lowercase()
            val subState = parts[3].trim().lowercase()
            val description = parts.getOrNull(4)?.trim().orEmpty()

            val info = SystemdServiceInfo(
                unitName = unitName,
                loadState = loadState,
                activeState = activeState,
                subState = subState,
                description = description
            )

            val existing = byUnit[unitName]
            if (existing == null || (!existing.isFailed && info.isFailed)) {
                byUnit[unitName] = info
            }
        }

        val sorted = byUnit.values.sortedWith(
            compareBy<SystemdServiceInfo> { serviceSortPriority(it) }
                .thenBy { it.unitName.lowercase() }
        )

        return ServicesStatus.Available(sorted)
    }

    private fun serviceSortPriority(service: SystemdServiceInfo): Int = when {
        service.isFailed -> 0
        service.isRunning -> 1
        service.isActive -> 2
        else -> 3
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
}
