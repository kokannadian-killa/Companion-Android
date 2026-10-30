package com.kokannadian.companion.voice.piper

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Voice-data and CMUdict downloads send `CompanionApp/<versionName>`, never the device/OS-revealing default. */
class DownloadUserAgentTest {
    private val server = AgentRecorder()
    private val received get() = server.received
    private val base = "http://127.0.0.1:${server.port}"
    private val previousAgent = System.getProperty("http.agent")

    @After fun tearDown() {
        server.close()
        if (previousAgent == null) System.clearProperty("http.agent") else System.setProperty("http.agent", previousAgent)
    }

    @Test fun headerIsExactlyCompanionAppAndVersion() {
        assertEquals("CompanionApp/0.0.1+abc1234", DownloadUserAgent.of("0.0.1+abc1234"))
        assertEquals("CompanionApp/unknown", DownloadUserAgent.of(null))
        assertEquals("CompanionApp/unknown", DownloadUserAgent.of(""))
        // A hostile or odd versionName cannot smuggle in extra tokens.
        assertEquals("CompanionApp/1.0Android14Pixel", DownloadUserAgent.of("1.0 (Android 14; Pixel)"))
    }

    @Test fun everyRequestSendsTheGenericAgentInsteadOfThePlatformDefault() {
        // What Android's HttpURLConnection would send by default (it comes from http.agent).
        System.setProperty("http.agent", "Dalvik/2.1.0 (Linux; U; Android 14; Pixel 8 Build/AP1A.240505.005)")
        val agent = DownloadUserAgent.of("0.0.1+abc1234")
        listOf("$base/voice/model.onnx", "$base/voice/tokens.txt", "$base/shared/cmudict.dict").forEach { url ->
            VoiceDataDownloader.httpOpen(url, 0, agent).stream.use { it.readBytes() }
        }
        assertEquals(List(3) { "CompanionApp/0.0.1+abc1234" }, received)
        received.forEach { header ->
            for (leak in listOf("Android", "Build.MODEL", "Build/", "Dalvik", "Linux", "Pixel")) {
                assertFalse("User-Agent leaks '$leak': $header", header!!.contains(leak))
            }
        }
    }

    @Test fun resumedRequestsKeepTheAgent() {
        VoiceDataDownloader.httpOpen("$base/voice/model.onnx", 2, DownloadUserAgent.of("9.9")).stream.use { it.readBytes() }
        assertEquals(listOf("CompanionApp/9.9"), received)
    }

    @Test fun unknownVersionIsStillGeneric() {
        // Package info unavailable: still generic, never the platform agent.
        System.setProperty("http.agent", "Dalvik/2.1.0 (Linux; U; Android 14; Pixel 8 Build/AP1A)")
        VoiceDataDownloader.httpOpen("$base/x", 0, DownloadUserAgent.of(null)).stream.use { it.readBytes() }
        assertEquals(listOf("CompanionApp/unknown"), received)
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
