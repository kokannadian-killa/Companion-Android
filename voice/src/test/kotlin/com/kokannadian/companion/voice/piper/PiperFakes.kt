package com.kokannadian.companion.voice.piper

import java.io.ByteArrayInputStream
import java.security.MessageDigest

fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

/** Serves tiny fake files by URL and records every request. No network. */
class FakeServer {
    val files = mutableMapOf<String, ByteArray>()
    val requests = mutableListOf<Pair<String, Long>>()
    var honourRange = true

    /** Called after each chunk is served; lets tests cancel mid-download. */
    var chunkSize = Int.MAX_VALUE

    fun file(
        name: String,
        content: ByteArray,
        url: String = "https://example.test/$name",
    ): VoiceFile {
        files[url] = content
        return VoiceFile(name, url, content.size.toLong(), sha(content))
    }

    val open: (String, Long) -> OpenedDownload = { url, from ->
        requests += url to from
        val body = files[url] ?: error("404 $url")
        val start = if (honourRange) from.toInt() else 0
        val slice = body.copyOfRange(start, body.size)
        val stream =
            object : ByteArrayInputStream(slice) {
                override fun read(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ) = super.read(b, off, minOf(len, chunkSize))
            }
        OpenedDownload(stream, if (honourRange) from else 0L)
    }
}

const val FAKE_CMUDICT = "hello HH AH0 L OW1\nhello(2) HH EH0 L OW1\nworld W ER1 L D\n;;; comment\n"

fun fakeVoice(
    server: FakeServer,
    id: String = "fake-voice",
    model: ByteArray = "fake onnx".toByteArray(),
) = PiperVoice(
    id = id,
    displayName = "Fake $id",
    description = "test",
    languageTag = "en-US",
    license = "Public domain (test)",
    licenseSources = listOf("https://example.test/card"),
    licenseStatus = LicenseStatus.COMMERCIAL_OK,
    sourceUrl = "https://example.test/$id",
    files =
        listOf(
            server.file(PiperVoice.MODEL_FILE, model, "https://example.test/$id/model.onnx"),
            server.file(PiperVoice.TOKENS_FILE, "a 1\nb 2\n".toByteArray(), "https://example.test/$id/tokens.txt"),
        ),
)
