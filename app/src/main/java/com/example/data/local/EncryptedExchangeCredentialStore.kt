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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.exchangeVaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lg_encrypted_exchange_vault"
)

data class EncryptedExchangeCredentials(
    val krakenApiKey: String = "",
    val krakenApiSecret: String = "",
    val coinbaseApiKey: String = "",
    val coinbaseApiSecret: String = "",
    val kucoinApiKey: String = "",
    val kucoinApiSecret: String = "",
    val kucoinPassphrase: String = "",
    val bitstampApiKey: String = "",
    val bitstampApiSecret: String = "",
    val binanceApiKey: String = "",
    val binanceApiSecret: String = "",
    val geminiApiKey: String = "",
    val geminiApiSecret: String = "",
    val ndaxUserId: String = "",
    val ndaxApiKey: String = "",
    val ndaxApiSecret: String = "",
    val dydxWalletAddress: String = "",
    val dydxSubaccountNumber: String = "0",
    val lgServerToken: String = "",
    val niceHashOrgId: String = "",
    val niceHashApiKey: String = "",
    val niceHashApiSecret: String = "",
    val miningTelemetryPairingToken: String = ""
) {
    val hasKraken: Boolean get() = krakenApiKey.isNotBlank() && krakenApiSecret.isNotBlank()
    val hasCoinbase: Boolean get() = coinbaseApiKey.isNotBlank() && coinbaseApiSecret.isNotBlank()
    val hasKuCoin: Boolean get() = kucoinApiKey.isNotBlank() && kucoinApiSecret.isNotBlank() && kucoinPassphrase.isNotBlank()
    val hasBitstamp: Boolean get() = bitstampApiKey.isNotBlank() && bitstampApiSecret.isNotBlank()
    val hasBinance: Boolean get() = binanceApiKey.isNotBlank() && binanceApiSecret.isNotBlank()
    val hasGemini: Boolean get() = geminiApiKey.isNotBlank() && geminiApiSecret.isNotBlank()
    val hasNdax: Boolean get() = ndaxUserId.isNotBlank() && ndaxApiKey.isNotBlank() && ndaxApiSecret.isNotBlank()
    val hasDydx: Boolean get() = dydxWalletAddress.startsWith("dydx1", ignoreCase = true) && dydxWalletAddress.length >= 30
    val hasLgServerToken: Boolean get() = lgServerToken.isNotBlank()
    val hasNiceHash: Boolean get() = niceHashOrgId.isNotBlank() && niceHashApiKey.isNotBlank() && niceHashApiSecret.isNotBlank()
    val hasMiningTelemetryPairingToken: Boolean get() = miningTelemetryPairingToken.isNotBlank()
}

/**
 * Hardware-backed AndroidKeyStore (AES-256-GCM) encrypted Jetpack DataStore vault
 * for storing Kraken Pro, Coinbase, KuCoin, and Bitstamp API credentials locally.
 *
 * Plaintext secrets are never written to disk or logged; every value is encrypted with
 * a unique 96-bit GCM IV before persistence.
 */
class EncryptedExchangeCredentialStore(private val context: Context) {

    private object Keys {
        val KRAKEN_KEY = stringPreferencesKey("enc_kraken_key")
        val KRAKEN_SECRET = stringPreferencesKey("enc_kraken_secret")
        val COINBASE_KEY = stringPreferencesKey("enc_coinbase_key")
        val COINBASE_SECRET = stringPreferencesKey("enc_coinbase_secret")
        val KUCOIN_KEY = stringPreferencesKey("enc_kucoin_key")
        val KUCOIN_SECRET = stringPreferencesKey("enc_kucoin_secret")
        val KUCOIN_PASSPHRASE = stringPreferencesKey("enc_kucoin_passphrase")
        val BITSTAMP_KEY = stringPreferencesKey("enc_bitstamp_key")
        val BITSTAMP_SECRET = stringPreferencesKey("enc_bitstamp_secret")
        val BINANCE_KEY = stringPreferencesKey("enc_binance_key")
        val BINANCE_SECRET = stringPreferencesKey("enc_binance_secret")
        val GEMINI_KEY = stringPreferencesKey("enc_gemini_key")
        val GEMINI_SECRET = stringPreferencesKey("enc_gemini_secret")
        val NDAX_USER_ID = stringPreferencesKey("enc_ndax_user_id")
        val NDAX_KEY = stringPreferencesKey("enc_ndax_key")
        val NDAX_SECRET = stringPreferencesKey("enc_ndax_secret")
        val DYDX_WALLET_ADDRESS = stringPreferencesKey("enc_dydx_wallet_address")
        val DYDX_SUBACCOUNT = stringPreferencesKey("enc_dydx_subaccount")
        val LG_SERVER_TOKEN = stringPreferencesKey("enc_lg_server_token")
        val NICEHASH_ORG_ID = stringPreferencesKey("enc_nicehash_org_id")
        val NICEHASH_API_KEY = stringPreferencesKey("enc_nicehash_api_key")
        val NICEHASH_API_SECRET = stringPreferencesKey("enc_nicehash_api_secret")
        val MINING_TELEMETRY_PAIRING_TOKEN = stringPreferencesKey("enc_mining_telemetry_pairing_token")
    }

    val credentialsFlow: Flow<EncryptedExchangeCredentials> = context.exchangeVaultDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            EncryptedExchangeCredentials(
                krakenApiKey = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.KRAKEN_KEY])),
                krakenApiSecret = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.KRAKEN_SECRET])),
                coinbaseApiKey = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.COINBASE_KEY])),
                coinbaseApiSecret = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.COINBASE_SECRET]), allowPemNewlines = true),
                kucoinApiKey = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.KUCOIN_KEY])),
                kucoinApiSecret = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.KUCOIN_SECRET])),
                kucoinPassphrase = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.KUCOIN_PASSPHRASE])),
                bitstampApiKey = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.BITSTAMP_KEY])),
                bitstampApiSecret = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.BITSTAMP_SECRET])),
                binanceApiKey = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.BINANCE_KEY])),
                binanceApiSecret = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.BINANCE_SECRET])),
                geminiApiKey = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.GEMINI_KEY])),
                geminiApiSecret = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.GEMINI_SECRET])),
                ndaxUserId = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.NDAX_USER_ID])),
                ndaxApiKey = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.NDAX_KEY])),
                ndaxApiSecret = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.NDAX_SECRET])),
                dydxWalletAddress = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.DYDX_WALLET_ADDRESS])).lowercase(),
                dydxSubaccountNumber = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.DYDX_SUBACCOUNT]))
                    .filter { it.isDigit() }
                    .ifBlank { "0" },
                lgServerToken = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.LG_SERVER_TOKEN])),
                niceHashOrgId = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.NICEHASH_ORG_ID])),
                niceHashApiKey = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.NICEHASH_API_KEY])),
                niceHashApiSecret = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.NICEHASH_API_SECRET])),
                miningTelemetryPairingToken = sanitizeHeaderCredential(decryptOrEmpty(prefs[Keys.MINING_TELEMETRY_PAIRING_TOKEN]))
            )
        }

    suspend fun getCredentials(): EncryptedExchangeCredentials = withContext(Dispatchers.IO) {
        credentialsFlow.first()
    }

    suspend fun saveKrakenCredentials(apiKey: String, apiSecret: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.KRAKEN_KEY, sanitizeHeaderCredential(apiKey))
            putOrRemoveEncrypted(prefs, Keys.KRAKEN_SECRET, sanitizeHeaderCredential(apiSecret))
        }
    }

    suspend fun saveCoinbaseCredentials(apiKey: String, apiSecret: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.COINBASE_KEY, sanitizeHeaderCredential(apiKey))
            putOrRemoveEncrypted(prefs, Keys.COINBASE_SECRET, sanitizeHeaderCredential(apiSecret, allowPemNewlines = true))
        }
    }

    suspend fun saveKuCoinCredentials(apiKey: String, apiSecret: String, passphrase: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.KUCOIN_KEY, sanitizeHeaderCredential(apiKey))
            putOrRemoveEncrypted(prefs, Keys.KUCOIN_SECRET, sanitizeHeaderCredential(apiSecret))
            putOrRemoveEncrypted(prefs, Keys.KUCOIN_PASSPHRASE, sanitizeHeaderCredential(passphrase))
        }
    }

    suspend fun saveBitstampCredentials(apiKey: String, apiSecret: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.BITSTAMP_KEY, sanitizeHeaderCredential(apiKey))
            putOrRemoveEncrypted(prefs, Keys.BITSTAMP_SECRET, sanitizeHeaderCredential(apiSecret))
        }
    }

    suspend fun saveBinanceCredentials(apiKey: String, apiSecret: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.BINANCE_KEY, sanitizeHeaderCredential(apiKey))
            putOrRemoveEncrypted(prefs, Keys.BINANCE_SECRET, sanitizeHeaderCredential(apiSecret))
        }
    }

    suspend fun saveGeminiCredentials(apiKey: String, apiSecret: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.GEMINI_KEY, sanitizeHeaderCredential(apiKey))
            putOrRemoveEncrypted(prefs, Keys.GEMINI_SECRET, sanitizeHeaderCredential(apiSecret))
        }
    }

    suspend fun saveNdaxCredentials(userId: String, apiKey: String, apiSecret: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.NDAX_USER_ID, sanitizeHeaderCredential(userId))
            putOrRemoveEncrypted(prefs, Keys.NDAX_KEY, sanitizeHeaderCredential(apiKey))
            putOrRemoveEncrypted(prefs, Keys.NDAX_SECRET, sanitizeHeaderCredential(apiSecret))
        }
    }

    suspend fun saveDydxCredentials(walletAddress: String, subaccountNumber: String = "0") = withContext(Dispatchers.IO) {
        val cleanAddress = sanitizeHeaderCredential(walletAddress).lowercase()
        val cleanSubaccount = sanitizeHeaderCredential(subaccountNumber).filter { it.isDigit() }.ifBlank { "0" }
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.DYDX_WALLET_ADDRESS, cleanAddress)
            if (cleanAddress.isBlank()) {
                prefs.remove(Keys.DYDX_SUBACCOUNT)
            } else {
                putOrRemoveEncrypted(prefs, Keys.DYDX_SUBACCOUNT, cleanSubaccount)
            }
        }
    }

    suspend fun saveLgServerToken(token: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.LG_SERVER_TOKEN, sanitizeHeaderCredential(token))
        }
    }

    suspend fun saveNiceHashCredentials(orgId: String, apiKey: String, apiSecret: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.NICEHASH_ORG_ID, sanitizeHeaderCredential(orgId))
            putOrRemoveEncrypted(prefs, Keys.NICEHASH_API_KEY, sanitizeHeaderCredential(apiKey))
            putOrRemoveEncrypted(prefs, Keys.NICEHASH_API_SECRET, sanitizeHeaderCredential(apiSecret))
        }
    }

    suspend fun saveMiningTelemetryPairingToken(token: String) = withContext(Dispatchers.IO) {
        val cleaned = sanitizeHeaderCredential(token)
        context.exchangeVaultDataStore.edit { prefs ->
            putOrRemoveEncrypted(prefs, Keys.MINING_TELEMETRY_PAIRING_TOKEN, cleaned)
        }
    }

    suspend fun clearExchange(exchangeId: String) = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { prefs ->
            when (exchangeId.lowercase()) {
                "kraken" -> {
                    prefs.remove(Keys.KRAKEN_KEY)
                    prefs.remove(Keys.KRAKEN_SECRET)
                }
                "coinbase" -> {
                    prefs.remove(Keys.COINBASE_KEY)
                    prefs.remove(Keys.COINBASE_SECRET)
                }
                "kucoin" -> {
                    prefs.remove(Keys.KUCOIN_KEY)
                    prefs.remove(Keys.KUCOIN_SECRET)
                    prefs.remove(Keys.KUCOIN_PASSPHRASE)
                }
                "bitstamp" -> {
                    prefs.remove(Keys.BITSTAMP_KEY)
                    prefs.remove(Keys.BITSTAMP_SECRET)
                }
                "binance" -> {
                    prefs.remove(Keys.BINANCE_KEY)
                    prefs.remove(Keys.BINANCE_SECRET)
                }
                "gemini" -> {
                    prefs.remove(Keys.GEMINI_KEY)
                    prefs.remove(Keys.GEMINI_SECRET)
                }
                "ndax" -> {
                    prefs.remove(Keys.NDAX_USER_ID)
                    prefs.remove(Keys.NDAX_KEY)
                    prefs.remove(Keys.NDAX_SECRET)
                }
                "dydx" -> {
                    prefs.remove(Keys.DYDX_WALLET_ADDRESS)
                    prefs.remove(Keys.DYDX_SUBACCOUNT)
                }
                "lg_server" -> prefs.remove(Keys.LG_SERVER_TOKEN)
                "nicehash" -> {
                    prefs.remove(Keys.NICEHASH_ORG_ID)
                    prefs.remove(Keys.NICEHASH_API_KEY)
                    prefs.remove(Keys.NICEHASH_API_SECRET)
                }
                "mining_telemetry" -> prefs.remove(Keys.MINING_TELEMETRY_PAIRING_TOKEN)
            }
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        context.exchangeVaultDataStore.edit { it.clear() }
    }

    private fun putOrRemoveEncrypted(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: Preferences.Key<String>,
        plaintext: String
    ) {
        if (plaintext.isBlank()) {
            prefs.remove(key)
        } else {
            prefs[key] = encrypt(plaintext)
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).apply {
            init(spec)
        }.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptOrEmpty(encoded: String?): String {
        if (encoded.isNullOrBlank()) return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 14) return ""
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || combined.size <= 1 + ivLen) return ""
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrDefault("")
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "lg_digital_exchange_vault_aes256_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        /**
         * Strips accidental multi-line clipboard junk, newlines (0x0a/0x0d), control chars,
         * and whitespace from API keys/secrets so OkHttp headers never fail with
         * "Unexpected char 0x0a" or leak pasted notes.
         */
        fun sanitizeHeaderCredential(raw: String, allowPemNewlines: Boolean = false): String {
            if (raw.isBlank()) return ""
            val trimmed = raw.trim().trim('"', '\'')
            if (allowPemNewlines && trimmed.contains("BEGIN") && trimmed.contains("PRIVATE KEY")) {
                return trimmed.replace("\r\n", "\n").replace('\r', '\n').trim()
            }
            val firstLine = trimmed
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
            return buildString(firstLine.length) {
                for (ch in firstLine) {
                    val code = ch.code
                    if (code in 0x21..0x7E && ch != '"' && ch != '\'') {
                        append(ch)
                    }
                }
            }
        }

        fun maskSecret(value: String): String {
            val cleaned = sanitizeHeaderCredential(value)
            if (cleaned.isEmpty()) return "Not set"
            if (cleaned.length <= 6) return "••••••"
            return "••••••${cleaned.takeLast(4)}"
        }
    }
}
