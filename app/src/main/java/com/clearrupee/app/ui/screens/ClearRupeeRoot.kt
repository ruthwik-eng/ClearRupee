package com.clearrupee.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearrupee.app.IncomingAction
import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.model.TransactionType
import com.clearrupee.app.domain.util.InrFormatter
import com.clearrupee.app.ui.components.AddEditExpenseSheet
import com.clearrupee.app.ui.security.BiometricAuthHelper
import com.clearrupee.app.ui.state.ExpenseViewModel
import com.clearrupee.app.ui.state.SettingsViewModel
import com.clearrupee.app.ui.state.UiEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainDestination(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon
) {
    OVERVIEW("Overview", Icons.Outlined.PieChart, Icons.Filled.PieChart),
    HISTORY("History", Icons.AutoMirrored.Outlined.ReceiptLong),
    SETTINGS("Settings", Icons.Outlined.Tune)
}

@Composable
fun ClearRupeeRoot(
    expenseViewModel: ExpenseViewModel,
    settingsViewModel: SettingsViewModel,
    pendingAction: IncomingAction?,
    onActionConsumed: () -> Unit,
    onBiometricPreferenceChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val overviewState by expenseViewModel.overviewState.collectAsStateWithLifecycle()
    val historyState by expenseViewModel.historyState.collectAsStateWithLifecycle()
    val searchQuery by expenseViewModel.searchQuery.collectAsStateWithLifecycle()
    val budgets by expenseViewModel.resolvedBudgets.collectAsStateWithLifecycle()
    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val emailUiState by settingsViewModel.emailUiState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainDestination.OVERVIEW) }
    var showAddEditSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var activeSharedSms by remember { mutableStateOf<String?>(null) }
    var sheetInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var sheetInitialPayment by remember { mutableStateOf<PaymentMethod?>(null) }
    var openPresetsDialog by remember { mutableStateOf(false) }

    val biometricAvailability = remember(context) {
        BiometricAuthHelper.checkAvailability(context)
    }

    // Handle Share Sheet, deep links, widget "+ Cash", and launcher app shortcuts
    LaunchedEffect(pendingAction) {
        when (pendingAction) {
            is IncomingAction.SharedText -> {
                editingExpense = null
                activeSharedSms = pendingAction.text
                sheetInitialType = TransactionType.EXPENSE
                sheetInitialPayment = null
                showAddEditSheet = true
                onActionConsumed()
            }
            IncomingAction.AddCash -> {
                editingExpense = null
                activeSharedSms = null
                sheetInitialType = TransactionType.EXPENSE
                sheetInitialPayment = PaymentMethod.CASH
                showAddEditSheet = true
                onActionConsumed()
            }
            IncomingAction.AddIncome -> {
                editingExpense = null
                activeSharedSms = null
                sheetInitialType = TransactionType.INCOME
                sheetInitialPayment = null
                showAddEditSheet = true
                onActionConsumed()
            }
            IncomingAction.EditPresets -> {
                currentTab = MainDestination.OVERVIEW
                openPresetsDialog = true
                onActionConsumed()
            }
            null -> Unit
        }
    }

    // One-shot modern toast & Undo events
    LaunchedEffect(expenseViewModel) {
        expenseViewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.ShowUndoDelete -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Deleted \"${event.deleted.title}\"",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        expenseViewModel.undoDelete(event.deleted)
                    }
                }
                is UiEvent.ShowUndoAdd -> {
                    val amt = InrFormatter.formatPaise(event.added.amountPaise)
                    val result = snackbarHostState.showSnackbar(
                        message = "Logged ${event.added.title} • $amt (${event.added.paymentMethod.label})",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        expenseViewModel.undoQuickAdd(event.added)
                    }
                }
            }
        }
    }

    LaunchedEffect(settingsViewModel) {
        settingsViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Zero-permission Storage Access Framework CSV Export
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val csv = expenseViewModel.generateCsvContent()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open destination file.")
                }
            }.onSuccess {
                expenseViewModel.notifyMessage("Exported CSV successfully")
            }.onFailure { err ->
                expenseViewModel.notifyMessage("CSV export failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }

    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 600
    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val railItemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!isExpandedScreen) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        MainDestination.entries.forEach { dest ->
                            val isSelected = currentTab == dest
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.icon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = navItemColors
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = currentTab != MainDestination.SETTINGS && snackbarHostState.currentSnackbarData == null,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                FloatingActionButton(
                    onClick = {
                        editingExpense = null
                        activeSharedSms = null
                        sheetInitialType = TransactionType.EXPENSE
                        sheetInitialPayment = null
                        showAddEditSheet = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add expense"
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxSize()
            ) {
                if (isExpandedScreen) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        MainDestination.entries.forEach { dest ->
                            val isSelected = currentTab == dest
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.icon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = railItemColors
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        MainDestination.OVERVIEW -> OverviewScreen(
                            state = overviewState,
                            quickPresets = preferences.quickPresets,
                            hideBalances = preferences.hideBalances,
                            showPresetsDialogRequest = openPresetsDialog,
                            onPresetsDialogRequestConsumed = { openPresetsDialog = false },
                            onPreviousMonth = expenseViewModel::previousMonth,
                            onNextMonth = expenseViewModel::nextMonth,
                            onToggleHideBalances = settingsViewModel::toggleHideBalances,
                            onCycleTheme = settingsViewModel::cycleThemeQuick,
                            onAddExpenseClick = {
                                editingExpense = null
                                activeSharedSms = null
                                sheetInitialType = TransactionType.EXPENSE
                                sheetInitialPayment = null
                                showAddEditSheet = true
                            },
                            onQuickPresetClick = expenseViewModel::quickAddPreset,
                            onAddQuickPreset = settingsViewModel::addQuickPreset,
                            onRemoveQuickPreset = settingsViewModel::removeQuickPreset,
                            onViewReceived = {
                                expenseViewModel.selectTypeFilter(TransactionType.INCOME)
                                currentTab = MainDestination.HISTORY
                            },
                            onTryDemoMode = expenseViewModel::loadDemoData,
                            onExpenseClick = { expense ->
                                editingExpense = expense
                                activeSharedSms = null
                                sheetInitialType = expense.type
                                sheetInitialPayment = expense.paymentMethod
                                showAddEditSheet = true
                            },
                            onViewAllHistory = {
                                expenseViewModel.selectTypeFilter(null)
                                currentTab = MainDestination.HISTORY
                            },
                            onManageBudgets = { currentTab = MainDestination.SETTINGS }
                        )

                        MainDestination.HISTORY -> HistoryScreen(
                            state = historyState,
                            searchQuery = searchQuery,
                            hideBalances = preferences.hideBalances,
                            onToggleHideBalances = settingsViewModel::toggleHideBalances,
                            onCycleTheme = settingsViewModel::cycleThemeQuick,
                            onSearchChange = expenseViewModel::updateSearchQuery,
                            onTypeSelect = expenseViewModel::selectTypeFilter,
                            onCategorySelect = expenseViewModel::selectCategoryFilter,
                            onSortSelect = expenseViewModel::setSortOrder,
                            onClearFilters = expenseViewModel::clearHistoryFilters,
                            onExpenseClick = { expense ->
                                editingExpense = expense
                                activeSharedSms = null
                                sheetInitialType = expense.type
                                sheetInitialPayment = expense.paymentMethod
                                showAddEditSheet = true
                            }
                        )

                        MainDestination.SETTINGS -> SettingsScreen(
                            budgets = budgets,
                            preferences = preferences,
                            emailUiState = emailUiState,
                            biometricAvailability = biometricAvailability,
                            onSaveBudget = expenseViewModel::saveBudget,
                            onCycleStartDayChange = settingsViewModel::setCycleStartDay,
                            onSaveEmailConfig = settingsViewModel::saveEmailConfig,
                            onToggleEmailSync = settingsViewModel::setEmailSyncEnabled,
                            onSyncEmailNow = { settingsViewModel.syncEmailNow(forceFullLookback = true) },
                            onDisconnectEmail = settingsViewModel::disconnectEmail,
                            onThemeModeChange = settingsViewModel::setThemeMode,
                            onBiometricToggle = { enabled ->
                                settingsViewModel.setBiometricLockEnabled(enabled)
                                onBiometricPreferenceChanged(enabled)
                            },
                            onGracePeriodChange = settingsViewModel::setLockGraceSeconds,
                            onHideBalancesChange = settingsViewModel::setHideBalances,
                            onExportCsvClick = {
                                val defaultName = "clearrupee-expenses-${InrFormatter.currentMonthKey()}.csv"
                                createCsvLauncher.launch(defaultName)
                            },
                            onClearAllData = expenseViewModel::clearAllData
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            ) { data ->
                ModernToastSnackbar(data = data)
            }
        }
    }

    if (showAddEditSheet) {
        AddEditExpenseSheet(
            existingExpense = editingExpense,
            initialSharedSms = activeSharedSms,
            initialType = sheetInitialType,
            initialPaymentMethod = sheetInitialPayment,
            onParseSms = expenseViewModel::parsePaymentSms,
            onDismiss = {
                showAddEditSheet = false
                editingExpense = null
                activeSharedSms = null
                sheetInitialType = TransactionType.EXPENSE
                sheetInitialPayment = null
            },
            onSave = expenseViewModel::saveExpense,
            onDelete = if (editingExpense != null) expenseViewModel::deleteExpense else null
        )
    }
}

@Composable
private fun ModernToastSnackbar(data: SnackbarData) {
    val msg = data.visuals.message
    val lower = msg.lowercase()
    val isDelete = lower.startsWith("deleted") || lower.contains("removed")
    val isError = lower.contains("failed") || lower.contains("error") || lower.contains("timed out")
    val isSync = lower.contains("sync") || lower.contains("imported") || lower.contains("up to date")

    val accent = when {
        isError -> Color(0xFFF87171)
        isDelete -> Color(0xFFFBBF24)
        else -> Color(0xFF34D399)
    }
    val icon = when {
        isError -> Icons.Outlined.ErrorOutline
        isDelete -> Icons.Outlined.DeleteOutline
        isSync -> Icons.Outlined.Sync
        else -> Icons.Outlined.CheckCircle
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A),
        contentColor = Color(0xFFF8FAFC),
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color(0xFF1E293B)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color(0xFFF8FAFC),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            data.visuals.actionLabel?.let { label ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF34D399).copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { data.performAction() }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF34D399),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}
