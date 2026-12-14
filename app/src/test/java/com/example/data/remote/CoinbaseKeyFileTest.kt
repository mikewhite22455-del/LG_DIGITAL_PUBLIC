package com.example.data.remote

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class CoinbaseKeyFileTest {
    private val name = "organizations/fixture/apiKeys/view-key"
    private fun pem(curve: String): String {
        val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(curve)) }
            .generateKeyPair()
        return "-----BEGIN PRIVATE KEY-----\n" +
            Base64.getMimeEncoder(64, byteArrayOf(10)).encodeToString(pair.private.encoded) +
            "\n-----END PRIVATE KEY-----"
    }

    @Test fun importsMatchingFieldsFromCoinbaseJsonWithoutFlatteningPem() {
        val secret = pem("secp256r1")
        val file = JSONObject().put("name", name).put("privateKey", secret).toString()
        val input = CoinbaseKeyFile.read(("\uFEFF" + file).byteInputStream())
        assertEquals(name, input.keyName)
        assertEquals(secret, input.privateKey)
        assertFalse(input.toString().contains(name))
        assertFalse(input.toString().contains("BEGIN"))
    }

    @Test fun rejectsMissingNameAbbreviatedIdAndNonEcdsaOrWrongCurve() {
        val secret = pem("secp256r1")
        for (json in listOf(
            JSONObject().put("privateKey", secret),
            JSONObject().put("name", "view-key").put("privateKey", secret),
            JSONObject().put("name", name).put("privateKey", "not-a-pem"),
            JSONObject().put("name", name).put("privateKey", pem("secp384r1"))
        )) {
            val error = runCatching { CoinbaseKeyFile.read(json.toString().byteInputStream()) }.exceptionOrNull()
            assertNotNull(error)
            assertFalse(error!!.message.orEmpty().contains(secret))
        }
    }

    @Test fun rejectsAnOversizedOrNonJsonFile() {
        for (raw in listOf("", "a".repeat(16 * 1024 + 1), "not a Coinbase file")) {
            assertTrue(runCatching { CoinbaseKeyFile.read(raw.byteInputStream()) }.isFailure)
        }
    }
}
