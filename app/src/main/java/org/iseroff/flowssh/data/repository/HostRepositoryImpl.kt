package org.iseroff.flowssh.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.iseroff.flowssh.data.local.dao.HostDao
import org.iseroff.flowssh.data.local.entity.toDomain
import org.iseroff.flowssh.data.local.entity.toEntity
import org.iseroff.flowssh.data.security.CredentialStore
import org.iseroff.flowssh.data.ssh.TcpReachabilityProbe
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.HostReachability
import org.iseroff.flowssh.domain.repository.HostRepository

class HostRepositoryImpl(
    private val hostDao: HostDao,
    private val credentialStore: CredentialStore,
    private val reachabilityProbe: TcpReachabilityProbe
) : HostRepository {

    override fun observeHosts(): Flow<List<HostProfile>> =
        hostDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAllHosts(): List<HostProfile> =
        hostDao.getAll().map { it.toDomain() }

    override fun observeHost(id: Long): Flow<HostProfile?> =
        hostDao.observeById(id).map { it?.toDomain() }

    override suspend fun getHost(id: Long): HostProfile? =
        hostDao.getById(id)?.toDomain()

    override suspend fun saveHost(profile: HostProfile, credentials: HostCredentials): Long {
        val insertedOrUpdated = hostDao.upsert(profile.toEntity())
        val hostId = if (profile.id == 0L) insertedOrUpdated else profile.id
        credentialStore.saveCredentials(hostId, credentials)
        return hostId
    }

    override suspend fun deleteHost(id: Long) {
        hostDao.deleteById(id)
        credentialStore.clearCredentials(id)
    }

    override suspend fun getCredentials(hostId: Long): HostCredentials =
        credentialStore.getCredentials(hostId)

    override suspend fun hasStoredCredentials(hostId: Long, authType: AuthType): Boolean =
        credentialStore.hasCredentials(hostId, authType)

    override suspend fun checkReachability(host: String, port: Int): HostReachability =
        reachabilityProbe.check(host, port)
}
