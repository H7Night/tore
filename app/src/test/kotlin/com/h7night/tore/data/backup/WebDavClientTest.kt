package com.h7night.tore.data.backup

import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebDavClientTest {
    @Test
    fun `uses the selected folder and supports Basic authentication over HTTP and HTTPS`() {
        val secure = WebDavDestination("https://example.com/dav/My%20Folder", "tore", "secret")
        assertEquals("https://example.com/dav/My%20Folder/tore-backup.zip", secure.backupUrl.toString())
        assertEquals("Basic dG9yZTpzZWNyZXQ=", secure.authorization)

        val local = WebDavDestination("http://192.168.50.29:5080/", "sync", "test-password")
        assertEquals("http://192.168.50.29:5080/tore-backup.zip", local.backupUrl.toString())
        assertEquals("Basic c3luYzp0ZXN0LXBhc3N3b3Jk", local.authorization)
        assertNull(WebDavDestination("http://127.0.0.1:8080/dav/").authorization)
    }

    @Test
    fun `rejects URLs with embedded credentials and passwords without a username`() {
        assertFailsWith<IllegalArgumentException> {
            WebDavDestination("https://tore:secret@example.com/dav")
        }
        assertFailsWith<IllegalArgumentException> {
            WebDavDestination("https://example.com/dav", password = "secret")
        }
    }

    @Test
    fun `bounds the number of bytes accepted from a backup stream`() {
        val output = ByteArrayOutputStream()
        "test".byteInputStream().copyWithinLimit(output, 4)
        assertEquals("test", output.toString("UTF-8"))
        assertFailsWith<IOException> {
            "too large".byteInputStream().copyWithinLimit(output, 4)
        }
    }

    @Test
    fun `bypasses the system proxy only for loopback and LAN targets`() {
        listOf(
            "127.0.0.1",
            "127.10.0.2",
            "localhost",
            "nas",
            "192.168.50.29",
            "10.0.0.5",
            "172.20.3.4",
            "169.254.1.1",
            "::1",
            "[::1]",
            "fd00::1",
            "fe80::1",
        ).forEach { assertTrue(isLocalHost(it), "$it should bypass the proxy") }

        listOf(
            "example.com",
            "webdav.example.com",
            "8.8.8.8",
            "172.32.0.1",
            "192.169.0.1",
        ).forEach { assertFalse(isLocalHost(it), "$it should use the system proxy") }
    }
}
