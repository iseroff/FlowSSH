package org.iseroff.flowssh.data.security

import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostCredentials

interface CredentialStore {
    suspend fun saveCredentials(hostId: Long, credentials: HostCredentials)
    suspend fun getCredentials(hostId: Long): HostCredentials
    suspend fun hasCredentials(hostId: Long, authType: AuthType): Boolean
    suspend fun clearCredentials(hostId: Long)
}
