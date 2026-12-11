package org.iseroff.flowssh.data.ssh

import com.jcraft.jsch.JSchException
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.SshConnectionError
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object SshErrorClassifier {

    fun classify(error: Throwable, host: HostProfile): SshConnectionError {
        val chain = generateSequence(error) { it.cause }.toList()
        val root = chain.last()
        val fullText = chain.joinToString(" | ") { t ->
            "${t::class.java.simpleName}: ${t.message.orEmpty()}"
        }
        val lowerText = fullText.lowercase()
        val rootClass = root::class.java.simpleName.ifEmpty { "Exception" }
        val outerClass = error::class.java.simpleName.ifEmpty { "Exception" }

        val target = "${host.host}:${host.port}"
        val rawDetails = buildString {
            appendLine("Target: ${host.username}@$target")
            chain.forEachIndexed { idx, t ->
                val name = t::class.java.simpleName.ifEmpty { "Throwable" }
                val prefix = if (idx == 0) "" else "Caused by: "
                val msg = t.message?.takeIf { it.isNotBlank() } ?: "(без сообщения)"
                appendLine("$prefix$name: $msg")
            }
        }.trim()

        if (error is IllegalStateException) {
            return SshConnectionError(
                userMessage = error.message ?: "Не заданы учётные данные для подключения",
                technicalCode = "SSH_CREDENTIALS_MISSING",
                rawDetails = rawDetails
            )
        }

        val (userMessage, technicalCode) = when {
            chain.any { it is UnknownHostException } || lowerText.contains("unknownhostexception") ->
                "Не удалось разрешить адрес хоста «${host.host}» (DNS)" to
                    "ENOTFOUND / UnknownHostException"

            chain.any { it is ConnectException } ||
                lowerText.contains("connection refused") ||
                lowerText.contains("econnrefused") ->
                "Соединение отклонено сервером (порт ${host.port} закрыт или сработала блокировка fail2ban)" to
                    "ECONNREFUSED / ConnectException"

            chain.any { it is SocketTimeoutException } ||
                lowerText.contains("timed out") ||
                lowerText.contains("timeout") ->
                "Превышено время ожидания ответа от сервера $target" to
                    "ETIMEDOUT / SocketTimeoutException"

            chain.any { it is NoRouteToHostException } ||
                lowerText.contains("no route to host") ||
                lowerText.contains("network is unreachable") ||
                lowerText.contains("ehostunreach") ||
                lowerText.contains("enetunreach") ->
                "Нет маршрута до сервера $target (проверьте сеть или VPN)" to
                    "EHOSTUNREACH / NoRouteToHostException"

            lowerText.contains("auth fail") ||
                lowerText.contains("auth cancel") ||
                lowerText.contains("userauth fail") ->
                "Ошибка аутентификации: неверный логин, пароль или ключ" to
                    "SSH_AUTH_FAIL"

            lowerText.contains("invalid privatekey") ||
                lowerText.contains("passphrase") ||
                lowerText.contains("decrypt") ->
                "Некорректный формат приватного ключа или неверная парольная фраза" to
                    "SSH_INVALID_KEY"

            lowerText.contains("hostkey") ||
                lowerText.contains("reject hostkey") ||
                lowerText.contains("host key") ->
                "Ключ хоста изменился или не прошёл проверку" to
                    "HOST_KEY_MISMATCH"

            lowerText.contains("algorithm negotiation") || lowerText.contains("kex") ->
                "Не удалось согласовать алгоритмы шифрования SSH с сервером" to
                    "SSH_ALGO_NEGOTIATION"

            lowerText.contains("connection reset") ||
                lowerText.contains("broken pipe") ||
                lowerText.contains("socket closed") ||
                lowerText.contains("eof") ->
                "Соединение разорвано сервером или сетью" to
                    "ECONNRESET"

            error is JSchException -> {
                val jschMsg = error.message?.takeIf { it.isNotBlank() } ?: "неизвестный сбой"
                val code = if (rootClass != "JSchException") "JSchException / $rootClass" else "JSchException"
                "Ошибка SSH ($target): $jschMsg" to code
            }

            else -> {
                val msg = error.message?.takeIf { it.isNotBlank() } ?: "Не удалось выполнить SSH-операцию"
                "Ошибка подключения ($target): $msg" to outerClass
            }
        }

        return SshConnectionError(
            userMessage = userMessage,
            technicalCode = technicalCode,
            rawDetails = rawDetails
        )
    }
}
