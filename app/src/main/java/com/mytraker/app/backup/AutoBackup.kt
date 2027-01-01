package com.mytraker.app.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mytraker.app.App
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Writes one file a day to a folder the user picked, and keeps the newest [KEEP]. */
object AutoBackup {
    private const val WORK = "auto-backup"
    private const val PREFIX = "mytraker-auto-"
    private const val KEEP = 7

    fun enable(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS).build(),
        )
    }

    fun disable(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    /** Saves now; the outcome is recorded in settings. Returns true on success. */
    suspend fun run(app: App): Boolean = withContext(Dispatchers.IO) {
        val folder = app.settings.prefs.value.backupFolder ?: return@withContext true
        try {
            write(app, Uri.parse(folder), app.repo.export().encode())
            app.settings.update { it.copy(lastBackupAt = System.currentTimeMillis(), backupError = null) }
            true
        } catch (e: Exception) {
            app.settings.update { it.copy(backupError = "Could not write to the backup folder. Choose it again.") }
            false
        }
    }

    private fun write(context: Context, tree: Uri, text: String) {
        val cr = context.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val files = HashMap<String, Uri>()
        cr.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId),
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME), null, null, null,
        )!!.use {
            while (it.moveToNext()) {
                val name = it.getString(1) ?: continue
                if (name.matches(OURS)) files[name] = DocumentsContract.buildDocumentUriUsingTree(tree, it.getString(0))
            }
        }
        val name = "$PREFIX${LocalDate.now()}.json"
        val target = files[name] ?: DocumentsContract.createDocument(
            cr, DocumentsContract.buildDocumentUriUsingTree(tree, rootId), "application/json", name,
        )!!
        cr.openOutputStream(target, "wt")!!.use { it.write(text.toByteArray()) }
        (files.keys + name).sortedDescending().drop(KEEP).forEach { old ->
            files[old]?.let { DocumentsContract.deleteDocument(cr, it) }
        }
    }

    private val OURS = Regex("""mytraker-auto-\d{4}-\d{2}-\d{2}\.json""")
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if (AutoBackup.run(applicationContext as App)) Result.success() else Result.failure()
}
