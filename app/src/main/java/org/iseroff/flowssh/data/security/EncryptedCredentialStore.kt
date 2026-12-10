package org.iseroff.flowssh.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostCredentials
import java.io.IOException
import java.security.GeneralSecurityException

@Suppress("DEPRECATION")
class EncryptedCredentialStore(
    private val context: Context
) : CredentialStore {

    private val prefs: SharedPreferences by lazy { createEncryptedPrefs() }

    private fun createEncryptedPrefs(): SharedPreferences {
        return try {
            buildEncryptedPrefs()
        } catch (_: GeneralSecurityException) {
            context.deleteSharedPreferences(PREFS_FILE_NAME)
            buildEncryptedPrefs()
        } catch (_: IOException) {
            context.deleteSharedPreferences(PREFS_FILE_NAME)
            buildEncryptedPrefs()
        }
    }

    private fun buildEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    override suspend fun saveCredentials(hostId: Long, credentials: HostCredentials) {
        withContext(Dispatchers.IO) {
            prefs.edit().apply {
                if (credentials.password != null) {
                    putString(passwordKey(hostId), credentials.password)
                }
                if (credentials.privateKey != null) {
                    putString(privateKeyKey(hostId), credentials.privateKey)
                }
                if (credentials.passphrase != null) {
                    if (credentials.passphrase.isEmpty()) {
                        remove(passphraseKey(hostId))
                    } else {
                        putString(passphraseKey(hostId), credentials.passphrase)
                    }
                }
            }.apply()
        }
    }

    override suspend fun getCredentials(hostId: Long): HostCredentials =
        withContext(Dispatchers.IO) {
            HostCredentials(
                password = prefs.getString(passwordKey(hostId), null),
                privateKey = prefs.getString(privateKeyKey(hostId), null),
                passphrase = prefs.getString(passphraseKey(hostId), null)
            )
        }

    override suspend fun hasCredentials(hostId: Long, authType: AuthType): Boolean =
        withContext(Dispatchers.IO) {
            when (authType) {
                AuthType.PASSWORD -> !prefs.getString(passwordKey(hostId), null).isNullOrEmpty()
                AuthType.PRIVATE_KEY -> !prefs.getString(privateKeyKey(hostId), null).isNullOrBlank()
            }
        }

    override suspend fun clearCredentials(hostId: Long) {
        withContext(Dispatchers.IO) {
            prefs.edit()
                .remove(passwordKey(hostId))
                .remove(privateKeyKey(hostId))
                .remove(passphraseKey(hostId))
                .apply()
        }
    }

    private fun passwordKey(hostId: Long) = "pwd_$hostId"
    private fun privateKeyKey(hostId: Long) = "key_$hostId"
    private fun passphraseKey(hostId: Long) = "passphrase_$hostId"

    companion object {
        const val PREFS_FILE_NAME = "flowssh_secure_credentials"
    }
}
