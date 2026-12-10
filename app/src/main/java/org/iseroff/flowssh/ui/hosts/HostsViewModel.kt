package org.iseroff.flowssh.ui.hosts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.HostReachability
import org.iseroff.flowssh.domain.repository.HostRepository

data class HostListItem(
    val profile: HostProfile,
    val reachability: HostReachability
)

data class HostEditorState(
    val isVisible: Boolean = false,
    val editingHostId: Long? = null,
    val initialCreatedAt: Long = System.currentTimeMillis(),
    val name: String = "",
    val host: String = "",
    val port: String = "22",
    val username: String = "",
    val tag: String = "",
    val authType: AuthType = AuthType.PASSWORD,
    val password: String = "",
    val privateKey: String = "",
    val passphrase: String = "",
    val hasExistingSecret: Boolean = false,
    val validationError: String? = null,
    val isSaving: Boolean = false
)

data class HostsUiState(
    val items: List<HostListItem> = emptyList(),
    val isRefreshingReachability: Boolean = false,
    val editorState: HostEditorState = HostEditorState(),
    val hostPendingDelete: HostProfile? = null
)

class HostsViewModel(
    private val hostRepository: HostRepository
) : ViewModel() {

    private val reachabilityMap = MutableStateFlow<Map<Long, HostReachability>>(emptyMap())
    private val isRefreshing = MutableStateFlow(false)
    private val editorState = MutableStateFlow(HostEditorState())
    private val hostPendingDelete = MutableStateFlow<HostProfile?>(null)

    private var lastCheckedIds: Set<Long> = emptySet()

    val uiState: StateFlow<HostsUiState> = combine(
        hostRepository.observeHosts(),
        reachabilityMap,
        isRefreshing,
        editorState,
        hostPendingDelete
    ) { hosts, reachability, refreshing, editor, pendingDelete ->
        val items = hosts.map { profile ->
            HostListItem(
                profile = profile,
                reachability = reachability[profile.id] ?: HostReachability.CHECKING
            )
        }
        HostsUiState(
            items = items,
            isRefreshingReachability = refreshing,
            editorState = editor,
            hostPendingDelete = pendingDelete
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HostsUiState()
    )

    init {
        viewModelScope.launch {
            hostRepository.observeHosts().collect { hosts ->
                val currentIds = hosts.map { it.id }.toSet()
                val newHosts = hosts.filter { it.id !in lastCheckedIds }
                lastCheckedIds = currentIds
                if (newHosts.isNotEmpty()) {
                    checkHostsReachability(newHosts)
                }
            }
        }
    }

    fun refreshAllReachability() {
        val hosts = uiState.value.items.map { it.profile }
        if (hosts.isEmpty()) return
        viewModelScope.launch {
            isRefreshing.value = true
            checkHostsReachability(hosts)
            isRefreshing.value = false
        }
    }

    fun checkSingleHost(profile: HostProfile) {
        viewModelScope.launch {
            reachabilityMap.update { it + (profile.id to HostReachability.CHECKING) }
            val result = hostRepository.checkReachability(profile.host, profile.port)
            reachabilityMap.update { it + (profile.id to result) }
        }
    }

    private suspend fun checkHostsReachability(hosts: List<HostProfile>) = coroutineScope {
        reachabilityMap.update { current ->
            val updated = current.toMutableMap()
            hosts.forEach { updated[it.id] = HostReachability.CHECKING }
            updated
        }
        hosts.map { profile ->
            async {
                val status = hostRepository.checkReachability(profile.host, profile.port)
                reachabilityMap.update { it + (profile.id to status) }
            }
        }.awaitAll()
    }

    fun openAddEditor() {
        editorState.value = HostEditorState(
            isVisible = true,
            initialCreatedAt = System.currentTimeMillis()
        )
    }

    fun openEditEditor(profile: HostProfile) {
        viewModelScope.launch {
            val hasSecret = hostRepository.hasStoredCredentials(profile.id, profile.authType)
            editorState.value = HostEditorState(
                isVisible = true,
                editingHostId = profile.id,
                initialCreatedAt = profile.createdAt,
                name = profile.name,
                host = profile.host,
                port = profile.port.toString(),
                username = profile.username,
                tag = profile.tag,
                authType = profile.authType,
                hasExistingSecret = hasSecret
            )
        }
    }

    fun dismissEditor() {
        editorState.value = HostEditorState()
    }

    fun updateEditor(transform: (HostEditorState) -> HostEditorState) {
        editorState.update { current ->
            transform(current).copy(validationError = null)
        }
    }

    fun saveEditor() {
        val state = editorState.value
        val name = state.name.trim()
        val host = state.host.trim()
        val port = state.port.trim().toIntOrNull()
        val username = state.username.trim()
        val tag = state.tag.trim()
        val isEditing = state.editingHostId != null

        val error = when {
            name.isEmpty() -> "Укажите название сервера"
            host.isEmpty() -> "Укажите хост или IP-адрес"
            port == null || port !in 1..65535 -> "Порт должен быть от 1 до 65535"
            username.isEmpty() -> "Укажите имя пользователя (логин)"
            state.authType == AuthType.PASSWORD && state.password.isEmpty() && !isEditing ->
                "Введите пароль для подключения"
            state.authType == AuthType.PRIVATE_KEY && state.privateKey.isBlank() && !isEditing ->
                "Вставьте приватный ключ или выберите файл"
            else -> null
        }

        if (error != null) {
            editorState.update { it.copy(validationError = error) }
            return
        }

        val checkedPort = port!!
        viewModelScope.launch {
            editorState.update { it.copy(isSaving = true, validationError = null) }

            val profile = HostProfile(
                id = state.editingHostId ?: 0L,
                name = name,
                host = host,
                port = checkedPort,
                username = username,
                tag = tag,
                authType = state.authType,
                createdAt = state.initialCreatedAt
            )

            val credentials = when (state.authType) {
                AuthType.PASSWORD -> HostCredentials(
                    password = state.password.takeIf { it.isNotEmpty() || !isEditing }
                )
                AuthType.PRIVATE_KEY -> HostCredentials(
                    privateKey = state.privateKey.takeIf { it.isNotBlank() || !isEditing }?.trim(),
                    passphrase = state.passphrase.takeIf { state.privateKey.isNotBlank() || it.isNotEmpty() }
                )
            }

            val savedId = hostRepository.saveHost(profile, credentials)
            editorState.value = HostEditorState()
            checkSingleHost(profile.copy(id = savedId))
        }
    }

    fun requestDelete(profile: HostProfile) {
        hostPendingDelete.value = profile
    }

    fun dismissDeleteDialog() {
        hostPendingDelete.value = null
    }

    fun confirmDelete() {
        val target = hostPendingDelete.value ?: return
        hostPendingDelete.value = null
        viewModelScope.launch {
            hostRepository.deleteHost(target.id)
            reachabilityMap.update { it - target.id }
        }
    }

    class Factory(
        private val hostRepository: HostRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HostsViewModel(hostRepository) as T
        }
    }
}
