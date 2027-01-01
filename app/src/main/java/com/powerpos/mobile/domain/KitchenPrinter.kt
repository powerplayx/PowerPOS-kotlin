package com.powerpos.mobile.domain

import java.net.InetSocketAddress
import java.net.Socket

data class KitchenPrintResult(
    val sent: Int,
    val total: Int,
    val failedHosts: List<String>,
) {
    val allSucceeded: Boolean get() = failedHosts.isEmpty() && sent == total
}

/** Raw TCP transport for the text-only ESC/POS kitchen ticket. */
object KitchenPrinter {
    const val DEFAULT_PORT = 9100
    const val DEFAULT_CODE_PAGE = 20
    const val DEFAULT_LABEL = "Kitchen"
    const val MAX_LABEL_LENGTH = 32
    const val CONNECT_TIMEOUT_MS = 4000
    private const val RETRY_DELAY_MS = 600L

    fun parseHosts(raw: String): List<String> =
        raw.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }

    /** Rejects URLs, spaces and host:port strings; the port has its own field. */
    fun hasInvalidHost(hosts: List<String>): Boolean = hosts.any { host ->
        host.any { it.isWhitespace() } ||
            host.contains("://") ||
            host.contains('/') ||
            host.contains('?') ||
            host.contains('#') ||
            host.count { it == ':' } == 1
    }

    fun send(
        hosts: List<String>,
        port: Int,
        payload: ByteArray,
        timeoutMs: Int = CONNECT_TIMEOUT_MS,
    ): KitchenPrintResult {
        require(hosts.isNotEmpty()) { "No kitchen printer is configured." }
        require(port in 1..65535) { "The kitchen printer port must be between 1 and 65535." }
        require(payload.isNotEmpty()) { "The kitchen ticket is empty." }
        var sent = 0
        val failed = mutableListOf<String>()
        for (host in hosts) {
            if (sendToHost(host, port, payload, timeoutMs)) sent++ else failed += host
        }
        return KitchenPrintResult(sent = sent, total = hosts.size, failedHosts = failed)
    }

    /**
     * Some 80 mm network printers drop the first connection after idle. Retry
     * only the connect before any bytes are written, so a retry cannot duplicate
     * a ticket that was already delivered.
     */
    private fun sendToHost(host: String, port: Int, payload: ByteArray, timeoutMs: Int): Boolean {
        var connected: Socket? = null
        try {
            for (attempt in 0..1) {
                val candidate = Socket()
                try {
                    candidate.tcpNoDelay = true
                    candidate.connect(InetSocketAddress(host, port), timeoutMs)
                    connected = candidate
                    break
                } catch (_: Exception) {
                    candidate.close()
                    if (attempt == 1) return false
                    try {
                        Thread.sleep(RETRY_DELAY_MS)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        return false
                    }
                }
            }
            val socket = connected ?: return false
            socket.use { open ->
                open.soTimeout = timeoutMs
                open.getOutputStream().apply {
                    write(payload)
                    flush()
                }
            }
            return true
        } catch (_: Exception) {
            return false
        } finally {
            try {
                connected?.close()
            } catch (_: Exception) {
                // The socket is already closed by use() on the successful path.
            }
        }
    }
}
