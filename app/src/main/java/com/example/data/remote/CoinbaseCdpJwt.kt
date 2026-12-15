package com.example.data.remote

import org.json.JSONObject
import java.math.BigInteger
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/** Request-bound, two-minute Coinbase App JWTs for explicitly allowed brokerage endpoints. */
internal object CoinbaseCdpJwt {
    const val ACCOUNT_PATH = "/api/v3/brokerage/accounts"
    const val ACCOUNT_URI = "GET api.coinbase.com" + ACCOUNT_PATH
    private val random = SecureRandom()
    private val p256Order = BigInteger("FFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551", 16)
    private val keyNamePattern = Regex("organizations/[A-Za-z0-9_-]{1,128}/apiKeys/[A-Za-z0-9_-]{1,128}")
    private val pemPattern = Regex("""-----BEGIN (EC PRIVATE KEY|PRIVATE KEY)-----\s*([A-Za-z0-9+/=\s]+?)\s*-----END \1-----""")
    // id-ecPublicKey and prime256v1. Coinbase's default SEC1 PEM is wrapped into PKCS#8 for JCA.
    private val p256Algorithm = byteArrayOf(0x30, 0x13, 0x06, 0x07, 0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(),
        0x3D, 0x02, 0x01, 0x06, 0x08, 0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x03, 0x01, 0x07)

    fun needsCdpEcdsa(keyName: String, secret: String): Boolean =
        keyName.startsWith("organizations/") || secret.contains("PRIVATE KEY-----")

    fun accountToken(
        keyName: String,
        pem: String,
        nowSeconds: Long = System.currentTimeMillis() / 1000L
    ): String = requestToken(keyName, pem, ACCOUNT_URI, nowSeconds)

    internal fun requestToken(keyName: String, pem: String, uri: String,
                              nowSeconds: Long = System.currentTimeMillis()/1000L): String {
        require(uri == ACCOUNT_URI || uri == "POST api.coinbase.com/api/v3/brokerage/orders" ||
            uri == "GET api.coinbase.com/api/v3/brokerage/key_permissions" ||
            uri == "GET api.coinbase.com/api/v3/brokerage/transaction_summary" ||
            uri.matches(Regex("GET api[.]coinbase[.]com/api/v3/brokerage/products/[A-Z0-9]{2,12}-(CAD|USD)")) ||
            uri.matches(Regex("GET api[.]coinbase[.]com/api/v3/brokerage/orders/historical/[a-zA-Z0-9-]{1,80}")))
        require(keyNamePattern.matches(keyName)) {
            "Enter the full Coinbase CDP API Key Name (organizations/…/apiKeys/…)."
        }
        val key = parseP256(pem)
        return try {
            val nonce = ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
            val header = JSONObject().put("alg", "ES256").put("typ", "JWT").put("kid", keyName).put("nonce", nonce)
            val payload = JSONObject().put("sub", keyName).put("iss", "cdp").put("nbf", nowSeconds)
                .put("exp", nowSeconds + 120L).put("uri", uri)
            val data = encode(header.toString().toByteArray(Charsets.UTF_8)) + "." +
                encode(payload.toString().toByteArray(Charsets.UTF_8))
            val signature = Signature.getInstance("SHA256withECDSA").run {
                initSign(key)
                update(data.toByteArray(Charsets.US_ASCII))
                sign()
            }
            data + "." + encode(toJoseSignature(signature))
        } catch (_: Exception) {
            error("Could not sign the Coinbase account request. Re-enter a Coinbase CDP ECDSA private key.")
        }
    }

    /** Legacy saved bearer tokens can only be used until expiry. Coinbase still validates signatures. */
    fun readExistingBearer(token: String, nowSeconds: Long = System.currentTimeMillis() / 1000L): String {
        val claims = try {
            val parts = token.split('.')
            require(parts.size == 3 && parts.all { it.matches(Regex("[A-Za-z0-9_-]+")) })
            JSONObject(String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8))
        } catch (_: Exception) {
            error("Invalid Coinbase bearer token. Save a CDP ECDSA key name and private key instead.")
        }
        val exp = claims.optLong("exp", -1)
        check(exp > nowSeconds) {
            "The saved Coinbase token expired. Save a CDP ECDSA key name and private key instead."
        }
        check(claims.optLong("nbf", 0) <= nowSeconds) {
            "The saved Coinbase token is not valid yet. Check the device clock."
        }
        val uri = claims.optString("uri")
        check(uri.isBlank() || uri == ACCOUNT_URI) {
            "The saved Coinbase token is not for account reads. Save a CDP ECDSA key name and private key instead."
        }
        return token
    }

    private fun parseP256(pem: String): ECPrivateKey = try {
        require(pem.length in 1..4096)
        val normalized = pem.trim().trim('"', '\'')
            .replace("\\r\\n", "\n").replace("\\n", "\n").replace("\\r", "\n")
        val match = checkNotNull(pemPattern.matchEntire(normalized))
        val raw = Base64.getDecoder().decode(match.groupValues[2].filterNot(Char::isWhitespace))
        val pkcs8 = if (match.groupValues[1] == "EC PRIVATE KEY") {
            // A canonical P-256 key uses a 32-byte scalar; reject other/malformed SEC1 keys before wrapping.
            val seq = DerReader(raw).readOnly(0x30)
            val keyParts = DerReader(seq)
            require(keyParts.read(0x02).contentEquals(byteArrayOf(1)))
            require(keyParts.read(0x04).size == 32)
            if (keyParts.peek() == 0xa0) {
                require(keyParts.read(0xa0).contentEquals(p256Algorithm.copyOfRange(11, p256Algorithm.size)))
            }
            if (keyParts.peek() == 0xa1) keyParts.read(0xa1)
            require(keyParts.done())
            der(0x30, byteArrayOf(2, 1, 0) + p256Algorithm + der(0x04, raw))
        } else raw
        val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(pkcs8)) as ECPrivateKey
        require(key.params.order == p256Order && key.s.signum() > 0 && key.s < p256Order)
        key
    } catch (_: Exception) {
        error("Invalid Coinbase private key. Choose ECDSA (not Ed25519) and paste the full PEM, including BEGIN and END lines.")
    }

    private fun toJoseSignature(value: ByteArray): ByteArray {
        val seq = DerReader(DerReader(value).readOnly(0x30))
        fun component(): ByteArray {
            val integer = seq.read(0x02)
            require(integer.isNotEmpty() && integer[0] >= 0)
            val unsigned = if (integer.size > 1 && integer[0] == 0.toByte()) integer.copyOfRange(1, integer.size) else integer
            require(unsigned.size <= 32)
            return ByteArray(32 - unsigned.size) + unsigned
        }
        val raw = component() + component()
        require(seq.done())
        return raw
    }

    private fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun der(tag: Int, content: ByteArray): ByteArray {
        val n = content.size
        require(n < 65_536)
        val len = when {
            n < 128 -> byteArrayOf(n.toByte())
            n < 256 -> byteArrayOf(0x81.toByte(), n.toByte())
            else -> byteArrayOf(0x82.toByte(), (n shr 8).toByte(), n.toByte())
        }
        return byteArrayOf(tag.toByte()) + len + content
    }

    private class DerReader(private val bytes: ByteArray) {
        private var offset = 0
        fun peek() = bytes.getOrNull(offset)?.toInt()?.and(0xff)
        fun done() = offset == bytes.size
        private fun next() = bytes[offset++].toInt() and 0xff
        fun readOnly(expectedTag: Int) = read(expectedTag).also { require(done()) }
        fun read(expectedTag: Int): ByteArray {
            require(next() == expectedTag)
            val first = next()
            val size = if (first < 128) first else {
                val n = first and 0x7f
                require(n in 1..2)
                var len = 0
                repeat(n) { len = (len shl 8) or next() }
                len
            }
            require(size <= bytes.size - offset)
            return bytes.copyOfRange(offset, offset + size).also { offset += size }
        }
    }
}
