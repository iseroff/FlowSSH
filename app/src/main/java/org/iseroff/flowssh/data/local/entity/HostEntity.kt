package org.iseroff.flowssh.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostProfile

@Entity(tableName = "hosts")
data class HostEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val tag: String,
    val authType: String,
    val createdAt: Long
)

fun HostEntity.toDomain(): HostProfile = HostProfile(
    id = id,
    name = name,
    host = host,
    port = port,
    username = username,
    tag = tag,
    authType = runCatching { AuthType.valueOf(authType) }.getOrDefault(AuthType.PASSWORD),
    createdAt = createdAt
)

fun HostProfile.toEntity(): HostEntity = HostEntity(
    id = id,
    name = name,
    host = host,
    port = port,
    username = username,
    tag = tag,
    authType = authType.name,
    createdAt = createdAt
)
