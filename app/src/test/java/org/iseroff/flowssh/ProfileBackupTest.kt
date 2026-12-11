package org.iseroff.flowssh

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.iseroff.flowssh.data.backup.ProfileBackupSerializer
import org.iseroff.flowssh.data.repository.ProfileTransferRepositoryImpl
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.BackupInspectResult
import org.iseroff.flowssh.domain.model.DuplicatePolicy
import org.iseroff.flowssh.domain.model.ExportOptions
import org.iseroff.flowssh.domain.model.ExportedProfile
import org.iseroff.flowssh.domain.model.ExportedQuickCommand
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.HostReachability
import org.iseroff.flowssh.domain.model.ProfileBackupException
import org.iseroff.flowssh.domain.model.ProfileBackupPayload
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.QuickCommandRepository
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileBackupTest {

    private val serializer = ProfileBackupSerializer()

    @Test
    fun `encode without secrets omits credentials and preserves metadata and quick commands`() {
        val payload = ProfileBackupPayload(
            version = 1,
            exportedAt = "2026-12-11T17:00:00Z",
            includesSecrets = false,
            profiles = listOf(
                ExportedProfile(
                    name = "Prod API",
                    host = "10.0.0.10",
                    port = 2222,
                    username = "deploy",
                    tag = "prod",
                    authType = AuthType.PRIVATE_KEY,
                    credentials = HostCredentials(
                        privateKey = "PRIVATE_KEY_SECRET",
                        passphrase = "KEY_PASSPHRASE"
                    ),
                    quickCommands = listOf(
                        ExportedQuickCommand(title = "Logs", command = "journalctl -n 20", sortOrder = 0)
                    )
                )
            )
        )

        val json = serializer.encode(payload)
        assertFalse(json.contains("PRIVATE_KEY_SECRET"))
        assertFalse(json.contains("KEY_PASSPHRASE"))
        assertFalse(json.contains("\"credentials\""))

        val inspected = serializer.inspect(json)
        assertTrue(inspected is BackupInspectResult.Plain)
        val decoded = (inspected as BackupInspectResult.Plain).payload
        assertEquals(1, decoded.version)
        assertFalse(decoded.includesSecrets)
        assertEquals(1, decoded.profiles.size)
        val profile = decoded.profiles.first()
        assertEquals("Prod API", profile.name)
        assertEquals("10.0.0.10", profile.host)
        assertEquals(2222, profile.port)
        assertEquals("deploy", profile.username)
        assertEquals("prod", profile.tag)
        assertEquals(AuthType.PRIVATE_KEY, profile.authType)
        assertNull(profile.credentials)
        assertEquals(1, profile.quickCommands.size)
        assertEquals("Logs", profile.quickCommands.first().title)
    }

    @Test
    fun `encode with plaintext secrets preserves credentials`() {
        val payload = ProfileBackupPayload(
            version = 1,
            exportedAt = "2026-12-11T17:00:00Z",
            includesSecrets = true,
            profiles = listOf(
                ExportedProfile(
                    name = "DB",
                    host = "db.internal",
                    port = 22,
                    username = "postgres",
                    authType = AuthType.PASSWORD,
                    credentials = HostCredentials(password = "s3cr3t!")
                )
            )
        )

        val json = serializer.encode(payload)
        val decoded = serializer.decode(json)
        assertTrue(decoded.includesSecrets)
        assertEquals("s3cr3t!", decoded.profiles.first().credentials?.password)
    }

    @Test
    fun `encrypted export hides profiles and decrypts only with matching master password`() {
        val payload = ProfileBackupPayload(
            version = 1,
            exportedAt = "2026-12-11T17:00:00Z",
            includesSecrets = true,
            profiles = listOf(
                ExportedProfile(
                    name = "Secret Node",
                    host = "192.168.50.1",
                    port = 22,
                    username = "root",
                    authType = AuthType.PASSWORD,
                    credentials = HostCredentials(password = "top-secret-password")
                )
            )
        )

        val encryptedJson = serializer.encode(payload, masterPassword = "MasterPassword123")
        assertFalse(encryptedJson.contains("top-secret-password"))
        assertFalse(encryptedJson.contains("192.168.50.1"))

        val root = JSONObject(encryptedJson)
        assertTrue(root.getBoolean("encrypted"))
        assertFalse(root.has("profiles"))

        val inspected = serializer.inspect(encryptedJson)
        assertTrue(inspected is BackupInspectResult.Encrypted)

        val wrongPasswordError = runCatching {
            serializer.decode(encryptedJson, masterPassword = "WrongPassword")
        }.exceptionOrNull()
        assertTrue(wrongPasswordError is ProfileBackupException.WrongPassword)

        val decoded = serializer.decode(encryptedJson, masterPassword = "MasterPassword123")
        assertEquals(1, decoded.profiles.size)
        assertEquals("top-secret-password", decoded.profiles.first().credentials?.password)
    }

    @Test
    fun `broken json and invalid schema throw ProfileBackupException`() {
        val malformed = runCatching { serializer.inspect("{not valid json") }.exceptionOrNull()
        assertTrue(malformed is ProfileBackupException.InvalidFormat)

        val wrongVersion = runCatching {
            serializer.inspect("""{"format":"flowssh-profiles","version":99,"profiles":[]}""")
        }.exceptionOrNull()
        assertTrue(wrongVersion is ProfileBackupException.UnsupportedVersion)

        val missingHost = runCatching {
            serializer.inspect(
                """{"format":"flowssh-profiles","version":1,"profiles":[{"name":"A","host":"","port":22,"username":"root"}]}"""
            )
        }.exceptionOrNull()
        assertTrue(missingHost is ProfileBackupException.InvalidFormat)

        val invalidPort = runCatching {
            serializer.inspect(
                """{"format":"flowssh-profiles","version":1,"profiles":[{"name":"A","host":"1.2.3.4","port":70000,"username":"root"}]}"""
            )
        }.exceptionOrNull()
        assertTrue(invalidPort is ProfileBackupException.InvalidFormat)
    }

    @Test
    fun `repository export and import deduplicates by host port username and attaches quick commands`() =
        runTest {
            val hostRepo = InMemoryHostRepository()
            val quickCmdRepo = InMemoryQuickCommandRepository()
            val transferRepo = ProfileTransferRepositoryImpl(hostRepo, quickCmdRepo, serializer)

            val existingId = hostRepo.saveHost(
                HostProfile(
                    name = "Existing",
                    host = "prod.example.com",
                    port = 22,
                    username = "root",
                    tag = "prod",
                    authType = AuthType.PASSWORD
                ),
                HostCredentials(password = "existing-pass")
            )
            quickCmdRepo.addCommand(
                QuickCommand(
                    hostId = existingId,
                    title = "Uptime",
                    command = "uptime",
                    sortOrder = 0
                )
            )

            val exportSafe = transferRepo.buildExportJson(ExportOptions(includeSecrets = false)).getOrThrow()
            assertEquals(1, exportSafe.second)
            assertFalse(exportSafe.first.contains("existing-pass"))

            // Import JSON containing: 1 existing duplicate (different case host), 1 new host, 1 intra-file duplicate
            val importJson = """
                {
                  "format": "flowssh-profiles",
                  "version": 1,
                  "exportedAt": "2026-12-11T17:10:00Z",
                  "includesSecrets": true,
                  "profiles": [
                    {
                      "name": "Dup Server",
                      "host": "PROD.EXAMPLE.COM",
                      "port": 22,
                      "username": "root",
                      "authType": "PASSWORD"
                    },
                    {
                      "name": "Stage API",
                      "host": "10.10.0.5",
                      "port": 2200,
                      "username": "ubuntu",
                      "tag": "stage",
                      "authType": "PRIVATE_KEY",
                      "credentials": {
                        "privateKey": "KEY_BODY"
                      },
                      "quickCommands": [
                        { "title": "Docker", "command": "docker ps", "sortOrder": 0 }
                      ]
                    },
                    {
                      "name": "Stage API Duplicate",
                      "host": "10.10.0.5",
                      "port": 2200,
                      "username": "ubuntu",
                      "authType": "PRIVATE_KEY"
                    }
                  ]
                }
            """.trimIndent()

            val importResult = transferRepo.importFromJson(
                rawJson = importJson,
                duplicatePolicy = DuplicatePolicy.SKIP
            ).getOrThrow()

            assertEquals(1, importResult.importedCount)
            assertEquals(0, importResult.updatedCount)
            assertEquals(2, importResult.skippedDuplicates)

            val allHosts = hostRepo.getAllHosts()
            assertEquals(2, allHosts.size)
            val stageHost = allHosts.first { it.host == "10.10.0.5" }
            assertEquals("KEY_BODY", hostRepo.getCredentials(stageHost.id).privateKey)
            val stageCmds = quickCmdRepo.getCommandsForHost(stageHost.id)
            assertEquals(1, stageCmds.size)
            assertEquals("docker ps", stageCmds.first().command)
        }

    private class InMemoryHostRepository : HostRepository {
        private var nextId = 1L
        private val hostsFlow = MutableStateFlow<List<HostProfile>>(emptyList())
        private val credsMap = mutableMapOf<Long, HostCredentials>()

        override fun observeHosts(): Flow<List<HostProfile>> = hostsFlow
        override suspend fun getAllHosts(): List<HostProfile> = hostsFlow.value
        override fun observeHost(id: Long): Flow<HostProfile?> =
            hostsFlow.map { list -> list.firstOrNull { it.id == id } }
        override suspend fun getHost(id: Long): HostProfile? =
            hostsFlow.value.firstOrNull { it.id == id }

        override suspend fun saveHost(profile: HostProfile, credentials: HostCredentials): Long {
            val id = if (profile.id == 0L) nextId++ else profile.id
            val saved = profile.copy(id = id)
            hostsFlow.value = hostsFlow.value.filterNot { it.id == id } + saved
            val prev = credsMap[id] ?: HostCredentials()
            credsMap[id] = HostCredentials(
                password = credentials.password ?: prev.password,
                privateKey = credentials.privateKey ?: prev.privateKey,
                passphrase = credentials.passphrase ?: prev.passphrase
            )
            return id
        }

        override suspend fun deleteHost(id: Long) {
            hostsFlow.value = hostsFlow.value.filterNot { it.id == id }
            credsMap.remove(id)
        }

        override suspend fun getCredentials(hostId: Long): HostCredentials =
            credsMap[hostId] ?: HostCredentials()

        override suspend fun hasStoredCredentials(hostId: Long, authType: AuthType): Boolean {
            val c = credsMap[hostId] ?: return false
            return when (authType) {
                AuthType.PASSWORD -> !c.password.isNullOrEmpty()
                AuthType.PRIVATE_KEY -> !c.privateKey.isNullOrBlank()
            }
        }

        override suspend fun checkReachability(host: String, port: Int): HostReachability =
            HostReachability.ONLINE
    }

    private class InMemoryQuickCommandRepository : QuickCommandRepository {
        private var nextId = 1L
        private val cmdsFlow = MutableStateFlow<List<QuickCommand>>(emptyList())

        override fun observeCommandsForHost(hostId: Long): Flow<List<QuickCommand>> =
            cmdsFlow.map { list -> list.filter { it.hostId == null || it.hostId == hostId } }

        override suspend fun getCommandsForHost(hostId: Long): List<QuickCommand> =
            cmdsFlow.value.filter { it.hostId == hostId }

        override suspend fun addCommand(command: QuickCommand): Long {
            val id = if (command.id == 0L) nextId++ else command.id
            cmdsFlow.value = cmdsFlow.value + command.copy(id = id)
            return id
        }

        override suspend fun deleteCommand(id: Long) {
            cmdsFlow.value = cmdsFlow.value.filterNot { it.id == id }
        }

        override suspend fun seedPresetsIfNeeded() = Unit
    }
}
