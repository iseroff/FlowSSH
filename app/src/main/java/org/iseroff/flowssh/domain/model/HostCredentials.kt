package org.iseroff.flowssh.domain.model

data class HostCredentials(
    val password: String? = null,
    val privateKey: String? = null,
    val passphrase: String? = null
) {
    val hasSecret: Boolean
        get() = !password.isNullOrBlank() || !privateKey.isNullOrBlank()
}
