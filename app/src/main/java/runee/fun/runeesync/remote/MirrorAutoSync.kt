package runee.`fun`.runeesync.remote

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.ExistingWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import runee.`fun`.runeesync.SyncBebasApp
import runee.`fun`.runeesync.data.db.MirrorJobEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val KEY_JOB = "job_key"

/** Jumlah percobaan per putaran jika terjadi error biasa (bukan dihentikan sistem atau izin dicabut). */
private const val MAX_ATTEMPTS = 3

/** Jadwal auto sync mirror Drive. Berjalan lewat WorkManager, tetap jalan saat aplikasi ditutup. */
internal object MirrorAutoSync {
    /** Interval tetap untuk folder auto sync di perangkat. Tidak bisa diubah dari UI. */
    const val DEVICE_INTERVAL_HOURS = 6

    fun mirrorJobKey(email: String, parentRef: String, folderName: String) = "$email|$parentRef|$folderName"

    private fun uniqueName(jobKey: String) = "mirror-auto:$jobKey"

    private fun oneShot(job: MirrorJobEntity): OneTimeWorkRequest {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        return OneTimeWorkRequestBuilder<MirrorSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .setInputData(workDataOf(KEY_JOB to job.jobKey))
            .build()
    }

    fun schedule(context: Context, job: MirrorJobEntity) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val manager = WorkManager.getInstance(context)
        // Putaran pertama langsung jalan sekarang. Periodik mulai setelah satu interval supaya tidak dobel.
        manager.enqueueUniqueWork(uniqueName(job.jobKey) + ":now", ExistingWorkPolicy.REPLACE, oneShot(job))
        val periodic = PeriodicWorkRequestBuilder<MirrorSyncWorker>(job.intervalHours.toLong(), TimeUnit.HOURS)
            .setInitialDelay(job.intervalHours.toLong(), TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .setInputData(workDataOf(KEY_JOB to job.jobKey))
            .build()
        manager.enqueueUniquePeriodicWork(
            uniqueName(job.jobKey), ExistingPeriodicWorkPolicy.UPDATE, periodic
        )
    }

    /** Satu putaran sekarang, di luar jadwal. Tidak menggeser jadwal periodik. Diabaikan jika putaran dari tombol ini sudah menunggu atau berjalan. */
    fun runNow(context: Context, job: MirrorJobEntity) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork(uniqueName(job.jobKey) + ":now", ExistingWorkPolicy.KEEP, oneShot(job))
    }

    fun cancel(context: Context, jobKey: String) {
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(uniqueName(jobKey))
            cancelUniqueWork(uniqueName(jobKey) + ":now")
        }
    }
}

/** Satu putaran auto sync untuk satu job. Penonaktifan job selalu dijalankan di NonCancellable supaya tidak terpotong. */
class MirrorSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val key = inputData.getString(KEY_JOB) ?: return Result.success()
        val app = applicationContext as SyncBebasApp
        val repo = app.repository
        val job = repo.getMirrorJob(key)
        if (job == null || !job.enabled) {
            MirrorAutoSync.cancel(applicationContext, key)
            return Result.success()
        }
        val attempt = runAttemptCount + 1
        return try {
            RemoteFiles(app).autoMirror(job)
            Result.success()
        } catch (e: CancellationException) {
            // Sistem menghentikan worker (misalnya batas waktu). Teruskan pembatalan; WorkManager menjadwalkan ulang.
            throw e
        } catch (e: MirrorStoppedException) {
            // Nonaktifkan dulu, baru batalkan jadwal. Pembatalan bisa menghentikan worker ini.
            withContext(NonCancellable) {
                repo.disableMirrorJob(key)
                MirrorAutoSync.cancel(applicationContext, key)
            }
            Result.success()
        } catch (e: Exception) {
            if (attempt < MAX_ATTEMPTS) Result.retry() else Result.success()
        }
    }
}
