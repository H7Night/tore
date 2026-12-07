package com.h7night.tore.data.backup

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Base64

internal class WebDavDestination(
    address: String,
    username: String = "",
    password: String = "",
) {
    private val directory = try {
        URI(address.trim())
    } catch (_: java.net.URISyntaxException) {
        throw IllegalArgumentException("Invalid WebDAV URL")
    }

    val directoryUrl = directory.let {
        require(it.scheme.equals("https", true) || it.scheme.equals("http", true))
        require(it.host != null && it.rawUserInfo == null && it.rawQuery == null && it.rawFragment == null)
        require(username.isNotEmpty() || password.isEmpty())
        require(':' !in username)
        URI(it.toASCIIString().trimEnd('/') + "/").toURL()
    }

    val backupUrl = directoryUrl.toURI().resolve("tore-backup.zip").toURL()

    val authorization: String? = username.takeIf(String::isNotEmpty)?.let {
        val encoded = Base64.getEncoder().encodeToString("$it:$password".toByteArray(Charsets.UTF_8))
        "Basic $encoded"
    }
}

internal class WebDavHttpException(val status: Int) : IOException("WebDAV HTTP $status")

internal object WebDavClient {
    private const val TIMEOUT_MS = 30_000
    private const val VERIFY_TIMEOUT_MS = 8_000
    private const val MAX_TRANSFER_BYTES = 256L * 1024 * 1024

    fun verify(destination: WebDavDestination) {
        connect(destination, "GET", destination.directoryUrl, VERIFY_TIMEOUT_MS) {
            val status = responseCode
            if (status !in 200..299) throw WebDavHttpException(status)
        }
    }

    fun upload(destination: WebDavDestination, source: File) {
        if (source.length() > MAX_TRANSFER_BYTES) throw IOException("Backup is too large")
        connect(destination, "PUT") {
            doOutput = true
            setRequestProperty("Content-Type", "application/zip")
            setFixedLengthStreamingMode(source.length())
            outputStream.use { output -> source.inputStream().use { it.copyTo(output) } }
            val status = responseCode
            if (status !in 200..299) throw WebDavHttpException(status)
        }
    }

    fun download(destination: WebDavDestination, target: File) {
        connect(destination, "GET") {
            val status = responseCode
            if (status != HttpURLConnection.HTTP_OK) throw WebDavHttpException(status)
            inputStream.use { input ->
                target.outputStream().use { output -> input.copyWithinLimit(output, MAX_TRANSFER_BYTES) }
            }
        }
    }

    private inline fun connect(
        destination: WebDavDestination,
        method: String,
        url: URL = destination.backupUrl,
        timeoutMillis: Int = TIMEOUT_MS,
        request: HttpURLConnection.() -> Unit,
    ) {
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = timeoutMillis
            connection.readTimeout = timeoutMillis
            connection.useCaches = false
            destination.authorization?.let { connection.setRequestProperty("Authorization", it) }
            connection.request()
        } finally {
            connection.disconnect()
        }
    }
}

internal fun InputStream.copyWithinLimit(output: OutputStream, limit: Long) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val count = read(buffer)
        if (count == -1) return
        total += count
        if (total > limit) throw IOException("Backup is too large")
        output.write(buffer, 0, count)
    }
}
