package com.clearrupee.app.domain.model

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val biometricLockEnabled: Boolean = false,
    val lockGraceSeconds: Int = 60,
    val hideBalances: Boolean = false,
    val emailSyncEnabled: Boolean = false,
    val emailLastSyncMillis: Long = 0L,
    val emailLastSyncStatus: String = "",
    val emailLookbackDays: Int = 30,
    val quickPresets: List<QuickPreset> = QuickPreset.DEFAULTS,
    val cycleStartDay: Int = 1
)
