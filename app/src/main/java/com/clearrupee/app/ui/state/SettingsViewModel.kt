package com.clearrupee.app.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clearrupee.app.data.email.EmailCredentialStore
import com.clearrupee.app.data.email.EmailSyncOutcome
import com.clearrupee.app.data.email.EmailSyncRunner
import com.clearrupee.app.data.email.EmailSyncScheduler
import com.clearrupee.app.data.preferences.PreferencesRepository
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.model.QuickPreset
import com.clearrupee.app.domain.model.ThemeMode
import com.clearrupee.app.domain.model.UserPreferences
import com.clearrupee.app.domain.parser.FamAppEmailParser
import com.clearrupee.app.domain.util.BillingCycle
import com.clearrupee.app.widget.ClearRupeeWidgetProvider
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EmailSyncUiState(
    val isConfigured: Boolean = false,
    val configuredEmail: String = "",
    val senderFilter: String = FamAppEmailParser.DEFAULT_SENDER,
    val isSyncing: Boolean = false,
    val syncProgressText: String = ""
)

class SettingsViewModel(
    private val appContext: Context,
    private val preferencesRepository: PreferencesRepository,
    private val emailCredentialStore: EmailCredentialStore,
    private val emailSyncRunner: EmailSyncRunner
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    private val _emailUiState = MutableStateFlow(readEmailUiState())
    val emailUiState: StateFlow<EmailSyncUiState> = _emailUiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun cycleThemeQuick() {
        val next = when (preferences.value.themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBiometricLockEnabled(enabled) }
    }

    fun setLockGraceSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setLockGraceSeconds(seconds) }
    }

    fun setHideBalances(hide: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHideBalances(hide)
            ClearRupeeWidgetProvider.refreshAll(appContext)
        }
    }

    fun toggleHideBalances() {
        viewModelScope.launch {
            preferencesRepository.setHideBalances(!preferences.value.hideBalances)
            ClearRupeeWidgetProvider.refreshAll(appContext)
        }
    }

    fun setCycleStartDay(day: Int) {
        val safeDay = BillingCycle.normalizeStartDay(day)
        viewModelScope.launch {
            preferencesRepository.setCycleStartDay(safeDay)
            ClearRupeeWidgetProvider.refreshAll(appContext)
            _messages.emit("Month start day set to ${BillingCycle.formatOrdinalDay(safeDay)}")
        }
    }

    fun addQuickPreset(
        title: String,
        amountPaise: Long,
        category: ExpenseCategory,
        paymentMethod: PaymentMethod
    ) {
        viewModelScope.launch {
            val current = preferences.value.quickPresets
            val updated = current + QuickPreset(
                title = title.trim(),
                amountPaise = amountPaise,
                category = category,
                paymentMethod = paymentMethod
            )
            preferencesRepository.saveQuickPresets(updated)
            ClearRupeeWidgetProvider.refreshAll(appContext)
            _messages.emit("Added quick preset \"${title.trim()}\"")
        }
    }

    fun removeQuickPreset(id: String) {
        viewModelScope.launch {
            val updated = preferences.value.quickPresets.filterNot { it.id == id }
            preferencesRepository.saveQuickPresets(updated)
            ClearRupeeWidgetProvider.refreshAll(appContext)
            _messages.emit("Removed preset")
        }
    }

    fun saveEmailConfig(
        email: String,
        appPassword: String,
        senderFilter: String,
        lookbackDays: Int
    ): String? {
        val cleanEmail = email.trim()
        val cleanPassword = appPassword.filterNot { it.isWhitespace() }
        val existing = if (cleanPassword.isEmpty()) emailCredentialStore.getCredentials() else null
        val passwordToSave = cleanPassword.ifEmpty { existing?.appPassword.orEmpty() }

        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return "Enter a valid Gmail address."
        }
        if (passwordToSave.isEmpty()) {
            return "Enter your 16-letter Gmail App Password."
        }

        val cleanSender = senderFilter.trim().ifEmpty { FamAppEmailParser.DEFAULT_SENDER }
        runCatching {
            emailCredentialStore.saveCredentials(
                email = cleanEmail,
                appPassword = passwordToSave,
                senderFilter = cleanSender
            )
        }.onFailure { err ->
            return "Could not encrypt password: ${err.localizedMessage ?: "Keystore error"}"
        }

        _emailUiState.value = readEmailUiState()
        viewModelScope.launch {
            preferencesRepository.setEmailLookbackDays(lookbackDays)
            preferencesRepository.setEmailSyncEnabled(true)
            EmailSyncScheduler.schedulePeriodicSync(appContext)
            syncEmailNowInternal(forceFullLookback = true)
        }
        return null
    }

    fun setEmailSyncEnabled(enabled: Boolean): Boolean {
        if (enabled && !emailCredentialStore.hasCredentials()) {
            return false
        }
        viewModelScope.launch {
            preferencesRepository.setEmailSyncEnabled(enabled)
            if (enabled) {
                EmailSyncScheduler.schedulePeriodicSync(appContext)
                _messages.emit("Auto-sync enabled (every 15 min)")
            } else {
                EmailSyncScheduler.cancelPeriodicSync(appContext)
                _messages.emit("Auto-sync paused")
            }
        }
        return true
    }

    fun syncEmailNow(forceFullLookback: Boolean = false) {
        if (_emailUiState.value.isSyncing) return
        viewModelScope.launch {
            syncEmailNowInternal(forceFullLookback)
        }
    }

    private suspend fun syncEmailNowInternal(forceFullLookback: Boolean) {
        _emailUiState.update { it.copy(isSyncing = true, syncProgressText = "Connecting to Gmail...") }
        try {
            val outcome = emailSyncRunner.syncOnce(
                forceFullLookback = forceFullLookback,
                onProgress = { msg ->
                    _emailUiState.update { it.copy(syncProgressText = msg) }
                }
            )
            when (outcome) {
                is EmailSyncOutcome.Synced -> _messages.emit(outcome.summary)
                is EmailSyncOutcome.NotConfigured -> _messages.emit(outcome.message)
                is EmailSyncOutcome.AuthFailure -> _messages.emit(outcome.message)
                is EmailSyncOutcome.TransientFailure -> _messages.emit(outcome.message)
            }
        } finally {
            _emailUiState.update { it.copy(isSyncing = false, syncProgressText = "") }
        }
    }

    fun disconnectEmail() {
        EmailSyncScheduler.cancelPeriodicSync(appContext)
        emailCredentialStore.clearCredentials()
        _emailUiState.value = readEmailUiState()
        viewModelScope.launch {
            preferencesRepository.resetEmailSyncState()
            _messages.emit("Disconnected Gmail sync and removed saved password")
        }
    }

    private fun readEmailUiState(): EmailSyncUiState = EmailSyncUiState(
        isConfigured = emailCredentialStore.hasCredentials(),
        configuredEmail = emailCredentialStore.getConfiguredEmail().orEmpty(),
        senderFilter = emailCredentialStore.getSenderFilter(),
        isSyncing = false
    )

    class Factory(
        private val appContext: Context,
        private val preferencesRepository: PreferencesRepository,
        private val emailCredentialStore: EmailCredentialStore,
        private val emailSyncRunner: EmailSyncRunner
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(
                appContext = appContext.applicationContext,
                preferencesRepository = preferencesRepository,
                emailCredentialStore = emailCredentialStore,
                emailSyncRunner = emailSyncRunner
            ) as T
    }
}
