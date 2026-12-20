package com.clearrupee.app.data.email

import com.clearrupee.app.data.preferences.PreferencesRepository
import com.clearrupee.app.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

sealed interface EmailSyncOutcome {
    data class Synced(
        val scannedCount: Int,
        val importedCount: Int,
        val duplicateCount: Int,
        val skippedCount: Int,
        val summary: String
    ) : EmailSyncOutcome

    data class NotConfigured(val message: String) : EmailSyncOutcome
    data class AuthFailure(val message: String) : EmailSyncOutcome
    data class TransientFailure(val message: String) : EmailSyncOutcome
}

/**
 * Coordinates reading encrypted credentials, fetching FamApp receipts read-only over IMAP,
 * deduplicating inserts into Room, and persisting the latest sync status.
 */
class EmailSyncRunner(
    private val credentialStore: EmailCredentialStore,
    private val preferencesRepository: PreferencesRepository,
    private val expenseRepository: ExpenseRepository,
    private val fetcher: ImapEmailFetcher = ImapEmailFetcher(),
    private val onDataImported: () -> Unit = {}
) {
    private val syncMutex = Mutex()

    suspend fun syncOnce(
        forceFullLookback: Boolean = false,
        onProgress: (String) -> Unit = {}
    ): EmailSyncOutcome = syncMutex.withLock {
        val credentials = credentialStore.getCredentials()
            ?: return@withLock EmailSyncOutcome.NotConfigured(
                "Configure your Gmail address and App Password first."
            )

        val prefs = preferencesRepository.preferencesFlow.first()
        val now = System.currentTimeMillis()
        val lookbackMillis = TimeUnit.DAYS.toMillis(prefs.emailLookbackDays.coerceIn(1, 365).toLong())
        val sinceMillis = if (!forceFullLookback && prefs.emailLastSyncMillis > 0L) {
            // 2-day overlap buffer prevents missing emails delayed across timezone/day boundaries;
            // Room unique index on externalId prevents any duplicate inserts.
            (prefs.emailLastSyncMillis - OVERLAP_MILLIS).coerceAtLeast(now - lookbackMillis)
        } else {
            now - lookbackMillis
        }

        val fetchResult = withTimeoutOrNull(SYNC_TIMEOUT_MILLIS) {
            fetcher.fetchExpensesSince(credentials, sinceMillis, onProgress = onProgress)
        } ?: run {
            val msg = "Sync timed out. Check your internet connection and tap Sync Now to retry."
            preferencesRepository.updateEmailSyncStatus(millis = null, status = msg)
            return@withLock EmailSyncOutcome.TransientFailure(msg)
        }

        when (fetchResult) {
            is EmailFetchResult.Success -> {
                var imported = 0
                var duplicates = 0
                for (expense in fetchResult.parsedExpenses) {
                    if (expenseRepository.insertIfAbsent(expense)) {
                        imported++
                    } else {
                        duplicates++
                    }
                }
                val summary = when {
                    imported > 0 -> "Imported $imported new (${fetchResult.scannedCount} checked, $duplicates existing)"
                    fetchResult.scannedCount == 0 -> "No FamApp emails found in range"
                    else -> "Up to date (${fetchResult.scannedCount} checked, $duplicates existing)"
                }
                preferencesRepository.updateEmailSyncStatus(millis = now, status = summary)
                if (imported > 0) {
                    onDataImported()
                }
                EmailSyncOutcome.Synced(
                    scannedCount = fetchResult.scannedCount,
                    importedCount = imported,
                    duplicateCount = duplicates,
                    skippedCount = fetchResult.skippedCount,
                    summary = summary
                )
            }

            is EmailFetchResult.AuthError -> {
                preferencesRepository.updateEmailSyncStatus(millis = null, status = fetchResult.message)
                EmailSyncOutcome.AuthFailure(fetchResult.message)
            }

            is EmailFetchResult.NetworkError -> {
                preferencesRepository.updateEmailSyncStatus(millis = null, status = fetchResult.message)
                EmailSyncOutcome.TransientFailure(fetchResult.message)
            }
        }
    }

    private companion object {
        val OVERLAP_MILLIS: Long = TimeUnit.DAYS.toMillis(2)
        const val SYNC_TIMEOUT_MILLIS: Long = 45_000L
    }
}
