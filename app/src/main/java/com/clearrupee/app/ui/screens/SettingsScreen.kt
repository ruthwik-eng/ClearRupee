package com.clearrupee.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearrupee.app.BuildConfig
import com.clearrupee.app.domain.model.BudgetKeys
import com.clearrupee.app.domain.model.BudgetValidator
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ThemeMode
import com.clearrupee.app.domain.model.UserPreferences
import com.clearrupee.app.domain.util.BillingCycle
import com.clearrupee.app.domain.util.InrFormatter
import com.clearrupee.app.ui.components.categoryIcon
import com.clearrupee.app.ui.security.BiometricAvailability
import com.clearrupee.app.ui.state.EmailSyncUiState
import com.clearrupee.app.ui.theme.LocalClearRupeeColors
import com.clearrupee.app.ui.theme.categoryAccentColor
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    budgets: Map<String, Long>,
    preferences: UserPreferences,
    emailUiState: EmailSyncUiState,
    biometricAvailability: BiometricAvailability,
    onSaveBudget: (categoryKey: String, limitPaise: Long) -> Unit,
    onSaveEmailConfig: (email: String, appPassword: String, senderFilter: String, lookbackDays: Int) -> String?,
    onToggleEmailSync: (Boolean) -> Boolean,
    onSyncEmailNow: () -> Unit,
    onDisconnectEmail: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onGracePeriodChange: (Int) -> Unit,
    onHideBalancesChange: (Boolean) -> Unit,
    onExportCsvClick: () -> Unit,
    onClearAllData: () -> Unit,
    onCycleStartDayChange: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalClearRupeeColors.current.isDark
    var editingBudgetTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var budgetAmountInput by remember { mutableStateOf("") }
    var budgetError by remember { mutableStateOf<String?>(null) }
    var showCycleDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val normalizedCycleStartDay = BillingCycle.normalizeStartDay(preferences.cycleStartDay)

    var showEmailDialog by remember { mutableStateOf(false) }
    var emailInput by remember { mutableStateOf(emailUiState.configuredEmail) }
    var appPasswordInput by remember { mutableStateOf("") }
    var senderInput by remember { mutableStateOf(emailUiState.senderFilter) }
    var lookbackDaysInput by remember { mutableStateOf(preferences.emailLookbackDays) }
    var emailFormError by remember { mutableStateOf<String?>(null) }

    val openEmailDialog = {
        emailInput = emailUiState.configuredEmail
        appPasswordInput = ""
        senderInput = emailUiState.senderFilter
        lookbackDaysInput = preferences.emailLookbackDays
        emailFormError = null
        showEmailDialog = true
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "title") {
            Text(
                text = "Settings & Budgets",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // Appearance
        item(key = "appearance_section") {
            SettingsSection(title = "Appearance") {
                SegmentedOptionRow(
                    options = ThemeMode.entries,
                    selected = preferences.themeMode,
                    labelFor = { it.label },
                    onSelect = onThemeModeChange
                )
            }
        }

        // Security & Privacy
        item(key = "security_section") {
            SettingsSection(title = "Security & Privacy") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = "Biometric App Lock",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val subtitle = when (biometricAvailability) {
                                    BiometricAvailability.AVAILABLE -> "Require fingerprint or device lock"
                                    BiometricAvailability.NOT_ENROLLED -> "Set up a screen lock in Android Settings first"
                                    BiometricAvailability.UNAVAILABLE -> "Biometric hardware unavailable"
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        CleanSwitch(
                            checked = preferences.biometricLockEnabled,
                            enabled = biometricAvailability == BiometricAvailability.AVAILABLE || preferences.biometricLockEnabled,
                            onCheckedChange = onBiometricToggle
                        )
                    }

                    if (preferences.biometricLockEnabled) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Auto-lock after leaving app",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            SegmentedOptionRow(
                                options = listOf(0, 60, 300),
                                selected = preferences.lockGraceSeconds,
                                labelFor = { sec ->
                                    when (sec) {
                                        0 -> "Now"
                                        60 -> "1 min"
                                        else -> "5 min"
                                    }
                                },
                                onSelect = onGracePeriodChange
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Mask Balances",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Hide ₹ amounts behind bullets",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        CleanSwitch(
                            checked = preferences.hideBalances,
                            onCheckedChange = onHideBalancesChange
                        )
                    }
                }
            }
        }

        // FamApp Email Sync (compact, styled identically to Security card)
        item(key = "email_sync_section") {
            SettingsSection(title = "FamApp Email Sync") {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "Auto-Sync Gmail Receipts",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (emailUiState.isConfigured) {
                                        emailUiState.configuredEmail
                                    } else {
                                        "Read-only IMAP via App Password"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        CleanSwitch(
                            checked = preferences.emailSyncEnabled && emailUiState.isConfigured,
                            onCheckedChange = { enabled ->
                                if (!onToggleEmailSync(enabled) && enabled) {
                                    openEmailDialog()
                                }
                            }
                        )
                    }

                    if (emailUiState.isSyncing && emailUiState.syncProgressText.isNotBlank()) {
                        Text(
                            text = emailUiState.syncProgressText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (preferences.emailLastSyncMillis > 0L || preferences.emailLastSyncStatus.isNotBlank()) {
                        val timeText = if (preferences.emailLastSyncMillis > 0L) {
                            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                .format(Date(preferences.emailLastSyncMillis))
                        } else {
                            null
                        }
                        val statusLine = listOfNotNull(timeText, preferences.emailLastSyncStatus.takeIf { it.isNotBlank() })
                            .joinToString(" · ")
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = openEmailDialog,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Text(if (emailUiState.isConfigured) "Edit Gmail" else "Configure")
                        }
                        Button(
                            onClick = onSyncEmailNow,
                            enabled = emailUiState.isConfigured && !emailUiState.isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                disabledContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            if (emailUiState.isSyncing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Syncing...")
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Sync Now")
                            }
                        }
                    }

                    if (emailUiState.isConfigured) {
                        TextButton(
                            onClick = onDisconnectEmail,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Disconnect Gmail", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Monthly Budgets (INR)
        item(key = "budgets_section") {
            SettingsSection(title = "Monthly Budgets (INR)") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    MonthStartDayRow(
                        startDay = normalizedCycleStartDay,
                        onClick = { showCycleDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    val overallLimit = budgets[BudgetKeys.OVERALL] ?: 0L
                    val allocatedSum = BudgetValidator.sumCategoryBudgets(budgets)
                    BudgetEditRow(
                        label = "Overall Monthly Budget",
                        limitPaise = overallLimit,
                        accentColor = MaterialTheme.colorScheme.primary,
                        icon = null,
                        onClick = {
                            editingBudgetTarget = BudgetKeys.OVERALL to "Overall Monthly Budget"
                            budgetAmountInput = if (overallLimit > 0L) (overallLimit / 100L).toString() else ""
                            budgetError = null
                        }
                    )
                    if (overallLimit > 0L && allocatedSum > 0L) {
                        val unallocated = overallLimit - allocatedSum
                        val summaryText = if (unallocated >= 0L) {
                            "Allocated ${InrFormatter.formatPaise(allocatedSum)} of ${InrFormatter.formatPaise(overallLimit)} • ${InrFormatter.formatPaise(unallocated)} unallocated"
                        } else {
                            "Over-allocated by ${InrFormatter.formatPaise(-unallocated)} (${InrFormatter.formatPaise(allocatedSum)} / ${InrFormatter.formatPaise(overallLimit)})"
                        }
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unallocated >= 0L) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }

                    ExpenseCategory.entries.forEach { cat ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        val cap = budgets[cat.name] ?: 0L
                        BudgetEditRow(
                            label = cat.label,
                            limitPaise = cap,
                            accentColor = categoryAccentColor(cat, isDark),
                            icon = categoryIcon(cat),
                            onClick = {
                                editingBudgetTarget = cat.name to "${cat.label} Budget"
                                budgetAmountInput = if (cap > 0L) (cap / 100L).toString() else ""
                                budgetError = null
                            }
                        )
                    }
                }
            }
        }

        // Data Actions (clean compact rows, zero clutter)
        item(key = "data_section") {
            SettingsSection(title = "Data") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsActionRow(
                        icon = Icons.Outlined.Download,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Export CSV",
                        subtitle = "Save expenses via Android document picker",
                        onClick = onExportCsvClick
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        iconTint = MaterialTheme.colorScheme.error,
                        title = "Clear All Data",
                        titleColor = MaterialTheme.colorScheme.error,
                        subtitle = "Remove all saved expenses and budgets",
                        onClick = { showClearConfirm = true }
                    )
                }
            }
        }

        item(key = "version_footer") {
            Text(
                text = "ClearRupee v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
    }

    // Month Start Day Dialog
    if (showCycleDialog) {
        MonthStartDayDialog(
            initialDay = normalizedCycleStartDay,
            onDismiss = { showCycleDialog = false },
            onSave = { selectedDay ->
                onCycleStartDayChange(BillingCycle.normalizeStartDay(selectedDay))
                showCycleDialog = false
            }
        )
    }

    // Budget Edit Dialog
    editingBudgetTarget?.let { (key, label) ->
        AlertDialog(
            onDismissRequest = {
                budgetError = null
                editingBudgetTarget = null
            },
            title = { Text(label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = budgetAmountInput,
                        onValueChange = {
                            budgetAmountInput = it
                            budgetError = null
                        },
                        label = { Text("Monthly Cap (₹)") },
                        prefix = { Text("₹ ") },
                        placeholder = { Text("0 to clear cap") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = budgetError != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    budgetError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = budgetAmountInput.trim()
                        val paise = if (trimmed.isEmpty() || trimmed == "0") {
                            0L
                        } else {
                            InrFormatter.parseRupeesToPaise(trimmed)
                        }
                        if (paise == null) {
                            budgetError = "Enter a valid amount (or 0 to clear)."
                            return@Button
                        }
                        val validationError = BudgetValidator.validateBudgetUpdate(
                            targetKey = key,
                            newLimitPaise = paise,
                            currentBudgets = budgets,
                            formatPaise = { InrFormatter.formatPaise(it) }
                        )
                        if (validationError != null) {
                            budgetError = validationError
                            return@Button
                        }
                        onSaveBudget(key, paise)
                        budgetError = null
                        editingBudgetTarget = null
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        budgetError = null
                        editingBudgetTarget = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Gmail Configuration Dialog
    if (showEmailDialog) {
        AlertDialog(
            onDismissRequest = {
                appPasswordInput = ""
                showEmailDialog = false
            },
            title = { Text("Configure Gmail IMAP") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Connects read-only to imap.gmail.com:993 (SSL/TLS) and never modifies or deletes emails. Your App Password is encrypted with Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = {
                            emailInput = it
                            emailFormError = null
                        },
                        label = { Text("Gmail address") },
                        placeholder = { Text("you@gmail.com") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = appPasswordInput,
                        onValueChange = {
                            appPasswordInput = it
                            emailFormError = null
                        },
                        label = {
                            Text(
                                if (emailUiState.isConfigured) {
                                    "App Password (blank keeps current)"
                                } else {
                                    "16-letter App Password"
                                }
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = senderInput,
                        onValueChange = { senderInput = it },
                        label = { Text("Sender filter") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Initial import window",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(7 to "7 days", 30 to "30 days", 90 to "90 days").forEach { (days, label) ->
                                FilterChip(
                                    selected = lookbackDaysInput == days,
                                    onClick = { lookbackDaysInput = days },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    emailFormError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val error = onSaveEmailConfig(
                            emailInput,
                            appPasswordInput,
                            senderInput,
                            lookbackDaysInput
                        )
                        if (error == null) {
                            appPasswordInput = ""
                            emailFormError = null
                            showEmailDialog = false
                        } else {
                            emailFormError = error
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save & Sync")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        appPasswordInput = ""
                        showEmailDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Clear Data Confirmation Dialog
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            icon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
            title = { Text("Clear all local data?") },
            text = {
                Text("This permanently removes all saved expenses and monthly budgets from this device. Export a CSV first if you want a backup.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Clear Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            content()
        }
    }
}

@Composable
private fun <T> SegmentedOptionRow(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    val activeBg = LocalClearRupeeColors.current.segmentedActive
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .height(44.dp),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selected
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (isSelected) activeBg else Color.Transparent)
                        .clickable { onSelect(option) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            uncheckedBorderColor = MaterialTheme.colorScheme.outline
        )
    )
}

@Composable
private fun MonthStartDayRow(
    startDay: Int,
    onClick: () -> Unit
) {
    val safeDay = BillingCycle.normalizeStartDay(startDay)
    val accentColor = MaterialTheme.colorScheme.primary
    val subtitle = if (safeDay == BillingCycle.MIN_START_DAY) {
        "Calendar month (1st – end)"
    } else {
        val currentRange = BillingCycle.rangeForKey(
            BillingCycle.currentCycleKey(safeDay),
            safeDay
        )
        "Cycle: ${currentRange.label}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Month Start Day",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = BillingCycle.formatOrdinalDay(safeDay),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accentColor
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthStartDayDialog(
    initialDay: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var selectedDay by remember(initialDay) {
        mutableIntStateOf(BillingCycle.normalizeStartDay(initialDay))
    }
    val presets = listOf(1 to "1st", 15 to "15th", 20 to "20th", 25 to "25th", 31 to "Last")
    val previewRange = BillingCycle.rangeForKey(
        BillingCycle.currentCycleKey(selectedDay),
        selectedDay
    )
    val canDecrement = selectedDay > BillingCycle.MIN_START_DAY
    val canIncrement = selectedDay < BillingCycle.MAX_START_DAY

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Month Start Day") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Choose the day your monthly budget cycle begins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Quick presets",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        presets.forEach { (day, label) ->
                            FilterChip(
                                selected = selectedDay == day,
                                onClick = { selectedDay = day },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedDay = BillingCycle.normalizeStartDay(selectedDay - 1)
                            },
                            enabled = canDecrement,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = if (canDecrement) 1f else 0.45f)
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "Decrease start day",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Day $selectedDay",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = BillingCycle.formatOrdinalDay(selectedDay),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                selectedDay = BillingCycle.normalizeStartDay(selectedDay + 1)
                            },
                            enabled = canIncrement,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = if (canIncrement) 1f else 0.45f)
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Increase start day",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Current cycle preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = previewRange.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = "Days 29–31 automatically use the last day of shorter months (like February).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(BillingCycle.normalizeStartDay(selectedDay)) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun BudgetEditRow(
    label: String,
    limitPaise: Long,
    accentColor: Color,
    icon: ImageVector?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = if (limitPaise > 0L) InrFormatter.formatPaise(limitPaise) else "Not set",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (limitPaise > 0L) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    titleColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp)
        )
    }
}
