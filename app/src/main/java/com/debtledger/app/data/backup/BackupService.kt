package com.debtledger.app.data.backup

import android.content.Context
import android.net.Uri
import com.debtledger.app.data.local.AppDatabase
import com.debtledger.app.data.local.BackupSettings
import com.debtledger.app.data.local.BackupSettingsDao
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class BackupService @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val db: AppDatabase,
    private val dao: BackupSettingsDao,
) {
    private val dbName = "debt_ledger.db"

    fun backupDir(): File = (ctx.getExternalFilesDir("backups") ?: File(ctx.filesDir, "backups")).apply { mkdirs() }

    fun checkpoint() {
        runCatching { db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() } }
    }

    suspend fun createBackup(): File = withContext(Dispatchers.IO) {
        checkpoint()
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US))
        val out = File(backupDir(), "backup_$stamp.zip")
        ZipOutputStream(FileOutputStream(out).buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(dbName))
            ctx.getDatabasePath(dbName).inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            File(ctx.filesDir, "receipts").listFiles()?.forEach { f ->
                if (f.isFile) {
                    zip.putNextEntry(ZipEntry("receipts/" + f.name))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        out
    }

    suspend fun runNow(): File {
        val file = createBackup()
        val s = dao.get() ?: BackupSettings()
        prune(s.maxBackups)
        dao.upsert(s.copy(lastBackupAt = System.currentTimeMillis()))
        return file
    }

    suspend fun runScheduled() {
        val s = dao.get() ?: return
        if (s.enabled) runNow()
    }

    fun prune(max: Int) {
        backupDir().listFiles { f -> f.extension == "zip" }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(max.coerceAtLeast(1))
            ?.forEach { it.delete() }
    }

    private fun isSqlite(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val header = ByteArray(15)
            input.read(header) == 15 && String(header, Charsets.US_ASCII) == "SQLite format 3"
        }
    }.getOrDefault(false)

    suspend fun restore(uri: Uri) = withContext(Dispatchers.IO) {
        val tmp = File(ctx.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        var hasDb = false
        val stream = ctx.contentResolver.openInputStream(uri) ?: throw IOException("cannot open")
        stream.use { input ->
            ZipInputStream(input).use { zip ->
                var entry: ZipEntry? = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    val target = when {
                        name == dbName -> { hasDb = true; File(tmp, dbName) }
                        name.startsWith("receipts/") && !entry.isDirectory -> File(tmp, "receipts/" + File(name).name)
                        else -> null
                    }
                    if (target != null) {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { zip.copyTo(it) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        if (!hasDb || !isSqlite(File(tmp, dbName))) throw IllegalArgumentException("invalid backup")
        db.close()
        val dbFile = ctx.getDatabasePath(dbName)
        listOf(dbFile, File(dbFile.path + "-wal"), File(dbFile.path + "-shm"), File(dbFile.path + "-journal"))
            .forEach { it.delete() }
        File(tmp, dbName).copyTo(dbFile, overwrite = true)
        val receipts = File(ctx.filesDir, "receipts")
        receipts.deleteRecursively()
        File(tmp, "receipts").takeIf { it.exists() }?.copyRecursively(receipts, overwrite = true)
        tmp.deleteRecursively()
    }

    suspend fun restoreRawDb(uri: Uri) = withContext(Dispatchers.IO) {
        val tmp = File(ctx.cacheDir, "restore_db").apply { deleteRecursively(); mkdirs() }
        val file = File(tmp, dbName)
        val stream = ctx.contentResolver.openInputStream(uri) ?: throw IOException("cannot open")
        stream.use { input -> FileOutputStream(file).use { input.copyTo(it) } }
        if (!isSqlite(file)) throw IllegalArgumentException("invalid db")
        db.close()
        val dbFile = ctx.getDatabasePath(dbName)
        listOf(dbFile, File(dbFile.path + "-wal"), File(dbFile.path + "-shm"), File(dbFile.path + "-journal")).forEach { it.delete() }
        file.copyTo(dbFile, overwrite = true)
        tmp.deleteRecursively()
    }

    suspend fun dbCopy(): File = withContext(Dispatchers.IO) {
        checkpoint()
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        File(dir, dbName).also { ctx.getDatabasePath(dbName).copyTo(it, overwrite = true) }
    }
}
