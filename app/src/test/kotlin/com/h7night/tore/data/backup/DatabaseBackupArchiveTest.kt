package com.h7night.tore.data.backup

import com.h7night.tore.utils.AppConstants.DATABASE_NAME
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipOutputStream
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DatabaseBackupArchiveTest {
    @TempDir
    lateinit var directory: File

    @Test
    fun `requires a complete ZIP before extracting the database`() {
        val archive = File(directory, "backup.zip")
        val destination = File(directory, "restore").apply { mkdir() }
        val sqliteHeader = "SQLite format 3\u0000"
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry(DATABASE_NAME))
            zip.write(sqliteHeader.toByteArray())
        }

        assertEquals(sqliteHeader, extractDatabaseBackup(archive, destination).readText())

        // A streaming reader would still see a complete database member after the
        // end-of-central-directory record was lost in a truncated download.
        val incomplete = File(directory, "incomplete.zip")
        incomplete.writeBytes(archive.readBytes().dropLast(22).toByteArray())
        assertFailsWith<ZipException> { extractDatabaseBackup(incomplete, destination) }
    }
}
