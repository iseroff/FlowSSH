package org.iseroff.flowssh.domain.model

import java.io.IOException

data class SshConnectionError(
    val userMessage: String,
    val technicalCode: String,
    val rawDetails: String = ""
) {
    companion object {
        fun fromThrowable(
            throwable: Throwable,
            fallbackMessage: String = "Ошибка подключения"
        ): SshConnectionError {
            if (throwable is SshConnectionException) {
                return throwable.error
            }
            val root = generateSequence(throwable) { it.cause }.lastOrNull() ?: throwable
            val className = root::class.java.simpleName.ifEmpty { "Exception" }
            val message = throwable.message?.takeIf { it.isNotBlank() } ?: fallbackMessage
            val details = generateSequence(throwable) { it.cause }
                .joinToString("\nCaused by: ") { t ->
                    val name = t::class.java.simpleName.ifEmpty { "Throwable" }
                    if (t.message.isNullOrBlank()) name else "$name: ${t.message}"
                }
            return SshConnectionError(
                userMessage = message,
                technicalCode = className,
                rawDetails = details
            )
        }
    }
}

class SshConnectionException(
    val error: SshConnectionError,
    cause: Throwable? = null
) : IOException(error.userMessage, cause)
