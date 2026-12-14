package com.example.data.remote

import org.json.JSONObject
import java.io.InputStream

/** Reads only the selected Coinbase key file. Never logs, stores or uploads its contents. */
internal object CoinbaseKeyFile {
    private const val MAX_BYTES = 16 * 1024

    class Credential(val keyName: String, val privateKey: String) {
        override fun toString(): String = "CoinbaseCredential([redacted])"
    }

    fun read(input: InputStream): Credential {
        val bytes = ByteArray(MAX_BYTES + 1)
        try {
            var size = 0
            while (size < bytes.size) {
                val count = input.read(bytes, size, bytes.size - size)
                if (count == -1) break
                require(count > 0) { "Could not read the Coinbase key file." }
                size += count
            }
            require(size in 1..MAX_BYTES) { "The Coinbase key file is empty or too large." }
            val json = try {
                JSONObject(String(bytes, 0, size, Charsets.UTF_8).removePrefix("\uFEFF"))
            } catch (_: Exception) {
                error("The selected file is not Coinbase key JSON.")
            }
            val name = (json.opt("name") as? String)?.trim().orEmpty()
            val pem = (json.opt("privateKey") as? String)?.trim().orEmpty()
            CoinbaseCdpJwt.validateCredentials(name, pem)
            return Credential(name, pem)
        } finally {
            bytes.fill(0)
        }
    }
}
