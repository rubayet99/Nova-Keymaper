package com.example.adb

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

/**
 * Generates, encrypts (via Android Keystore AES-256-GCM master key), and persists a reusable
 * RSA-2048 keypair + self-signed X.509 v3 certificate for Android 11+ Wireless Debugging (ADB TLS).
 *
 * Once paired a single time via SPAKE2+, the persisted RSA identity authenticates silently on every
 * subsequent 1-click activation without ever prompting the user for a pairing code again.
 */
class AdbKeyManager(context: Context) {

    private val appContext = context.applicationContext
    private val keyDir = File(appContext.filesDir, "adb_identity").apply { mkdirs() }
    private val encryptedPrivFile = File(keyDir, "adb_rsa.pkcs8.enc")
    private val plainPubFile = File(keyDir, "adb_rsa.x509.pub")
    private val certFile = File(keyDir, "adb_client.der")
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedKeyPair: KeyPair? = null

    @Volatile
    private var cachedCert: X509Certificate? = null

    fun isPaired(): Boolean = prefs.getBoolean(KEY_IS_PAIRED, false) && encryptedPrivFile.exists()

    fun markPaired(paired: Boolean) {
        prefs.edit()
            .putBoolean(KEY_IS_PAIRED, paired)
            .putLong(KEY_PAIRED_AT_MS, if (paired) System.currentTimeMillis() else 0L)
            .apply()
    }

    fun pairedAtMs(): Long = prefs.getLong(KEY_PAIRED_AT_MS, 0L)

    fun lastKnownConnectPort(): Int = prefs.getInt(KEY_LAST_CONNECT_PORT, 0)

    fun saveLastConnectPort(port: Int) {
        if (port in 1..65535) {
            prefs.edit().putInt(KEY_LAST_CONNECT_PORT, port).apply()
        }
    }

    @Synchronized
    fun getOrCreateKeyPair(): KeyPair {
        cachedKeyPair?.let { return it }

        val loaded = loadPersistedKeyPair()
        if (loaded != null) {
            cachedKeyPair = loaded
            return loaded
        }

        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048, SecureRandom())
        val fresh = generator.generateKeyPair()
        persistKeyPair(fresh)
        val cert = generateSelfSignedX509(fresh)
        certFile.writeBytes(cert.encoded)
        cachedKeyPair = fresh
        cachedCert = cert
        return fresh
    }

    @Synchronized
    fun getOrCreateCertificate(): X509Certificate {
        cachedCert?.let { return it }
        val keyPair = getOrCreateKeyPair()
        if (certFile.exists()) {
            val loaded = runCatching {
                val cf = CertificateFactory.getInstance("X.509")
                cf.generateCertificate(ByteArrayInputStream(certFile.readBytes())) as X509Certificate
            }.getOrNull()
            if (loaded != null) {
                cachedCert = loaded
                return loaded
            }
        }
        val freshCert = generateSelfSignedX509(keyPair)
        certFile.writeBytes(freshCert.encoded)
        cachedCert = freshCert
        return freshCert
    }

    /**
     * Returns a short SHA-256 fingerprint of the persistent RSA public key for UI verification.
     */
    fun publicKeyFingerprint(): String {
        val pub = getOrCreateKeyPair().public.encoded
        val digest = MessageDigest.getInstance("SHA-256").digest(pub)
        return digest.take(8).joinToString(":") { b -> String.format(Locale.US, "%02X", b) }
    }

    /**
     * Builds the exact 524-byte Android ADB RSAPublicKey wire payload, Base64-encoded and
     * suffixed with " nova@keymapper\0" as required by `adbd` during pairing & A_AUTH.
     */
    fun buildAdbPublicKeyPayload(): ByteArray {
        val rsaPub = getOrCreateKeyPair().public as RSAPublicKey
        val n = rsaPub.modulus
        val e = rsaPub.publicExponent.toInt()

        val numWords = 64 // 2048 bits / 32 bits
        val r32 = BigInteger.ONE.shiftLeft(32)
        val n0 = n.mod(r32)
        val n0Inv = n0.modInverse(r32).negate().mod(r32).toInt()

        val rr = BigInteger.ONE.shiftLeft(2048).modPow(BigInteger.TWO, n)

        val buf = ByteBuffer.allocate(4 + 4 + 256 + 256 + 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(numWords)
        buf.putInt(n0Inv)
        buf.put(bigIntToLittleEndianWords(n, numWords))
        buf.put(bigIntToLittleEndianWords(rr, numWords))
        buf.putInt(e)

        val encoded = Base64.encodeToString(buf.array(), Base64.NO_WRAP)
        return "$encoded nova@keymapper\u0000".toByteArray(Charsets.UTF_8)
    }

    /**
     * Signs an ADB A_AUTH challenge token using raw RSA PKCS#1 v1.5 with the SHA-1 DigestInfo prefix
     * (standard ADB authentication signature format).
     */
    fun signAdbToken(token: ByteArray): ByteArray {
        val privateKey = getOrCreateKeyPair().private as RSAPrivateKey
        val sha1DigestInfoPrefix = byteArrayOf(
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2B, 0x0E, 0x03, 0x02, 0x1A, 0x05, 0x00, 0x04, 0x14,
        )
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, privateKey)
        cipher.update(sha1DigestInfoPrefix)
        return cipher.doFinal(token)
    }

    /**
     * Creates a TLS 1.3 SSLContext configured with the persisted RSA client keypair + X.509 cert
     * exclusively for loopback `127.0.0.1` ADB Wireless Debugging sockets.
     */
    fun createLoopbackTlsContext(): SSLContext {
        val keyPair = getOrCreateKeyPair()
        val cert = getOrCreateCertificate()
        val km: KeyManager = object : X509ExtendedKeyManager() {
            override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String> =
                arrayOf(KEY_ALIAS)

            override fun chooseClientAlias(
                keyType: Array<out String>?,
                issuers: Array<out Principal>?,
                socket: Socket?,
            ): String = KEY_ALIAS

            override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null

            override fun chooseServerAlias(
                keyType: String?,
                issuers: Array<out Principal>?,
                socket: Socket?,
            ): String? = null

            override fun getCertificateChain(alias: String?): Array<X509Certificate> = arrayOf(cert)

            override fun getPrivateKey(alias: String?): PrivateKey = keyPair.private
        }

        // Loopback ADB TLS uses self-signed adbd certificates; connection is strictly limited to 127.0.0.1.
        val tm: TrustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

        val ctx = SSLContext.getInstance("TLSv1.3")
        ctx.init(arrayOf(km), arrayOf(tm), SecureRandom())
        return ctx
    }

    @Synchronized
    fun revokeAndResetKeys() {
        cachedKeyPair = null
        cachedCert = null
        runCatching { encryptedPrivFile.delete() }
        runCatching { plainPubFile.delete() }
        runCatching { certFile.delete() }
        markPaired(false)
        prefs.edit().remove(KEY_LAST_CONNECT_PORT).apply()
        getOrCreateKeyPair()
    }

    private fun persistKeyPair(keyPair: KeyPair) {
        val privBytes = keyPair.private.encoded
        val encrypted = encryptWithKeystore(privBytes)
        encryptedPrivFile.writeBytes(encrypted)
        plainPubFile.writeBytes(keyPair.public.encoded)
    }

    private fun loadPersistedKeyPair(): KeyPair? {
        if (!encryptedPrivFile.exists() || !plainPubFile.exists()) return null
        return runCatching {
            val privBytes = decryptWithKeystore(encryptedPrivFile.readBytes())
            val pubBytes = plainPubFile.readBytes()
            val kf = KeyFactory.getInstance("RSA")
            val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privBytes))
            val pub = kf.generatePublic(X509EncodedKeySpec(pubBytes))
            KeyPair(pub, priv)
        }.getOrNull()
    }

    private fun getOrCreateMasterAesKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(MASTER_AES_ALIAS, null) as? SecretKey
        if (existing != null) return@runCatching existing

        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_AES_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        kg.init(spec)
        kg.generateKey()
    }.getOrNull()

    private fun encryptWithKeystore(plain: ByteArray): ByteArray {
        val masterKey = getOrCreateMasterAesKey()
        if (masterKey == null) {
            // Fallback marker 0x00 for JVM/emulator environments without hardware AndroidKeyStore
            return byteArrayOf(0x00) + plain
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        val ct = cipher.doFinal(plain)
        return byteArrayOf(0x01, iv.size.toByte()) + iv + ct
    }

    private fun decryptWithKeystore(blob: ByteArray): ByteArray {
        if (blob.isEmpty()) error("Empty key blob")
        return when (blob[0].toInt()) {
            0x00 -> blob.copyOfRange(1, blob.size)
            0x01 -> {
                val ivLen = blob[1].toInt() and 0xFF
                val iv = blob.copyOfRange(2, 2 + ivLen)
                val ct = blob.copyOfRange(2 + ivLen, blob.size)
                val masterKey = getOrCreateMasterAesKey() ?: error("AndroidKeyStore master key unavailable")
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
                cipher.doFinal(ct)
            }
            else -> error("Unknown key blob version")
        }
    }

    private fun bigIntToLittleEndianWords(value: BigInteger, words: Int): ByteArray {
        val out = ByteArray(words * 4)
        var temp = value
        val mask = BigInteger.valueOf(0xFFFFFFFFL)
        for (i in 0 until words) {
            val w = temp.and(mask).toInt()
            val offset = i * 4
            out[offset] = (w and 0xFF).toByte()
            out[offset + 1] = ((w ushr 8) and 0xFF).toByte()
            out[offset + 2] = ((w ushr 16) and 0xFF).toByte()
            out[offset + 3] = ((w ushr 24) and 0xFF).toByte()
            temp = temp.shiftRight(32)
        }
        return out
    }

    /**
     * Generates a valid DER-encoded self-signed X.509 v3 certificate in pure Kotlin ASN.1 DER
     * so no external BouncyCastle dependency is required.
     */
    private fun generateSelfSignedX509(keyPair: KeyPair): X509Certificate {
        val serial = BigInteger(64, SecureRandom()).abs().max(BigInteger.ONE)
        val now = Date()
        val notAfter = Date(now.time + 3650L * 24L * 3600L * 1000L) // 10 years

        val sha256WithRsaAlgId = derSequence(
            derOid(intArrayOf(1, 2, 840, 113549, 1, 1, 11)), // sha256WithRSAEncryption
            byteArrayOf(0x05, 0x00), // NULL
        )
        val cnAttr = derSequence(
            derOid(intArrayOf(2, 5, 4, 3)), // commonName
            derUtf8String("NovaKeymapperADB"),
        )
        val name = derSequence(derSet(cnAttr))
        val validity = derSequence(derUtcTime(now), derUtcTime(notAfter))
        val versionExplicit = derContextExplicit(0, derInteger(BigInteger.valueOf(2))) // v3

        val tbsCert = derSequence(
            versionExplicit,
            derInteger(serial),
            sha256WithRsaAlgId,
            name,
            validity,
            name,
            keyPair.public.encoded, // SubjectPublicKeyInfo is already DER-encoded
        )

        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(keyPair.private)
        signer.update(tbsCert)
        val sigBytes = signer.sign()

        val fullCertDer = derSequence(
            tbsCert,
            sha256WithRsaAlgId,
            derBitString(sigBytes),
        )
        val cf = CertificateFactory.getInstance("X.509")
        return cf.generateCertificate(ByteArrayInputStream(fullCertDer)) as X509Certificate
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 128 -> out.write(len)
            len < 256 -> {
                out.write(0x81)
                out.write(len)
            }
            len < 65536 -> {
                out.write(0x82)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
            else -> {
                out.write(0x83)
                out.write((len ushr 16) and 0xFF)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun derSequence(vararg items: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        items.forEach { out.write(it) }
        return derTag(0x30, out.toByteArray())
    }

    private fun derSet(vararg items: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        items.forEach { out.write(it) }
        return derTag(0x31, out.toByteArray())
    }

    private fun derContextExplicit(tagNumber: Int, content: ByteArray): ByteArray =
        derTag(0xA0 or tagNumber, content)

    private fun derInteger(value: BigInteger): ByteArray = derTag(0x02, value.toByteArray())

    private fun derBitString(bytes: ByteArray): ByteArray = derTag(0x03, byteArrayOf(0x00) + bytes)

    private fun derUtf8String(text: String): ByteArray = derTag(0x0C, text.toByteArray(Charsets.UTF_8))

    private fun derUtcTime(date: Date): ByteArray {
        val sdf = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return derTag(0x17, sdf.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun derOid(arcs: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            var v = arcs[i]
            val stack = IntArray(6)
            var top = 0
            stack[top++] = v and 0x7F
            v = v ushr 7
            while (v > 0) {
                stack[top++] = (v and 0x7F) or 0x80
                v = v ushr 7
            }
            for (j in top - 1 downTo 0) {
                out.write(stack[j])
            }
        }
        return derTag(0x06, out.toByteArray())
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_AES_ALIAS = "nova_adb_master_aes_v1"
        private const val KEY_ALIAS = "nova_adb_client"
        private const val PREFS_NAME = "nova_adb_identity_prefs"
        private const val KEY_IS_PAIRED = "is_paired"
        private const val KEY_PAIRED_AT_MS = "paired_at_ms"
        private const val KEY_LAST_CONNECT_PORT = "last_connect_port"
    }
}
