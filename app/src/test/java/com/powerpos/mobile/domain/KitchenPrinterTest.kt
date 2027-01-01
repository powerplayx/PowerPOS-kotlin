package com.powerpos.mobile.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket

class KitchenPrinterTest {
    @Test
    fun parsesCommaAndSemicolonSeparatedHostsAndKeepsDuplicates() {
        assertEquals(
            listOf("192.168.1.50", "192.168.1.50", "kitchen.local"),
            KitchenPrinter.parseHosts(" 192.168.1.50 , 192.168.1.50; kitchen.local ; , "),
        )
    }

    @Test
    fun rejectsUrlsWhitespaceAndEmbeddedPortsButAcceptsIPv6() {
        assertTrue(KitchenPrinter.hasInvalidHost(listOf("http://192.168.1.50")))
        assertTrue(KitchenPrinter.hasInvalidHost(listOf("192.168.1.50 9100")))
        assertTrue(KitchenPrinter.hasInvalidHost(listOf("192.168.1.50:9100")))
        assertTrue(KitchenPrinter.hasInvalidHost(listOf("kitchen/printer")))
        assertFalse(KitchenPrinter.hasInvalidHost(listOf("192.168.1.50", "kitchen.local", "::1")))
    }

    @Test
    fun sendsTheExactPayloadToTheRawTcpPrinter() {
        val payload = ByteArray(1024) { (it % 256).toByte() }
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        server.soTimeout = 5000
        val received = ByteArrayOutputStream()
        var serverError: Throwable? = null
        val worker = Thread {
            try {
                server.accept().use { socket -> socket.getInputStream().copyTo(received) }
            } catch (error: Throwable) {
                serverError = error
            }
        }
        worker.start()
        val result = KitchenPrinter.send(listOf("127.0.0.1"), server.localPort, payload, timeoutMs = 3000)
        worker.join(6000)
        server.close()

        assertNull("TCP server thread failed: $serverError", serverError)
        assertArrayEquals(payload, received.toByteArray())
        assertEquals(1, result.sent)
        assertEquals(1, result.total)
        assertTrue(result.allSucceeded)
        assertTrue(result.failedHosts.isEmpty())
    }

    @Test
    fun reportsAHostThatRefusesTheConnection() {
        val probe = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val closedPort = probe.localPort
        probe.close()

        val result = KitchenPrinter.send(listOf("127.0.0.1"), closedPort, byteArrayOf(1, 2, 3), timeoutMs = 1000)

        assertEquals(0, result.sent)
        assertEquals(1, result.total)
        assertEquals(listOf("127.0.0.1"), result.failedHosts)
        assertFalse(result.allSucceeded)
    }

    @Test
    fun retriesADroppedConnectBeforeSendingAnyBytes() {
        val probe = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val port = probe.localPort
        probe.close()
        val payload = "retry ticket".toByteArray()
        val received = ByteArrayOutputStream()
        var serverError: Throwable? = null
        val worker = Thread {
            try {
                Thread.sleep(250)
                ServerSocket(port, 5, InetAddress.getByName("127.0.0.1")).use { server ->
                    server.soTimeout = 3000
                    server.accept().use { socket -> socket.getInputStream().copyTo(received) }
                }
            } catch (error: Throwable) {
                serverError = error
            }
        }
        worker.start()
        val result = KitchenPrinter.send(listOf("127.0.0.1"), port, payload, timeoutMs = 1000)
        worker.join(4000)

        assertNull("Retry server thread failed: $serverError", serverError)
        assertArrayEquals(payload, received.toByteArray())
        assertEquals(1, result.sent)
        assertTrue(result.allSucceeded)
    }
}
