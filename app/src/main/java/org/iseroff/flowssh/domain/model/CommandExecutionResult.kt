package org.iseroff.flowssh.domain.model

data class CommandExecutionResult(
    val commandTitle: String,
    val commandText: String,
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val durationMs: Long,
    val errorMessage: String? = null
)
