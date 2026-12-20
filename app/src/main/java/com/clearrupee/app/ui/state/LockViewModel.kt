package com.clearrupee.app.ui.state

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LockViewModel : ViewModel() {

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var backgroundedAtElapsedMs: Long? = null
    private var hasUnlockedThisSession: Boolean = false

    fun onAppLaunch(biometricEnabled: Boolean) {
        if (biometricEnabled && !hasUnlockedThisSession) {
            _isLocked.value = true
        }
    }

    fun onAppBackgrounded() {
        backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
    }

    fun onAppForegrounded(biometricEnabled: Boolean, graceSeconds: Int) {
        if (!biometricEnabled) {
            _isLocked.value = false
            return
        }
        val bgAt = backgroundedAtElapsedMs ?: return
        val elapsedSec = (SystemClock.elapsedRealtime() - bgAt) / 1000L
        if (elapsedSec >= graceSeconds) {
            _isLocked.value = true
        }
        backgroundedAtElapsedMs = null
    }

    fun unlock() {
        hasUnlockedThisSession = true
        _isLocked.value = false
    }

    fun onBiometricSettingChanged(enabled: Boolean) {
        if (!enabled) {
            _isLocked.value = false
        } else {
            hasUnlockedThisSession = true
        }
    }
}
