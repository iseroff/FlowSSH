package org.iseroff.flowssh

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.BackupInspectResult
import org.iseroff.flowssh.domain.model.DuplicatePolicy
import org.iseroff.flowssh.domain.model.ExportOptions
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.HostReachability
import org.iseroff.flowssh.domain.model.ProfileImportResult
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.ProfileTransferRepository
import org.iseroff.flowssh.ui.hosts.HostsViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HostsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `openEditEditor preloads saved password and passphrase`() = runTest(testDispatcher) {
        val repo = RecordingHostRepository()
        val passwordProfile = HostProfile(
            id = 1L,
            name = "Web",
            host = "10.0.0.1",
            port = 22,
            username = "root",
            authType = AuthType.PASSWORD
        )
        repo.seed(passwordProfile, HostCredentials(password = "s3cr3t-pass"))

        val keyProfile = HostProfile(
            id = 2L,
            name = "DB",
            host = "10.0.0.2",
            port = 22,
            username = "ubuntu",
            authType = AuthType.PRIVATE_KEY
        )
        repo.seed(keyProfile, HostCredentials(privateKey = "KEY_DATA", passphrase = "key-passphrase"))

        val viewModel = HostsViewModel(repo, DummyTransferRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.openEditEditor(passwordProfile)
        advanceUntilIdle()
        assertEquals("s3cr3t-pass", viewModel.uiState.value.editorState.password)
        assertTrue(viewModel.uiState.value.editorState.hasExistingSecret)

        viewModel.openEditEditor(keyProfile)
        advanceUntilIdle()
        assertEquals("key-passphrase", viewModel.uiState.value.editorState.passphrase)
        assertTrue(viewModel.uiState.value.editorState.hasExistingSecret)
    }

    @Test
    fun `saveEditor preserves existing password when unchanged or cleared, and updates when changed`() =
        runTest(testDispatcher) {
            val repo = RecordingHostRepository()
            val profile = HostProfile(
                id = 1L,
                name = "Web",
                host = "10.0.0.1",
                port = 22,
                username = "root",
                authType = AuthType.PASSWORD
            )
            repo.seed(profile, HostCredentials(password = "original-pass"))

            val viewModel = HostsViewModel(repo, DummyTransferRepository())
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect {}
            }

            // 1. Unchanged password -> should pass null (preserve stored)
            viewModel.openEditEditor(profile)
            advanceUntilIdle()
            viewModel.updateEditor { it.copy(name = "Web Updated") }
            viewModel.saveEditor()
            advanceUntilIdle()
            assertNull(repo.lastSavedCredentials?.password)
            assertEquals("original-pass", repo.getCredentials(1L).password)

            // 2. Cleared password -> should not overwrite with empty string
            viewModel.openEditEditor(profile)
            advanceUntilIdle()
            viewModel.updateEditor { it.copy(password = "") }
            viewModel.saveEditor()
            advanceUntilIdle()
            assertNull(repo.lastSavedCredentials?.password)
            assertEquals("original-pass", repo.getCredentials(1L).password)

            // 3. Modified password -> should save new password
            viewModel.openEditEditor(profile)
            advanceUntilIdle()
            viewModel.updateEditor { it.copy(password = "new-pass-123") }
            viewModel.saveEditor()
            advanceUntilIdle()
            assertEquals("new-pass-123", repo.lastSavedCredentials?.password)
            assertEquals("new-pass-123", repo.getCredentials(1L).password)
        }

    private class RecordingHostRepository : HostRepository {
        private val hostsFlow = MutableStateFlow<List<HostProfile>>(emptyList())
        private val credsMap = mutableMapOf<Long, HostCredentials>()
        var lastSavedCredentials: HostCredentials? = null

        fun seed(profile: HostProfile, credentials: HostCredentials) {
            hostsFlow.value = hostsFlow.value.filterNot { it.id == profile.id } + profile
            credsMap[profile.id] = credentials
        }

        override fun observeHosts(): Flow<List<HostProfile>> = hostsFlow
        override suspend fun getAllHosts(): List<HostProfile> = hostsFlow.value
        override fun observeHost(id: Long): Flow<HostProfile?> =
            hostsFlow.map { list -> list.firstOrNull { it.id == id } }
        override suspend fun getHost(id: Long): HostProfile? =
            hostsFlow.value.firstOrNull { it.id == id }

        override suspend fun saveHost(profile: HostProfile, credentials: HostCredentials): Long {
            lastSavedCredentials = credentials
            val prev = credsMap[profile.id] ?: HostCredentials()
            credsMap[profile.id] = HostCredentials(
                password = credentials.password ?: prev.password,
                privateKey = credentials.privateKey ?: prev.privateKey,
                passphrase = credentials.passphrase ?: prev.passphrase
            )
            hostsFlow.value = hostsFlow.value.filterNot { it.id == profile.id } + profile
            return profile.id
        }

        override suspend fun deleteHost(id: Long) = Unit
        override suspend fun getCredentials(hostId: Long): HostCredentials =
            credsMap[hostId] ?: HostCredentials()

        override suspend fun hasStoredCredentials(hostId: Long, authType: AuthType): Boolean = true
        override suspend fun checkReachability(host: String, port: Int): HostReachability =
            HostReachability.ONLINE
    }

    private class DummyTransferRepository : ProfileTransferRepository {
        override suspend fun buildExportJson(options: ExportOptions): Result<Pair<String, Int>> =
            Result.success("{}" to 0)
        override fun inspectBackup(rawJson: String): Result<BackupInspectResult> =
            Result.failure(IllegalStateException())
        override suspend fun importFromJson(
            rawJson: String,
            masterPassword: String?,
            duplicatePolicy: DuplicatePolicy
        ): Result<ProfileImportResult> =
            Result.success(ProfileImportResult(0, 0, 0))
    }
}
