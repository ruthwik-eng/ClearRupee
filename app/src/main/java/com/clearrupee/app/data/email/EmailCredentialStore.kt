package com.clearrupee.app.data.email

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.clearrupee.app.domain.parser.FamAppEmailParser
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class EmailCredentials(
    val email: String,
    val appPassword: String,
    val senderFilter: String = FamAppEmailParser.DEFAULT_SENDER,
    val imapHost: String = DEFAULT_IMAP_HOST,
    val imapPort: Int = DEFAULT_IMAP_PORT
) {
    companion object {
        const val DEFAULT_IMAP_HOST = "imap.gmail.com"
        const val DEFAULT_IMAP_PORT = 993
    }
}

/**
 * Stores IMAP credentials locally on-device with the App Password encrypted
 * using an AES-256-GCM key held inside the Android Keystore.
 */
class EmailCredentialStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun hasCredentials(): Boolean =
        !prefs.getString(KEY_EMAIL, null).isNullOrBlank() &&
            !prefs.getString(KEY_PASSWORD_CIPHER, null).isNullOrBlank() &&
            !prefs.getString(KEY_PASSWORD_IV, null).isNullOrBlank()

    fun getConfiguredEmail(): String? = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

    fun getSenderFilter(): String =
        prefs.getString(KEY_SENDER, null)?.takeIf { it.isNotBlank() }
            ?: FamAppEmailParser.DEFAULT_SENDER

    fun saveCredentials(
        email: String,
        appPassword: String,
        senderFilter: String = FamAppEmailParser.DEFAULT_SENDER,
        imapHost: String = EmailCredentials.DEFAULT_IMAP_HOST,
        imapPort: Int = EmailCredentials.DEFAULT_IMAP_PORT
    ) {
        val cleanEmail = email.trim()
        val cleanPassword = appPassword.filterNot { it.isWhitespace() }
        val cleanSender = senderFilter.trim().ifEmpty { FamAppEmailParser.DEFAULT_SENDER }
        val cleanHost = imapHost.trim().ifEmpty { EmailCredentials.DEFAULT_IMAP_HOST }

        require(cleanEmail.isNotEmpty()) { "Email address is required" }
        require(cleanPassword.isNotEmpty()) { "App Password is required" }

        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encrypted = cipher.doFinal(cleanPassword.toByteArray(Charsets.UTF_8))
        val ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val cipherBase64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)

        prefs.edit()
            .putString(KEY_EMAIL, cleanEmail)
            .putString(KEY_PASSWORD_CIPHER, cipherBase64)
            .putString(KEY_PASSWORD_IV, ivBase64)
            .putString(KEY_SENDER, cleanSender)
            .putString(KEY_HOST, cleanHost)
            .putInt(KEY_PORT, imapPort)
            .apply()
    }

    fun getCredentials(): EmailCredentials? {
        val email = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() } ?: return null
        val cipherBase64 = prefs.getString(KEY_PASSWORD_CIPHER, null) ?: return null
        val ivBase64 = prefs.getString(KEY_PASSWORD_IV, null) ?: return null
        val sender = getSenderFilter()
        val host = prefs.getString(KEY_HOST, null)?.takeIf { it.isNotBlank() }
            ?: EmailCredentials.DEFAULT_IMAP_HOST
        val port = prefs.getInt(KEY_PORT, EmailCredentials.DEFAULT_IMAP_PORT)

        val decryptedPassword = runCatching {
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val encrypted = Base64.decode(cipherBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null

        return EmailCredentials(
            email = email,
            appPassword = decryptedPassword,
            senderFilter = sender,
            imapHost = host,
            imapPort = port
        )
    }

    fun clearCredentials() {
        prefs.edit().clear().apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "clearrupee_famapp_imap_key"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128

        const val PREFS_NAME = "clearrupee_email_creds"
        const val KEY_EMAIL = "email"
        const val KEY_PASSWORD_CIPHER = "password_cipher"
        const val KEY_PASSWORD_IV = "password_iv"
        const val KEY_SENDER = "sender_filter"
        const val KEY_HOST = "imap_host"
        const val KEY_PORT = "imap_port"
    }
}
