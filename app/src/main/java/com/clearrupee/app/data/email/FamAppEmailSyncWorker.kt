package com.clearrupee.app.data.email

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.clearrupee.app.ClearRupeeApp

class FamAppEmailSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as ClearRupeeApp
        return when (app.emailSyncRunner.syncOnce()) {
            is EmailSyncOutcome.Synced,
            is EmailSyncOutcome.NotConfigured,
            is EmailSyncOutcome.AuthFailure -> Result.success()
            is EmailSyncOutcome.TransientFailure -> {
                if (runAttemptCount < 2) Result.retry() else Result.success()
            }
        }
    }
}
