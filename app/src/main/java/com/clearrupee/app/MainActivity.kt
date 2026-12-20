package com.clearrupee.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearrupee.app.domain.model.ThemeMode
import com.clearrupee.app.ui.screens.BiometricLockScreen
import com.clearrupee.app.ui.screens.ClearRupeeRoot
import com.clearrupee.app.ui.security.BiometricAuthHelper
import com.clearrupee.app.ui.security.BiometricAvailability
import com.clearrupee.app.ui.state.ExpenseViewModel
import com.clearrupee.app.ui.state.LockViewModel
import com.clearrupee.app.ui.state.SettingsViewModel
import com.clearrupee.app.ui.theme.ClearRupeeTheme
import com.clearrupee.app.widget.ClearRupeeWidgetProvider
import kotlinx.coroutines.flow.map

sealed interface IncomingAction {
    data class SharedText(val text: String) : IncomingAction
    data object AddCash : IncomingAction
    data object AddIncome : IncomingAction
    data object EditPresets : IncomingAction
}

class MainActivity : FragmentActivity() {

    private val app by lazy { application as ClearRupeeApp }

    private val expenseViewModel: ExpenseViewModel by viewModels {
        ExpenseViewModel.Factory(
            expenseRepository = app.expenseRepository,
            budgetRepository = app.budgetRepository,
            smsParser = app.smsParser,
            cycleStartDayFlow = app.preferencesRepository.preferencesFlow.map { it.cycleStartDay },
            onLedgerChanged = { ClearRupeeWidgetProvider.refreshAll(app) }
        )
    }

    private val settingsViewModel: SettingsViewModel by viewModels {
        SettingsViewModel.Factory(
            appContext = app,
            preferencesRepository = app.preferencesRepository,
            emailCredentialStore = app.emailCredentialStore,
            emailSyncRunner = app.emailSyncRunner
        )
    }

    private val lockViewModel: LockViewModel by viewModels()

    private var pendingAction by mutableStateOf<IncomingAction?>(null)
    private var biometricError by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractIncomingAction(intent)?.let { pendingAction = it }

        setContent {
            val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
            val isLocked by lockViewModel.isLocked.collectAsStateWithLifecycle()
            val useDark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(useDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            LaunchedEffect(prefs.biometricLockEnabled) {
                if (prefs.biometricLockEnabled &&
                    BiometricAuthHelper.checkAvailability(this@MainActivity) == BiometricAvailability.AVAILABLE
                ) {
                    lockViewModel.onAppLaunch(biometricEnabled = true)
                }
            }

            ClearRupeeTheme(themeMode = prefs.themeMode) {
                if (isLocked) {
                    LaunchedEffect(Unit) {
                        triggerBiometricPrompt()
                    }
                    BiometricLockScreen(
                        errorMessage = biometricError,
                        onUnlockClick = { triggerBiometricPrompt() }
                    )
                } else {
                    ClearRupeeRoot(
                        expenseViewModel = expenseViewModel,
                        settingsViewModel = settingsViewModel,
                        pendingAction = pendingAction,
                        onActionConsumed = { pendingAction = null },
                        onBiometricPreferenceChanged = lockViewModel::onBiometricSettingChanged
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingAction(intent)?.let { pendingAction = it }
    }

    override fun onStop() {
        super.onStop()
        lockViewModel.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        val prefs = settingsViewModel.preferences.value
        val canAuth = BiometricAuthHelper.checkAvailability(this) == BiometricAvailability.AVAILABLE
        lockViewModel.onAppForegrounded(
            biometricEnabled = prefs.biometricLockEnabled && canAuth,
            graceSeconds = prefs.lockGraceSeconds
        )
    }

    private fun triggerBiometricPrompt() {
        biometricError = null
        BiometricAuthHelper.authenticate(
            activity = this,
            onSuccess = {
                biometricError = null
                lockViewModel.unlock()
            },
            onError = { msg ->
                biometricError = msg
            }
        )
    }

    private fun extractIncomingAction(intent: Intent?): IncomingAction? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { IncomingAction.SharedText(it) }
                } else null
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return null
                if (uri.scheme != "clearrupee") return null
                when (uri.host) {
                    "add" -> uri.getQueryParameter("text")
                        ?.takeIf { it.isNotBlank() }
                        ?.let { IncomingAction.SharedText(it) }
                    "add-cash" -> IncomingAction.AddCash
                    "add-income" -> IncomingAction.AddIncome
                    "edit-presets" -> IncomingAction.EditPresets
                    else -> null
                }
            }
            else -> null
        }
    }
}
