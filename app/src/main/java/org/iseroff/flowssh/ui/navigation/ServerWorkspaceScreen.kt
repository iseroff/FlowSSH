package org.iseroff.flowssh.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.iseroff.flowssh.di.AppContainer
import org.iseroff.flowssh.ui.dashboard.ServerDashboardScreen
import org.iseroff.flowssh.ui.dashboard.ServerDashboardViewModel
import org.iseroff.flowssh.ui.terminal.TerminalScreen
import org.iseroff.flowssh.ui.terminal.TerminalViewModel
import org.iseroff.flowssh.ui.theme.TerminalFontFamily

private enum class ServerTab(val label: String) {
    DASHBOARD("Дашборд"),
    TERMINAL("Терминал")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerWorkspaceScreen(
    hostId: Long,
    appContainer: AppContainer,
    onNavigateBack: () -> Unit
) {
    val dashboardViewModel: ServerDashboardViewModel = viewModel(
        key = "dashboard_$hostId",
        factory = ServerDashboardViewModel.Factory(
            hostId = hostId,
            hostRepository = appContainer.hostRepository,
            quickCommandRepository = appContainer.quickCommandRepository,
            serverMetricsRepository = appContainer.serverMetricsRepository
        )
    )

    val terminalViewModel: TerminalViewModel = viewModel(
        key = "terminal_$hostId",
        factory = TerminalViewModel.Factory(
            hostId = hostId,
            hostRepository = appContainer.hostRepository,
            terminalRepository = appContainer.terminalRepository,
            commandHistoryRepository = appContainer.commandHistoryRepository,
            initialFontSizeSp = appContainer.settingsRepository.settings.value
                .defaultTerminalFontSizeSp.toFloat()
        )
    )

    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(ServerTab.DASHBOARD) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад к списку серверов"
                        )
                    }
                },
                title = {
                    val host = dashboardState.host
                    Column {
                        Text(
                            text = host?.name ?: "Сервер",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (host != null) {
                            Text(
                                text = "${host.username}@${host.host}:${host.port}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = TerminalFontFamily
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    if (selectedTab == ServerTab.DASHBOARD) {
                        IconButton(onClick = dashboardViewModel::refreshMetrics) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Обновить дашборд"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == ServerTab.DASHBOARD,
                    onClick = { selectedTab = ServerTab.DASHBOARD },
                    icon = { Icon(Icons.Rounded.Dashboard, contentDescription = null) },
                    label = { Text(ServerTab.DASHBOARD.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == ServerTab.TERMINAL,
                    onClick = { selectedTab = ServerTab.TERMINAL },
                    icon = { Icon(Icons.Rounded.Terminal, contentDescription = null) },
                    label = { Text(ServerTab.TERMINAL.label) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            when (selectedTab) {
                ServerTab.DASHBOARD -> ServerDashboardScreen(viewModel = dashboardViewModel)
                ServerTab.TERMINAL -> TerminalScreen(viewModel = terminalViewModel)
            }
        }
    }
}
