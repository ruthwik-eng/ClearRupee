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
 * streaming deduplicated inserts into Room as each email is read, and persisting sync status.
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
            (prefs.emailLastSyncMillis - OVERLAP_MILLIS).coerceAtLeast(now - lookbackMillis)
        } else {
            now - lookbackMillis
        }

        var partialImported = 0
        val fetchResult = withTimeoutOrNull(SYNC_TIMEOUT_MILLIS) {
            fetcher.fetchExpensesSince(
                credentials = credentials,
                sinceMillis = sinceMillis,
                onProgress = onProgress,
                onExpenseParsed = { expense ->
                    val inserted = expenseRepository.insertIfAbsent(expense)
                    if (inserted) {
                        partialImported++
                        onDataImported()
                    }
                    inserted
                }
            )
        } ?: run {
            val msg = if (partialImported > 0) {
                "Imported $partialImported new before timeout — tap Sync Now to continue."
            } else {
                "Sync timed out. Check your internet connection and tap Sync Now to retry."
            }
            preferencesRepository.updateEmailSyncStatus(millis = null, status = msg)
            return@withLock EmailSyncOutcome.TransientFailure(msg)
        }

        when (fetchResult) {
            is EmailFetchResult.Success -> {
                val summary = when {
                    fetchResult.importedCount > 0 ->
                        "Imported ${fetchResult.importedCount} new (${fetchResult.scannedCount} checked, ${fetchResult.duplicateCount} existing)"
                    fetchResult.scannedCount == 0 -> "No FamApp emails found in range"
                    else -> "Up to date (${fetchResult.scannedCount} checked, ${fetchResult.duplicateCount} existing)"
                }
                preferencesRepository.updateEmailSyncStatus(millis = now, status = summary)
                EmailSyncOutcome.Synced(
                    scannedCount = fetchResult.scannedCount,
                    importedCount = fetchResult.importedCount,
                    duplicateCount = fetchResult.duplicateCount,
                    skippedCount = fetchResult.skippedCount,
                    summary = summary
                )
            }

            is EmailFetchResult.AuthError -> {
                preferencesRepository.updateEmailSyncStatus(millis = null, status = fetchResult.message)
                EmailSyncOutcome.AuthFailure(fetchResult.message)
            }

            is EmailFetchResult.NetworkError -> {
                val msg = if (fetchResult.importedCount > 0) {
                    "Imported ${fetchResult.importedCount} new before error: ${fetchResult.message}"
                } else {
                    fetchResult.message
                }
                preferencesRepository.updateEmailSyncStatus(millis = null, status = msg)
                EmailSyncOutcome.TransientFailure(msg)
            }
        }
    }

    private companion object {
        val OVERLAP_MILLIS: Long = TimeUnit.DAYS.toMillis(2)
        const val SYNC_TIMEOUT_MILLIS: Long = 120_000L
    }
}
