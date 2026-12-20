package com.clearrupee.app.data.email

import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.parser.FamAppEmailParser
import com.clearrupee.app.domain.parser.FamAppParseResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
        val parsedExpenses: List<Expense>,
        val skippedCount: Int
    ) : EmailFetchResult

    data class AuthError(val message: String) : EmailFetchResult
    data class NetworkError(val message: String) : EmailFetchResult
}

private data class ExtractedBody(
    val content: String,
    val isHtml: Boolean
)

/**
 * Read-only IMAPS client that searches INBOX strictly for the configured FamApp sender
 * without deleting, moving, or marking any messages as read.
 */
class ImapEmailFetcher {

    suspend fun fetchExpensesSince(
        credentials: EmailCredentials,
        sinceMillis: Long,
        maxMessages: Int = DEFAULT_MAX_MESSAGES,
        onProgress: (String) -> Unit = {}
    ): EmailFetchResult = withContext(Dispatchers.IO) {
        var store: Store? = null
        var inbox: Folder? = null

        try {
            onProgress("Connecting to Gmail IMAP...")
            val props = Properties().apply {
                put("mail.store.protocol", "imaps")
                put("mail.imaps.host", credentials.imapHost)
                put("mail.imaps.port", credentials.imapPort.toString())
                put("mail.imaps.ssl.enable", "true")
                put("mail.imaps.ssl.checkserveridentity", "true")
                put("mail.imaps.connectiontimeout", "12000")
                put("mail.imaps.timeout", "15000")
                put("mail.imaps.writetimeout", "12000")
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
            val recentMatches = if (matches.size > maxMessages) {
                matches.copyOfRange(matches.size - maxMessages, matches.size)
            } else {
                matches
            }

            if (recentMatches.isEmpty()) {
                return@withContext EmailFetchResult.Success(
                    scannedCount = 0,
                    parsedExpenses = emptyList(),
                    skippedCount = 0
                )
            }

            // Batch-fetch envelopes & Message-ID headers in a single IMAP round trip
            val profile = FetchProfile().apply {
                add(FetchProfile.Item.ENVELOPE)
                add(FetchProfile.Item.CONTENT_INFO)
                add("Message-ID")
            }
            inbox.fetch(recentMatches, profile)

            val parsed = mutableListOf<Expense>()
            var skipped = 0

            for ((idx, message) in recentMatches.withIndex()) {
                onProgress("Reading receipt ${idx + 1} of ${recentMatches.size}...")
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
                val body = extractBestBody(message)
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
                    is FamAppParseResult.Parsed -> parsed.add(result.expense)
                    is FamAppParseResult.Skipped -> skipped++
                }
            }

            EmailFetchResult.Success(
                scannedCount = recentMatches.size,
                parsedExpenses = parsed,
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
                msg.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not connect to Gmail IMAP."
            )
        } catch (e: Exception) {
            EmailFetchResult.NetworkError(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Email sync failed."
            )
        } finally {
            runCatching { inbox?.close(false) }
            runCatching { store?.close() }
        }
    }

    private fun extractBestBody(part: Part): ExtractedBody? {
        val plainCandidates = mutableListOf<String>()
        val htmlCandidates = mutableListOf<String>()
        collectBodyParts(part, plainCandidates, htmlCandidates)

        val preferredPlain = plainCandidates.firstOrNull {
            it.contains("successfully paid", ignoreCase = true) ||
                it.contains("successfully received", ignoreCase = true) ||
                it.contains("transaction id", ignoreCase = true)
        }
        if (preferredPlain != null) {
            return ExtractedBody(content = preferredPlain, isHtml = false)
        }

        val preferredHtml = htmlCandidates.firstOrNull {
            it.contains("successfully paid", ignoreCase = true) ||
                it.contains("successfully received", ignoreCase = true) ||
                it.contains("transaction id", ignoreCase = true)
        }
        if (preferredHtml != null) {
            return ExtractedBody(content = preferredHtml, isHtml = true)
        }

        if (htmlCandidates.isNotEmpty()) {
            return ExtractedBody(content = htmlCandidates.joinToString("\n"), isHtml = true)
        }
        if (plainCandidates.isNotEmpty()) {
            return ExtractedBody(content = plainCandidates.joinToString("\n"), isHtml = false)
        }
        return null
    }

    private fun collectBodyParts(
        part: Part,
        plainCandidates: MutableList<String>,
        htmlCandidates: MutableList<String>
    ) {
        if (Part.ATTACHMENT.equals(part.disposition, ignoreCase = true)) return

        val content = runCatching { part.content }.getOrNull() ?: return
        when {
            part.isMimeType("text/plain") && content is String -> {
                plainCandidates.add(content)
            }
            part.isMimeType("text/html") && content is String -> {
                htmlCandidates.add(content)
            }
            content is Multipart -> {
                for (i in 0 until content.count) {
                    collectBodyParts(content.getBodyPart(i), plainCandidates, htmlCandidates)
                }
            }
            part.isMimeType("multipart/*") && content is Message -> {
                collectBodyParts(content, plainCandidates, htmlCandidates)
            }
        }
    }

    private companion object {
        const val DEFAULT_MAX_MESSAGES = 100
    }
}
