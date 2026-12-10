package org.iseroff.flowssh

import android.app.Application
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.iseroff.flowssh.di.AppContainer
import java.security.Security

class FlowSshApplication : Application() {

    val appContainer: AppContainer by lazy { AppContainer(applicationContext) }

    override fun onCreate() {
        super.onCreate()
        registerBouncyCastleSafely()
    }

    private fun registerBouncyCastleSafely() {
        // Replace Android's stripped BC provider by appending full BouncyCastle at the end
        // so AndroidKeyStore & Conscrypt retain priority for EncryptedSharedPreferences.
        Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
        Security.addProvider(BouncyCastleProvider())
    }
}
