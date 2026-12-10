package org.iseroff.flowssh.data.ssh

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.iseroff.flowssh.domain.model.HostReachability
import java.net.InetSocketAddress
import java.net.Socket

class TcpReachabilityProbe {
    suspend fun check(host: String, port: Int, timeoutMs: Int = 2_500): HostReachability =
        withContext(Dispatchers.IO) {
            if (host.isBlank() || port !in 1..65535) {
                return@withContext HostReachability.OFFLINE
            }
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host.trim(), port), timeoutMs)
                    HostReachability.ONLINE
                }
            } catch (_: Exception) {
                HostReachability.OFFLINE
            }
        }
}
