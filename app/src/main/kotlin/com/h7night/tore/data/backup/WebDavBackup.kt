package com.h7night.tore.data.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.h7night.tore.data.local.KenkoDatabase
import com.h7night.tore.data.local.kenkoDatabase
import com.h7night.tore.di.IoDispatcher
import com.h7night.tore.utils.AppConstants.DATABASE_NAME
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal class InvalidWebDavBackupException(cause: Exception) : IOException("Invalid Tore backup", cause)

@Singleton
internal class WebDavBackup @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val database: KenkoDatabase,
) {
    private val databaseFile get() = context.getDatabasePath(DATABASE_NAME)
    private val pendingDatabase get() = databaseFile.resolveSibling("tore-webdav-restore.db")
    var startupRestoreFailed = false
        private set

    suspend fun upload(destination: WebDavDestination) = withContext(ioDispatcher) {
        val archive = File.createTempFile("webdav-upload-", ".zip", context.cacheDir)
        try {
            ZipOutputStream(archive.outputStream().buffered()).use {
                it.addDatabaseSnapshot(database, databaseFile)
            }
            WebDavClient.upload(destination, archive)
        } finally {
            archive.delete()
        }
    }

    suspend fun prepareRestore(destination: WebDavDestination) = withContext(ioDispatcher) {
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "webdav-restore-").toFile()
        try {
            val archive = File(directory, "download.zip")
            WebDavClient.download(destination, archive)
            val restoredDatabase = try {
                extractDatabase(archive, directory)
                validateDatabase(File(directory, DATABASE_NAME))
            } catch (e: Exception) {
                throw InvalidWebDavBackupException(e)
            }
            Files.createDirectories(databaseFile.parentFile!!.toPath())
            Files.move(restoredDatabase.toPath(), pendingDatabase.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            Unit
        } finally {
            directory.deleteRecursively()
        }
    }

    /**
     * Apply before Room opens the production database. The pending file is a complete,
     * checkpointed SQLite database, so a single rename installs it.
     */
    fun applyPendingRestore() {
        if (!pendingDatabase.exists()) return
        try {
            if (databaseFile.exists()) {
                SQLiteDatabase.openDatabase(databaseFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                    db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use {
                        check(it.moveToFirst() && it.getInt(0) == 0)
                    }
                }
            }
            Files.deleteIfExists(databaseFile.resolveSibling("$DATABASE_NAME-wal").toPath())
            Files.deleteIfExists(databaseFile.resolveSibling("$DATABASE_NAME-shm").toPath())
            Files.move(pendingDatabase.toPath(), databaseFile.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (e: Exception) {
            Log.e("WebDavBackup", "Unable to install the staged backup", e)
            startupRestoreFailed = true
        }
    }

    private fun extractDatabase(archive: File, directory: File) {
        val extracted = mutableSetOf<String>()
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory && extracted.add(entry.name))
                when (entry.name) {
                    DATABASE_NAME, "$DATABASE_NAME-wal" -> {
                        File(directory, entry.name).outputStream().buffered().use { output ->
                            zip.copyWithinLimit(output, MAX_DATABASE_ENTRY_BYTES)
                        }
                    }
                    // Local Tore backups can also contain settings and a disposable WAL index.
                    "$DATABASE_NAME-shm", "settings.preferences_pb" ->
                        zip.copyWithinLimit(DiscardOutput, MAX_DATABASE_ENTRY_BYTES)
                    else -> error("Unexpected backup entry")
                }
                zip.closeEntry()
            }
        }
        val restoredDatabase = File(directory, DATABASE_NAME)
        require(restoredDatabase.length() >= SQLITE_HEADER_SIZE)
        val header = ByteArray(SQLITE_HEADER_SIZE)
        restoredDatabase.inputStream().use { require(it.read(header) == header.size) }
        require(header.contentEquals("SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)))
    }

    private fun validateDatabase(file: File): File {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use {
            check(it.version > 0)
        }
        val candidate = kenkoDatabase(context, file.path)
        try {
            val db = candidate.openHelper.writableDatabase
            db.query("PRAGMA quick_check").use {
                check(it.moveToFirst() && it.getString(0) == "ok")
            }
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use {
                check(it.moveToFirst() && it.getInt(0) == 0)
            }
        } finally {
            candidate.close()
        }
        return file
    }

    private object DiscardOutput : java.io.OutputStream() {
        override fun write(value: Int) = Unit
        override fun write(buffer: ByteArray, offset: Int, length: Int) = Unit
    }

    private companion object {
        const val MAX_DATABASE_ENTRY_BYTES = 512L * 1024 * 1024
        const val SQLITE_HEADER_SIZE = 16
    }
}
