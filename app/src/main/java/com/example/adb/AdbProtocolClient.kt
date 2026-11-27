package com.example.adb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.net.ssl.SSLSocket

sealed class AdbShellResult {
    data class Success(val stdout: String) : AdbShellResult()
    data class Failure(val reason: String) : AdbShellResult()
}

/**
 * Complete local loopback ADB client (`127.0.0.1:<connectPort>`) supporting:
 * - Android 11+ `A_STLS` TLS 1.3 upgrade authenticated silently via the persisted RSA certificate
 * - Legacy `A_AUTH` RSA challenge-response (`ADB_AUTH_TOKEN` -> `ADB_AUTH_SIGNATURE` -> `ADB_AUTH_RSAPUBLICKEY`)
 * - `A_OPEN("shell:<cmd>\0")` stream execution to launch the bundled UID 2000 `InputInjectorMain` daemon
 */
class AdbProtocolClient(
    private val keyManager: AdbKeyManager,
) {
    suspend fun executeShellCommand(
        port: Int,
        command: String,
        timeoutMs: Int = 7000,
    ): AdbShellResult = withContext(Dispatchers.IO) {
        if (port !in 1..65535) {
            return@withContext AdbShellResult.Failure("Invalid ADB connect port ($port).")
        }

        var rawSocket: Socket? = null
        var activeSocket: Socket? = null
        try {
            val plain = Socket().apply {
                soTimeout = timeoutMs
                tcpNoDelay = true
                connect(InetSocketAddress("127.0.0.1", port), timeoutMs)
            }
            rawSocket = plain
            activeSocket = plain

            var input = DataInputStream(plain.getInputStream())
            var output = DataOutputStream(plain.getOutputStream())

            // Send A_CNXN
            writePacket(
                output,
                A_CNXN,
                ADB_PROTOCOL_VERSION,
                MAX_PAYLOAD,
                "host::features=shell_v2,cmd,stat_v2\u0000".toByteArray(Charsets.UTF_8),
            )

            var connected = false
            var signedOnce = false
            var authAttempts = 0

            while (!connected && authAttempts < 6) {
                authAttempts++
                val pkt = readPacket(input)
                    ?: return@withContext AdbShellResult.Failure("ADB daemon closed socket during handshake.")

                when (pkt.command) {
                    A_CNXN -> {
                        connected = true
                    }
                    A_STLS -> {
                        // Acknowledge TLS upgrade and wrap socket with our persistent RSA client cert
                        writePacket(output, A_STLS, A_STLS_VERSION, 0, ByteArray(0))
                        val tlsContext = keyManager.createLoopbackTlsContext()
                        val ssl = tlsContext.socketFactory.createSocket(
                            plain,
                            "127.0.0.1",
                            port,
                            true,
                        ) as SSLSocket
                        ssl.soTimeout = timeoutMs
                        ssl.enabledProtocols = ssl.supportedProtocols.filter {
                            it == "TLSv1.3" || it == "TLSv1.2"
                        }.toTypedArray()
                        ssl.startHandshake()
                        activeSocket = ssl
                        input = DataInputStream(ssl.inputStream)
                        output = DataOutputStream(ssl.outputStream)
                    }
                    A_AUTH -> {
                        if (pkt.arg0 == ADB_AUTH_TOKEN) {
                            if (!signedOnce) {
                                signedOnce = true
                                val sig = keyManager.signAdbToken(pkt.payload)
                                writePacket(output, A_AUTH, ADB_AUTH_SIGNATURE, 0, sig)
                            } else {
                                val pubKey = keyManager.buildAdbPublicKeyPayload()
                                writePacket(output, A_AUTH, ADB_AUTH_RSAPUBLICKEY, 0, pubKey)
                            }
                        } else {
                            return@withContext AdbShellResult.Failure("Unsupported ADB_AUTH subtype: ${pkt.arg0}")
                        }
                    }
                    else -> {
                        return@withContext AdbShellResult.Failure("Unexpected ADB packet 0x${pkt.command.toString(16)} before A_CNXN.")
                    }
                }
            }

            if (!connected) {
                return@withContext AdbShellResult.Failure("ADB authentication failed — pair this device once in Wireless Activation first.")
            }

            // Open shell stream
            val localId = 1
            val openPayload = "shell:$command\u0000".toByteArray(Charsets.UTF_8)
            writePacket(output, A_OPEN, localId, 0, openPayload)

            val stdout = ByteArrayOutputStream()
            var remoteId = 0
            var done = false
            var reads = 0
            while (!done && reads < 64) {
                reads++
                val pkt = readPacket(input) ?: break
                when (pkt.command) {
                    A_OKAY -> {
                        remoteId = pkt.arg0
                    }
                    A_WRTE -> {
                        remoteId = pkt.arg0
                        if (pkt.payload.isNotEmpty()) {
                            stdout.write(pkt.payload)
                        }
                        writePacket(output, A_OKAY, localId, remoteId, ByteArray(0))
                    }
                    A_CLSE -> {
                        writePacket(output, A_CLSE, localId, pkt.arg0, ByteArray(0))
                        done = true
                    }
                }
            }

            keyManager.saveLastConnectPort(port)
            AdbShellResult.Success(stdout.toString(Charsets.UTF_8.name()).trim())
        } catch (t: Throwable) {
            AdbShellResult.Failure(t.message ?: "Failed to connect to local ADB port $port.")
        } finally {
            runCatching { activeSocket?.close() }
            if (rawSocket !== activeSocket) {
                runCatching { rawSocket?.close() }
            }
        }
    }

    private fun writePacket(
        out: DataOutputStream,
        command: Int,
        arg0: Int,
        arg1: Int,
        payload: ByteArray,
    ) {
        var checksum = 0
        for (b in payload) {
            checksum += (b.toInt() and 0xFF)
        }
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(command)
            putInt(arg0)
            putInt(arg1)
            putInt(payload.size)
            putInt(checksum)
            putInt(command xor -0x1)
        }.array()
        out.write(header)
        if (payload.isNotEmpty()) {
            out.write(payload)
        }
        out.flush()
    }

    private fun readPacket(input: DataInputStream): AdbPacket? {
        val header = ByteArray(24)
        runCatching { input.readFully(header) }.onFailure { return null }
        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = buf.int
        val arg0 = buf.int
        val arg1 = buf.int
        val dataLen = buf.int
        buf.int // checksum
        val magic = buf.int
        if (magic != (cmd xor -0x1) || dataLen < 0 || dataLen > MAX_PAYLOAD) {
            return null
        }
        val payload = ByteArray(dataLen)
        if (dataLen > 0) {
            runCatching { input.readFully(payload) }.onFailure { return null }
        }
        return AdbPacket(cmd, arg0, arg1, payload)
    }

    private data class AdbPacket(
        val command: Int,
        val arg0: Int,
        val arg1: Int,
        val payload: ByteArray,
    )

    companion object {
        private const val A_CNXN = 0x4E584E43
        private const val A_AUTH = 0x48545541
        private const val A_STLS = 0x534C5453
        private const val A_OPEN = 0x4E45504F
        private const val A_OKAY = 0x59414B4F
        private const val A_CLSE = 0x45534C43
        private const val A_WRTE = 0x45545257

        private const val ADB_PROTOCOL_VERSION = 0x01000001
        private const val A_STLS_VERSION = 0x01000000
        private const val MAX_PAYLOAD = 256 * 1024

        private const val ADB_AUTH_TOKEN = 1
        private const val ADB_AUTH_SIGNATURE = 2
        private const val ADB_AUTH_RSAPUBLICKEY = 3
    }
}
