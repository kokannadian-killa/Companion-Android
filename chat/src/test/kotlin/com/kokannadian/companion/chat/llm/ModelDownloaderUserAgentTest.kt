package com.kokannadian.companion.chat.llm

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.net.URL

/** The chat model download sends `CompanionApp/<versionName>`, never the device/OS-revealing default. */
class ModelDownloaderUserAgentTest {
    private val server = AgentRecorder()
    private val received get() = server.received
    private val previousAgent = System.getProperty("http.agent")

    @After fun tearDown() {
        server.close()
        if (previousAgent == null) System.clearProperty("http.agent") else System.setProperty("http.agent", previousAgent)
    }

    @Test fun modelRequestSendsExactGenericAgent() {
        System.setProperty("http.agent", "Dalvik/2.1.0 (Linux; U; Android 14; Pixel 8 Build/AP1A)")
        val agent = ModelDownloader.userAgent("0.0.1+abc1234")
        ModelDownloader.httpOpen(URL("http://127.0.0.1:${server.port}/model.gguf"), 0, agent).first.use { it.readBytes() }
        assertEquals(listOf("CompanionApp/0.0.1+abc1234"), received)
        for (leak in listOf("Android", "Build.MODEL", "Build/", "Dalvik", "Linux")) assertFalse(leak, received.single()!!.contains(leak))
        assertEquals("CompanionApp/unknown", ModelDownloader.userAgent(null))
    }
}

/** Minimal one-thread HTTP/1.1 server on 127.0.0.1 that records each request's User-Agent. No network. */
private class AgentRecorder : AutoCloseable {
    val received: MutableList<String?> = java.util.Collections.synchronizedList(mutableListOf())
    private val socket = java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
    val port: Int get() = socket.localPort
    private val thread =
        Thread {
            while (!socket.isClosed) {
                val s = runCatching { socket.accept() }.getOrNull() ?: break
                s.use { c ->
                    val reader = c.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                    var agent: String? = null
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        if (line.startsWith("User-Agent:", ignoreCase = true)) agent = line.substringAfter(':').trim()
                    }
                    received += agent
                    c.getOutputStream().apply {
                        write("HTTP/1.1 200 OK\r\nContent-Length: 4\r\nConnection: close\r\n\r\nfake".toByteArray())
                        flush()
                    }
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

    override fun close() = socket.close()
}
