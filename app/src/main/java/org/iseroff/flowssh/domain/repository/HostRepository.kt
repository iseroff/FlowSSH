package org.iseroff.flowssh.domain.repository

import kotlinx.coroutines.flow.Flow
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.HostReachability

interface HostRepository {
    fun observeHosts(): Flow<List<HostProfile>>
    suspend fun getAllHosts(): List<HostProfile>
    fun observeHost(id: Long): Flow<HostProfile?>
    suspend fun getHost(id: Long): HostProfile?
    suspend fun saveHost(profile: HostProfile, credentials: HostCredentials): Long
    suspend fun deleteHost(id: Long)
    suspend fun getCredentials(hostId: Long): HostCredentials
    suspend fun hasStoredCredentials(hostId: Long, authType: AuthType): Boolean
    suspend fun checkReachability(host: String, port: Int): HostReachability
}
