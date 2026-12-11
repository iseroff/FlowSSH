package org.iseroff.flowssh.domain.model

enum class ContainerEngine(val binary: String, val displayName: String) {
    DOCKER("docker", "Docker"),
    PODMAN("podman", "Podman")
}

enum class ContainerAction(
    val subcommand: String,
    val label: String,
    val requiresConfirmation: Boolean
) {
    START("start", "Запустить", false),
    STOP("stop", "Остановить", true),
    RESTART("restart", "Перезапустить", true)
}

data class ContainerInfo(
    val id: String,
    val name: String,
    val image: String,
    val state: String,
    val status: String
) {
    val isRunning: Boolean
        get() = state.equals("running", ignoreCase = true)
}

sealed interface ContainersStatus {
    data object Unavailable : ContainersStatus
    data class Available(
        val engine: ContainerEngine,
        val containers: List<ContainerInfo>
    ) : ContainersStatus {
        val runningCount: Int
            get() = containers.count { it.isRunning }
    }

    data class Error(
        val engine: ContainerEngine,
        val message: String
    ) : ContainersStatus
}

data class SystemdServiceInfo(
    val unitName: String,
    val loadState: String,
    val activeState: String,
    val subState: String,
    val description: String
) {
    val fullUnitName: String
        get() = "$unitName.service"

    val isFailed: Boolean
        get() = activeState.equals("failed", ignoreCase = true) ||
            subState.equals("failed", ignoreCase = true)

    val isActive: Boolean
        get() = activeState.equals("active", ignoreCase = true)

    val isRunning: Boolean
        get() = isActive && subState.equals("running", ignoreCase = true)
}

sealed interface ServicesStatus {
    data object Unavailable : ServicesStatus
    data class Available(val services: List<SystemdServiceInfo>) : ServicesStatus {
        val activeCount: Int
            get() = services.count { it.isActive }

        val failedCount: Int
            get() = services.count { it.isFailed }
    }

    data class Error(val message: String) : ServicesStatus
}

data class DashboardSnapshot(
    val metrics: ServerMetrics,
    val containers: ContainersStatus,
    val services: ServicesStatus
)
