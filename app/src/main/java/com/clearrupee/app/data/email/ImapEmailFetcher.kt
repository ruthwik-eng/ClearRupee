package com.clearrupee.app.data.email

import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.parser.FamAppEmailParser
import com.clearrupee.app.domain.parser.FamAppParseResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Properties
import javax.mail.AuthenticationFailedException
import javax.mail.FetchProfile
import javax.mail.Folder
import javax.mail.Message
import javax.mail.MessagingException
import javax.mail.Multipart
import javax.mail.Part
import javax.mail.Session
import javax.mail.Store
import javax.mail.search.AndTerm
import javax.mail.search.ComparisonTerm
import javax.mail.search.FromStringTerm
import javax.mail.search.ReceivedDateTerm

sealed interface EmailFetchResult {
    data class Success(
        val scannedCount: Int,
        val importedCount: Int,
        val duplicateCount: Int,
        val skippedCount: Int
    ) : EmailFetchResult

    data class AuthError(val message: String) : EmailFetchResult
    data class NetworkError(
        val message: String,
        val importedCount: Int = 0
    ) : EmailFetchResult
}

private data class ExtractedBody(
    val content: String,
    val isHtml: Boolean
)

/**
 * Read-only IMAPS client that searches INBOX strictly for the configured FamApp sender
 * without deleting, moving, or marking any messages as read.
 *
 * Scans newest-first, prefers lightweight text/plain parts before downloading HTML,
 * and saves each parsed transaction immediately via [onExpenseParsed] so slow networks
 * never lose partial progress.
 */
class ImapEmailFetcher {

    suspend fun fetchExpensesSince(
        credentials: EmailCredentials,
        sinceMillis: Long,
        maxMessages: Int = DEFAULT_MAX_MESSAGES,
        onProgress: (String) -> Unit = {},
        onExpenseParsed: suspend (Expense) -> Boolean = { true }
    ): EmailFetchResult = withContext(Dispatchers.IO) {
        var store: Store? = null
        var inbox: Folder? = null
        var imported = 0
        var duplicates = 0
        var skipped = 0

        try {
            onProgress("Connecting to Gmail IMAP...")
            val props = Properties().apply {
                put("mail.store.protocol", "imaps")
                put("mail.imaps.host", credentials.imapHost)
                put("mail.imaps.port", credentials.imapPort.toString())
                put("mail.imaps.ssl.enable", "true")
                put("mail.imaps.ssl.checkserveridentity", "true")
                put("mail.imaps.connectiontimeout", "15000")
                put("mail.imaps.timeout", "25000")
                put("mail.imaps.writetimeout", "15000")
            }

            val session = Session.getInstance(props)
            store = session.getStore("imaps")
            store.connect(
                credentials.imapHost,
                credentials.imapPort,
                credentials.email,
                credentials.appPassword
            )

            onProgress("Searching for FamApp receipts...")
            inbox = store.getFolder("INBOX")
            inbox.open(Folder.READ_ONLY)

            val searchTerm = AndTerm(
                FromStringTerm(credentials.senderFilter),
                ReceivedDateTerm(ComparisonTerm.GE, Date(sinceMillis))
            )
            val matches = inbox.search(searchTerm) ?: emptyArray()
            val recentMatches = (if (matches.size > maxMessages) {
                matches.copyOfRange(matches.size - maxMessages, matches.size)
            } else {
                matches
            }).reversed()

            if (recentMatches.isEmpty()) {
                return@withContext EmailFetchResult.Success(
                    scannedCount = 0,
                    importedCount = 0,
                    duplicateCount = 0,
                    skippedCount = 0
                )
            }

            // Batch-fetch envelopes & Message-ID headers in a single IMAP round trip
            val profile = FetchProfile().apply {
                add(FetchProfile.Item.ENVELOPE)
                add(FetchProfile.Item.CONTENT_INFO)
                add("Message-ID")
            }
            inbox.fetch(recentMatches.toTypedArray(), profile)

            val total = recentMatches.size
            for ((idx, message) in recentMatches.withIndex()) {
                currentCoroutineContext().ensureActive()
                val progressSuffix = if (imported > 0) " ($imported new)" else ""
                onProgress("Checking ${idx + 1}/$total$progressSuffix...")

                val fromHeader = message.from?.joinToString(", ") { it.toString() }.orEmpty()
                if (!FamAppEmailParser.isMatchingSender(fromHeader, credentials.senderFilter)) {
                    skipped++
                    continue
                }

                val subject = message.subject.orEmpty()
                val lowerSubject = subject.lowercase()
                if (lowerSubject.contains("otp") ||
                    lowerSubject.contains("failed") ||
                    lowerSubject.contains("declined") ||
                    lowerSubject.contains("unsuccessful")
                ) {
                    skipped++
                    continue
                }

                val messageId = message.getHeader("Message-ID")?.firstOrNull()
                val receivedAt = (message.receivedDate ?: message.sentDate)?.time
                    ?: System.currentTimeMillis()
                val body = extractBestBodyFast(message)
                if (body == null) {
                    skipped++
                    continue
                }

                when (
                    val result = FamAppEmailParser.parseEmail(
                        subject = subject,
                        body = body.content,
                        isHtml = body.isHtml,
                        receivedAtMillis = receivedAt,
                        messageId = messageId
                    )
                ) {
                    is FamAppParseResult.Parsed -> {
                        if (onExpenseParsed(result.expense)) {
                            imported++
                        } else {
                            duplicates++
                        }
                    }
                    is FamAppParseResult.Skipped -> skipped++
                }
            }

            EmailFetchResult.Success(
                scannedCount = total,
                importedCount = imported,
                duplicateCount = duplicates,
                skippedCount = skipped
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (auth: AuthenticationFailedException) {
            EmailFetchResult.AuthError(
                "Sign-in failed. Turn on 2-Step Verification and use a 16-letter Gmail App Password (not your regular password)."
            )
        } catch (msg: MessagingException) {
            EmailFetchResult.NetworkError(
                message = msg.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not connect to Gmail IMAP.",
                importedCount = imported
            )
        } catch (e: Exception) {
            EmailFetchResult.NetworkError(
                message = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Email sync failed.",
                importedCount = imported
            )
        } finally {
            runCatching { inbox?.close(false) }
            runCatching { store?.close() }
        }
    }

    /**
     * Reads text/plain first and returns immediately if it contains transaction markers,
     * avoiding downloading large HTML bodies over slow mobile connections.
     */
    private fun extractBestBodyFast(part: Part): ExtractedBody? {
        if (Part.ATTACHMENT.equals(part.disposition, ignoreCase = true)) return null

        if (part.isMimeType("text/plain")) {
            val text = runCatching { part.content as? String }.getOrNull()
            return if (!text.isNullOrBlank()) ExtractedBody(text, isHtml = false) else null
        }
        if (part.isMimeType("text/html")) {
            val html = runCatching { part.content as? String }.getOrNull()
            return if (!html.isNullOrBlank()) ExtractedBody(html, isHtml = true) else null
        }

        val multipart = runCatching { part.content as? Multipart }.getOrNull() ?: return null
        var fallbackPlain: ExtractedBody? = null
        var fallbackHtml: ExtractedBody? = null

        // Pass 1: inspect text/plain parts first (tiny payload vs styled HTML)
        for (i in 0 until multipart.count) {
            val bp = multipart.getBodyPart(i)
            if (Part.ATTACHMENT.equals(bp.disposition, ignoreCase = true)) continue
            if (bp.isMimeType("text/plain")) {
                val text = runCatching { bp.content as? String }.getOrNull().orEmpty()
                if (hasTransactionHint(text)) {
                    return ExtractedBody(text, isHtml = false)
                }
                if (fallbackPlain == null && text.isNotBlank()) {
                    fallbackPlain = ExtractedBody(text, isHtml = false)
                }
            }
        }

        // Pass 2: check nested multiparts
        for (i in 0 until multipart.count) {
            val bp = multipart.getBodyPart(i)
            if (Part.ATTACHMENT.equals(bp.disposition, ignoreCase = true)) continue
            if (bp.isMimeType("multipart/*")) {
                val nested = extractBestBodyFast(bp)
                if (nested != null && hasTransactionHint(nested.content)) {
                    return nested
                }
                if (nested != null && !nested.isHtml && fallbackPlain == null) {
                    fallbackPlain = nested
                } else if (nested != null && nested.isHtml && fallbackHtml == null) {
                    fallbackHtml = nested
                }
            }
        }

        // Pass 3: fall back to text/html only when plain text wasn't enough
        for (i in 0 until multipart.count) {
            val bp = multipart.getBodyPart(i)
            if (Part.ATTACHMENT.equals(bp.disposition, ignoreCase = true)) continue
            if (bp.isMimeType("text/html")) {
                val html = runCatching { bp.content as? String }.getOrNull().orEmpty()
                if (hasTransactionHint(html)) {
                    return ExtractedBody(html, isHtml = true)
                }
                if (fallbackHtml == null && html.isNotBlank()) {
                    fallbackHtml = ExtractedBody(html, isHtml = true)
                }
            }
        }

        return fallbackHtml ?: fallbackPlain
    }

    private fun hasTransactionHint(text: String): Boolean =
        text.contains("successfully paid", ignoreCase = true) ||
            text.contains("successfully received", ignoreCase = true) ||
            text.contains("transaction id", ignoreCase = true)

    private companion object {
        const val DEFAULT_MAX_MESSAGES = 100
    }
}
