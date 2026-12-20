package com.h7night.tore.data.backup

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.net.URL
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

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

@Singleton
internal class WebDavClient @Inject constructor(@param:ApplicationContext context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val TIMEOUT_MS = 30_000
    private val VERIFY_TIMEOUT_MS = 8_000
    private val MAX_TRANSFER_BYTES = 256L * 1024 * 1024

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

    private fun openConnection(url: URL): HttpURLConnection {
        if (!isLocalHost(url.host)) return url.openConnection() as HttpURLConnection

        // A VPN can route this app's UID away from the LAN even when the phone itself can reach
        // the NAS. Bind LAN traffic to Wi-Fi and bypass the Wi-Fi HTTP proxy as well.
        val wifi = connectivity.allNetworks.firstOrNull { network ->
            connectivity.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
        return (if (wifi != null && !isLoopbackHost(url.host)) {
            wifi.openConnection(url, Proxy.NO_PROXY)
        } else {
            url.openConnection(Proxy.NO_PROXY)
        }) as HttpURLConnection
    }

    private inline fun connect(
        destination: WebDavDestination,
        method: String,
        url: URL = destination.backupUrl,
        timeoutMillis: Int = TIMEOUT_MS,
        request: HttpURLConnection.() -> Unit,
    ) {
        val connection = openConnection(url)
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

private fun isLoopbackHost(host: String): Boolean {
    val normalized = host.trim('[', ']').lowercase()
    if (normalized == "localhost" || normalized.endsWith(".localhost") || normalized == "::1") return true
    val octets = normalized.split('.').map(String::toIntOrNull)
    return octets.size == 4 && octets[0] == 127 && octets.drop(1).all { it != null && it in 0..255 }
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

/**
 * True for loopback, link-local, and RFC 1918 addresses, plus single-label host names such as
 * `nas`. Those targets are reachable without the network's proxy, and routing them through it
 * fails on phones that proxy internet traffic.
 */
internal fun isLocalHost(host: String): Boolean {
    val normalized = host.trim('[', ']').lowercase()
    if (normalized.isEmpty()) return false
    if (normalized == "localhost" || normalized.endsWith(".localhost")) return true
    if (':' in normalized) {
        return normalized == "::1" ||
            normalized.startsWith("fc") ||
            normalized.startsWith("fd") ||
            normalized.startsWith("fe80")
    }
    val octets = normalized.split('.').map(String::toIntOrNull)
    if (octets.size != 4 || octets.any { it == null || it !in 0..255 }) {
        // Not an IPv4 literal: treat a single-label name as a LAN host name.
        return '.' !in normalized
    }
    val first = octets[0]!!
    val second = octets[1]!!
    return first == 127 ||
        first == 10 ||
        (first == 192 && second == 168) ||
        (first == 172 && second in 16..31) ||
        (first == 169 && second == 254)
}
