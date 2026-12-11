package org.iseroff.flowssh

import com.jcraft.jsch.JSchException
import org.iseroff.flowssh.data.ssh.SshErrorClassifier
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class SshErrorClassifierTest {

    private val host = HostProfile(
        id = 1L,
        name = "Prod",
        host = "10.0.0.5",
        port = 22,
        username = "root",
        authType = AuthType.PASSWORD
    )

    @Test
    fun `classifies ConnectException as ECONNREFUSED`() {
        val err = SshErrorClassifier.classify(
            JSchException("java.net.ConnectException: Connection refused", ConnectException("Connection refused")),
            host
        )
        assertTrue(err.userMessage.contains("отклонено сервером"))
        assertEquals("ECONNREFUSED / ConnectException", err.technicalCode)
        assertTrue(err.rawDetails.contains("ConnectException"))
    }

    @Test
    fun `classifies SocketTimeoutException as ETIMEDOUT`() {
        val err = SshErrorClassifier.classify(
            JSchException("timeout: socket is not established", SocketTimeoutException("connect timed out")),
            host
        )
        assertTrue(err.userMessage.contains("Превышено время ожидания"))
        assertEquals("ETIMEDOUT / SocketTimeoutException", err.technicalCode)
    }

    @Test
    fun `classifies UnknownHostException as ENOTFOUND`() {
        val err = SshErrorClassifier.classify(
            JSchException("java.net.UnknownHostException: bad.host", UnknownHostException("bad.host")),
            host
        )
        assertTrue(err.userMessage.contains("DNS"))
        assertEquals("ENOTFOUND / UnknownHostException", err.technicalCode)
    }

    @Test
    fun `classifies NoRouteToHostException as EHOSTUNREACH`() {
        val err = SshErrorClassifier.classify(NoRouteToHostException("No route to host"), host)
        assertTrue(err.userMessage.contains("Нет маршрута"))
        assertEquals("EHOSTUNREACH / NoRouteToHostException", err.technicalCode)
    }

    @Test
    fun `classifies Auth fail as SSH_AUTH_FAIL`() {
        val err = SshErrorClassifier.classify(JSchException("Auth fail for methods 'publickey,password'"), host)
        assertTrue(err.userMessage.contains("аутентификации"))
        assertEquals("SSH_AUTH_FAIL", err.technicalCode)
    }

    @Test
    fun `classifies HostKey rejection as HOST_KEY_MISMATCH`() {
        val err = SshErrorClassifier.classify(JSchException("reject HostKey: 10.0.0.5"), host)
        assertTrue(err.userMessage.contains("Ключ хоста"))
        assertEquals("HOST_KEY_MISMATCH", err.technicalCode)
    }

    @Test
    fun `classifies generic JSchException with readable fallback and class code`() {
        val err = SshErrorClassifier.classify(JSchException("Packet corrupt"), host)
        assertTrue(err.userMessage.contains("Packet corrupt"))
        assertEquals("JSchException", err.technicalCode)
        assertTrue(err.rawDetails.contains("Packet corrupt"))
    }
}
