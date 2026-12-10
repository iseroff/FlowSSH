package org.iseroff.flowssh.domain.model

data class QuickCommand(
    val id: Long = 0L,
    val hostId: Long? = null,
    val title: String,
    val command: String,
    val isPreset: Boolean = false,
    val sortOrder: Int = 0
)
