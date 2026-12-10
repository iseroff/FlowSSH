package org.iseroff.flowssh.domain.model

data class HostProfile(
    val id: Long = 0L,
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val tag: String = "",
    val authType: AuthType = AuthType.PASSWORD,
    val createdAt: Long = System.currentTimeMillis()
)
