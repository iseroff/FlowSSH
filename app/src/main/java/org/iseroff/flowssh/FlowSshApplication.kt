package org.iseroff.flowssh

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.iseroff.flowssh.data.diagnostics.AppLogger
import org.iseroff.flowssh.di.AppContainer
import java.security.Security

class FlowSshApplication : Application() {

    val appContainer: AppContainer by lazy { AppContainer(applicationContext) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        registerBouncyCastleSafely()
        AppLogger.init(applicationContext)
        val initial = appContainer.settingsRepository.settings.value
        AppLogger.configure(initial.loggingEnabled, initial.logLevel)
        appScope.launch {
            appContainer.settingsRepository.settings.collect { settings ->
                AppLogger.configure(settings.loggingEnabled, settings.logLevel)
            }
        }
    }

    private fun registerBouncyCastleSafely() {
        // Replace Android's stripped BC provider by appending full BouncyCastle at the end
        // so AndroidKeyStore & Conscrypt retain priority for EncryptedSharedPreferences.
        Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
        Security.addProvider(BouncyCastleProvider())
    }
}
