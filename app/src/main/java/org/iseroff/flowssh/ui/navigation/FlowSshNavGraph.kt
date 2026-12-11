package org.iseroff.flowssh.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.iseroff.flowssh.di.AppContainer
import org.iseroff.flowssh.ui.hosts.HostsScreen
import org.iseroff.flowssh.ui.hosts.HostsViewModel

private object Routes {
    const val HOSTS = "hosts"
    const val SERVER = "server/{hostId}"
    fun server(hostId: Long) = "server/$hostId"
}

@Composable
fun FlowSshNavGraph(appContainer: AppContainer) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOSTS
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

        composable(
            route = Routes.SERVER,
            arguments = listOf(navArgument("hostId") { type = NavType.LongType })
        ) { backStackEntry ->
            val hostId = backStackEntry.arguments?.getLong("hostId") ?: return@composable
            ServerWorkspaceScreen(
                hostId = hostId,
                appContainer = appContainer,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
