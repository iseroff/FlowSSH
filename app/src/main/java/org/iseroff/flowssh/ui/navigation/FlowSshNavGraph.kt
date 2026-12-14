package org.iseroff.flowssh.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.iseroff.flowssh.di.AppContainer
import org.iseroff.flowssh.ui.hosts.HostsScreen
import org.iseroff.flowssh.ui.hosts.HostsViewModel
import org.iseroff.flowssh.ui.settings.AboutSettingsScreen
import org.iseroff.flowssh.ui.settings.AboutUpdateViewModel
import org.iseroff.flowssh.ui.settings.AppearanceSettingsScreen
import org.iseroff.flowssh.ui.settings.DataSettingsScreen
import org.iseroff.flowssh.ui.settings.DataSettingsViewModel
import org.iseroff.flowssh.ui.settings.DiagnosticsSettingsScreen
import org.iseroff.flowssh.ui.settings.LegalDocumentScreen
import org.iseroff.flowssh.ui.settings.LegalDocumentType
import org.iseroff.flowssh.ui.settings.SettingsHomeScreen
import org.iseroff.flowssh.ui.settings.TerminalSettingsScreen
import org.iseroff.flowssh.ui.theme.LocalHapticsEnabled

private object Routes {
    const val HOSTS = "hosts"
    const val SETTINGS = "settings"
    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_TERMINAL = "settings/terminal"
    const val SETTINGS_DATA = "settings/data"
    const val SETTINGS_DIAGNOSTICS = "settings/diagnostics"
    const val SETTINGS_ABOUT = "settings/about"
    const val SETTINGS_ABOUT_DOCUMENT = "settings/about/document/{docType}"
    fun aboutDocument(docType: LegalDocumentType) = "settings/about/document/${docType.routeArg}"
    const val SERVER = "server/{hostId}"
    fun server(hostId: Long) = "server/$hostId"
}

@Composable
fun FlowSshNavGraph(appContainer: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showRootBottomBar = currentRoute == Routes.HOSTS || currentRoute == Routes.SETTINGS

    val settings by appContainer.settingsRepository.settings.collectAsStateWithLifecycle()
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        bottomBar = {
            if (showRootBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.HOSTS,
                        onClick = {
                            if (currentRoute != Routes.HOSTS) {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                navController.navigate(Routes.HOSTS) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
                        label = { Text("Серверы") }
                    )

                    NavigationBarItem(
                        selected = currentRoute == Routes.SETTINGS,
                        onClick = {
                            if (currentRoute != Routes.SETTINGS) {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                navController.navigate(Routes.SETTINGS) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        label = { Text("Настройки") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOSTS,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            composable(Routes.HOSTS) {
                val hostsViewModel: HostsViewModel = viewModel(
                    factory = HostsViewModel.Factory(
                        hostRepository = appContainer.hostRepository,
                        profileTransferRepository = appContainer.profileTransferRepository
                    )
                )
                HostsScreen(
                    viewModel = hostsViewModel,
                    onHostSelected = { hostId ->
                        navController.navigate(Routes.server(hostId))
                    }
                )
            }

            composable(Routes.SETTINGS) {
                SettingsHomeScreen(
                    settings = settings,
                    onOpenAppearance = { navController.navigate(Routes.SETTINGS_APPEARANCE) },
                    onOpenTerminal = { navController.navigate(Routes.SETTINGS_TERMINAL) },
                    onOpenData = { navController.navigate(Routes.SETTINGS_DATA) },
                    onOpenDiagnostics = { navController.navigate(Routes.SETTINGS_DIAGNOSTICS) },
                    onOpenAbout = { navController.navigate(Routes.SETTINGS_ABOUT) }
                )
            }

            composable(Routes.SETTINGS_APPEARANCE) {
                AppearanceSettingsScreen(
                    settings = settings,
                    settingsRepository = appContainer.settingsRepository,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Routes.SETTINGS_TERMINAL) {
                TerminalSettingsScreen(
                    settings = settings,
                    settingsRepository = appContainer.settingsRepository,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Routes.SETTINGS_DATA) {
                val dataViewModel: DataSettingsViewModel = viewModel(
                    factory = DataSettingsViewModel.Factory(
                        hostRepository = appContainer.hostRepository,
                        profileTransferRepository = appContainer.profileTransferRepository,
                        commandHistoryRepository = appContainer.commandHistoryRepository
                    )
                )
                DataSettingsScreen(
                    viewModel = dataViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Routes.SETTINGS_DIAGNOSTICS) {
                DiagnosticsSettingsScreen(
                    settings = settings,
                    settingsRepository = appContainer.settingsRepository,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Routes.SETTINGS_ABOUT) {
                val updateViewModel: AboutUpdateViewModel = viewModel(
                    factory = AboutUpdateViewModel.Factory(
                        appUpdateManager = appContainer.appUpdateManager
                    )
                )
                AboutSettingsScreen(
                    updateViewModel = updateViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenDocument = { docType ->
                        navController.navigate(Routes.aboutDocument(docType))
                    }
                )
            }

            composable(
                route = Routes.SETTINGS_ABOUT_DOCUMENT,
                arguments = listOf(navArgument("docType") { type = NavType.StringType })
            ) { backStack ->
                val docType = LegalDocumentType.fromRouteArg(
                    backStack.arguments?.getString("docType")
                )
                LegalDocumentScreen(
                    docType = docType,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.SERVER,
                arguments = listOf(navArgument("hostId") { type = NavType.LongType })
            ) { backStack ->
                val hostId = backStack.arguments?.getLong("hostId") ?: return@composable
                ServerWorkspaceScreen(
                    hostId = hostId,
                    appContainer = appContainer,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
