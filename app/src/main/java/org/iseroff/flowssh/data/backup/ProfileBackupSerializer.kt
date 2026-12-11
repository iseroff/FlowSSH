package org.iseroff.flowssh.data.backup

import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.BackupInspectResult
import org.iseroff.flowssh.domain.model.ExportedProfile
import org.iseroff.flowssh.domain.model.ExportedQuickCommand
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.ProfileBackupException
import org.iseroff.flowssh.domain.model.ProfileBackupPayload
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class ProfileBackupSerializer {

    fun encode(payload: ProfileBackupPayload, masterPassword: String? = null): String {
        val profilesJson = encodeProfilesArray(payload.profiles, includeSecrets = payload.includesSecrets)
        val root = JSONObject().apply {
            put("format", FORMAT_ID)
            put("version", payload.version)
            put("exportedAt", payload.exportedAt)
            put("includesSecrets", payload.includesSecrets)

            if (!masterPassword.isNullOrEmpty()) {
                val inner = JSONObject().put("profiles", profilesJson).toString()
                val blob = BackupCrypto.encrypt(inner, masterPassword)
                put("encrypted", true)
                put("kdf", blob.kdf)
                put("iterations", blob.iterations)
                put("salt", blob.saltBase64)
                put("iv", blob.ivBase64)
                put("ciphertext", blob.ciphertextBase64)
            } else {
                put("encrypted", false)
                put("profiles", profilesJson)
            }
        }
        return root.toString(2)
    }

    fun inspect(rawJson: String): BackupInspectResult {
        val root = parseRootObject(rawJson)
        validateHeader(root)

        val encrypted = root.optBoolean("encrypted", false)
        if (encrypted) {
            extractEncryptedBlob(root)
            return BackupInspectResult.Encrypted(rawJson)
        }

        val payload = parsePlainPayload(root)
        return BackupInspectResult.Plain(payload)
    }

    fun decode(rawJson: String, masterPassword: String? = null): ProfileBackupPayload {
        val root = parseRootObject(rawJson)
        validateHeader(root)

        val encrypted = root.optBoolean("encrypted", false)
        if (!encrypted) {
            return parsePlainPayload(root)
        }

        val password = masterPassword?.takeIf { it.isNotEmpty() }
            ?: throw ProfileBackupException.WrongPassword("Для импорта этого файла требуется мастер-пароль")

        val blob = extractEncryptedBlob(root)
        val decryptedJson = BackupCrypto.decrypt(blob, password)
        val innerRoot = try {
            JSONObject(decryptedJson)
        } catch (e: JSONException) {
            throw ProfileBackupException.InvalidFormat("Расшифрованные данные повреждены", e)
        }

        val profilesArray = innerRoot.optJSONArray("profiles")
            ?: throw ProfileBackupException.InvalidFormat("Отсутствует список профилей в резервной копии")

        val includesSecrets = root.optBoolean("includesSecrets", true)
        val profiles = parseProfilesArray(profilesArray, includesSecrets)
        return ProfileBackupPayload(
            version = root.getInt("version"),
            exportedAt = root.optString("exportedAt", ""),
            includesSecrets = includesSecrets,
            profiles = profiles
        )
    }

    private fun parseRootObject(rawJson: String): JSONObject {
        if (rawJson.isBlank()) {
            throw ProfileBackupException.InvalidFormat("Выбранный файл пуст")
        }
        return try {
            JSONObject(rawJson)
        } catch (e: JSONException) {
            throw ProfileBackupException.InvalidFormat("Некорректный JSON-файл резервной копии", e)
        }
    }

    private fun validateHeader(root: JSONObject) {
        if (!root.has("version")) {
            throw ProfileBackupException.InvalidFormat("В файле отсутствует поле version")
        }
        val version = try {
            root.getInt("version")
        } catch (e: JSONException) {
            throw ProfileBackupException.InvalidFormat("Некорректное значение version", e)
        }
        if (version != ProfileBackupPayload.CURRENT_VERSION) {
            throw ProfileBackupException.UnsupportedVersion(version)
        }
        val format = root.optString("format", FORMAT_ID)
        if (format != FORMAT_ID) {
            throw ProfileBackupException.InvalidFormat("Файл не является резервной копией FlowSSH")
        }
    }

    private fun extractEncryptedBlob(root: JSONObject): EncryptedBlob {
        val salt = root.optString("salt", "")
        val iv = root.optString("iv", "")
        val ciphertext = root.optString("ciphertext", "")
        val iterations = root.optInt("iterations", 0)
        val kdf = root.optString("kdf", BackupCrypto.KDF_ALGORITHM)

        if (salt.isBlank() || iv.isBlank() || ciphertext.isBlank() || iterations <= 0) {
            throw ProfileBackupException.InvalidFormat("Повреждены параметры шифрования в файле")
        }
        if (kdf != BackupCrypto.KDF_ALGORITHM) {
            throw ProfileBackupException.InvalidFormat("Неподдерживаемый алгоритм шифрования: $kdf")
        }
        return EncryptedBlob(
            kdf = kdf,
            iterations = iterations,
            saltBase64 = salt,
            ivBase64 = iv,
            ciphertextBase64 = ciphertext
        )
    }

    private fun parsePlainPayload(root: JSONObject): ProfileBackupPayload {
        val profilesArray = root.optJSONArray("profiles")
            ?: throw ProfileBackupException.InvalidFormat("В файле отсутствует массив profiles")
        val includesSecrets = root.optBoolean("includesSecrets", false)
        val profiles = parseProfilesArray(profilesArray, includesSecrets)
        return ProfileBackupPayload(
            version = root.getInt("version"),
            exportedAt = root.optString("exportedAt", ""),
            includesSecrets = includesSecrets,
            profiles = profiles
        )
    }

    private fun encodeProfilesArray(
        profiles: List<ExportedProfile>,
        includeSecrets: Boolean
    ): JSONArray {
        val array = JSONArray()
        profiles.forEach { profile ->
            val obj = JSONObject().apply {
                put("name", profile.name)
                put("host", profile.host)
                put("port", profile.port)
                put("username", profile.username)
                put("tag", profile.tag)
                put("authType", profile.authType.name)

                if (includeSecrets && profile.credentials != null) {
                    val creds = profile.credentials
                    if (creds.hasSecret || !creds.passphrase.isNullOrEmpty()) {
                        val credsObj = JSONObject().apply {
                            creds.password?.let { put("password", it) }
                            creds.privateKey?.let { put("privateKey", it) }
                            creds.passphrase?.let { put("passphrase", it) }
                        }
                        put("credentials", credsObj)
                    }
                }

                if (profile.quickCommands.isNotEmpty()) {
                    val cmdsArray = JSONArray()
                    profile.quickCommands.forEach { cmd ->
                        cmdsArray.put(
                            JSONObject().apply {
                                put("title", cmd.title)
                                put("command", cmd.command)
                                put("sortOrder", cmd.sortOrder)
                            }
                        )
                    }
                    put("quickCommands", cmdsArray)
                }
            }
            array.put(obj)
        }
        return array
    }

    private fun parseProfilesArray(
        array: JSONArray,
        includesSecrets: Boolean
    ): List<ExportedProfile> {
        val result = ArrayList<ExportedProfile>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
                ?: throw ProfileBackupException.InvalidFormat("Некорректный элемент профиля #$i")

            val host = obj.optString("host", "").trim()
            if (host.isEmpty()) {
                throw ProfileBackupException.InvalidFormat("У профиля #${i + 1} не указан хост")
            }

            val username = obj.optString("username", "").trim()
            if (username.isEmpty()) {
                throw ProfileBackupException.InvalidFormat("У профиля #${i + 1} не указан логин")
            }

            val port = if (obj.has("port")) obj.optInt("port", -1) else 22
            if (port !in 1..65535) {
                throw ProfileBackupException.InvalidFormat("У профиля #${i + 1} указан некорректный порт: $port")
            }

            val rawAuth = obj.optString("authType", AuthType.PASSWORD.name).trim()
            val authType = try {
                AuthType.valueOf(rawAuth)
            } catch (e: IllegalArgumentException) {
                throw ProfileBackupException.InvalidFormat("Неизвестный тип аутентификации: $rawAuth", e)
            }

            val name = obj.optString("name", "").trim().ifEmpty { host }
            val tag = obj.optString("tag", "").trim()

            val credentials = if (includesSecrets) {
                obj.optJSONObject("credentials")?.let { credsObj ->
                    val pwd = if (credsObj.has("password") && !credsObj.isNull("password")) {
                        credsObj.optString("password", "").takeIf { it.isNotEmpty() }
                    } else null
                    val key = if (credsObj.has("privateKey") && !credsObj.isNull("privateKey")) {
                        credsObj.optString("privateKey", "").takeIf { it.isNotBlank() }
                    } else null
                    val pass = if (credsObj.has("passphrase") && !credsObj.isNull("passphrase")) {
                        credsObj.optString("passphrase", "").takeIf { it.isNotEmpty() }
                    } else null
                    if (pwd != null || key != null || pass != null) {
                        HostCredentials(password = pwd, privateKey = key, passphrase = pass)
                    } else null
                }
            } else {
                null
            }

            val quickCommands = mutableListOf<ExportedQuickCommand>()
            val cmdsArray = obj.optJSONArray("quickCommands")
            if (cmdsArray != null) {
                for (j in 0 until cmdsArray.length()) {
                    val cmdObj = cmdsArray.optJSONObject(j) ?: continue
                    val title = cmdObj.optString("title", "").trim()
                    val command = cmdObj.optString("command", "").trim()
                    if (title.isNotEmpty() && command.isNotEmpty()) {
                        quickCommands += ExportedQuickCommand(
                            title = title,
                            command = command,
                            sortOrder = cmdObj.optInt("sortOrder", j)
                        )
                    }
                }
            }

            result += ExportedProfile(
                name = name,
                host = host,
                port = port,
                username = username,
                tag = tag,
                authType = authType,
                credentials = credentials,
                quickCommands = quickCommands
            )
        }
        return result
    }

    companion object {
        const val FORMAT_ID = "flowssh-profiles"
    }
}
