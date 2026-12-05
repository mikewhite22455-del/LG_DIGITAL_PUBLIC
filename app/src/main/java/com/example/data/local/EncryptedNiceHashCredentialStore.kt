package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.niceHashVaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lg_encrypted_nicehash_vault"
)

data class NiceHashReadOnlyCredentials(
    val apiKey: String = "",
    val apiSecret: String = "",
    val organizationId: String = ""
) {
    val isComplete: Boolean
        get() = apiKey.isNotBlank() && apiSecret.isNotBlank() && organizationId.isNotBlank()
}

/**
 * On-device AndroidKeyStore AES-256-GCM vault for optional NiceHash **read-only**
 * organization credentials (VMDS / view mining stats). Never logs plaintext.
 *
 * Callers must request NiceHash API keys with mining-view permissions only —
 * do not enable order / pool-switch scopes in production keys used here.
 */
class EncryptedNiceHashCredentialStore(private val context: Context) {

    private object Keys {
        val API_KEY = stringPreferencesKey("enc_nh_api_key")
        val API_SECRET = stringPreferencesKey("enc_nh_api_secret")
        val ORG_ID = stringPreferencesKey("enc_nh_org_id")
    }

    val credentialsFlow: Flow<NiceHashReadOnlyCredentials> =
        context.niceHashVaultDataStore.data
            .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .map { prefs ->
                NiceHashReadOnlyCredentials(
                    apiKey = decrypt(prefs[Keys.API_KEY]),
                    apiSecret = decrypt(prefs[Keys.API_SECRET]),
                    organizationId = decrypt(prefs[Keys.ORG_ID])
                )
            }

    suspend fun load(): NiceHashReadOnlyCredentials = credentialsFlow.first()

    suspend fun save(credentials: NiceHashReadOnlyCredentials) {
        context.niceHashVaultDataStore.edit { prefs ->
            prefs[Keys.API_KEY] = encrypt(sanitize(credentials.apiKey))
            prefs[Keys.API_SECRET] = encrypt(sanitize(credentials.apiSecret))
            prefs[Keys.ORG_ID] = encrypt(sanitize(credentials.organizationId))
        }
    }

    suspend fun clear() {
        save(NiceHashReadOnlyCredentials())
    }

    private fun sanitize(raw: String): String =
        raw.trim().replace("\u0000", "").take(512)

    private fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, packed, 0, iv.size)
        System.arraycopy(encrypted, 0, packed, iv.size, encrypted.size)
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decrypt(blob: String?): String {
        if (blob.isNullOrBlank()) return ""
        return runCatching {
            val packed = Base64.decode(blob, Base64.NO_WRAP)
            if (packed.size <= IV_SIZE) return ""
            val iv = packed.copyOfRange(0, IV_SIZE)
            val encrypted = packed.copyOfRange(IV_SIZE, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "lg_digital_nicehash_vmds_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12

        fun maskSecret(value: String): String {
            val trimmed = value.trim()
            if (trimmed.length <= 8) return "••••"
            return trimmed.take(4) + "••••" + trimmed.takeLast(4)
        }
    }
}
