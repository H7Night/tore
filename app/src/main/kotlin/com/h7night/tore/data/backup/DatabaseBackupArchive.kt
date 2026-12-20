package com.h7night.tore.data.backup

import com.h7night.tore.utils.AppConstants.DATABASE_NAME
import java.io.File
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.ZipFile

private const val MAX_DATABASE_ENTRY_BYTES = 512L * 1024 * 1024
private const val SQLITE_HEADER_SIZE = 16

internal fun extractDatabaseBackup(archive: File, directory: File): File {
    val extracted = mutableSetOf<String>()
    // ZipFile requires the ZIP central directory, so a transfer that ends after the main
    // database entry cannot pass validation while silently omitting a later WAL entry.
    ZipFile(archive).use { zip ->
        for (entry in zip.entries()) {
            require(!entry.isDirectory && extracted.add(entry.name))
            when (entry.name) {
                DATABASE_NAME, "$DATABASE_NAME-wal" -> {
                    val checksum = CRC32()
                    CheckedInputStream(zip.getInputStream(entry), checksum).use { input ->
                        File(directory, entry.name).outputStream().buffered().use { output ->
                            input.copyWithinLimit(output, MAX_DATABASE_ENTRY_BYTES)
                        }
                    }
                    require(checksum.value == entry.crc)
                }
                // Existing local Tore backups can contain settings and a disposable WAL index.
                "$DATABASE_NAME-shm", "settings.preferences_pb" -> Unit
                else -> error("Unexpected backup entry")
            }
        }
    }
    val database = File(directory, DATABASE_NAME)
    val header = ByteArray(SQLITE_HEADER_SIZE)
    database.inputStream().buffered().use { require(it.read(header) == header.size) }
    require(header.contentEquals("SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)))
    return database
}
