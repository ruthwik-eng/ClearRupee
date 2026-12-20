package com.clearrupee.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearrupee.app.domain.model.BudgetHealth
import com.clearrupee.app.domain.model.BudgetStatus
import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.model.QuickPreset
import com.clearrupee.app.domain.util.InrFormatter
import com.clearrupee.app.ui.components.BudgetSnapshotCard
import com.clearrupee.app.ui.components.DonutChartCard
import com.clearrupee.app.ui.components.ExpenseRowItem
import com.clearrupee.app.ui.components.categoryIcon
import com.clearrupee.app.ui.state.OverviewUiState
import com.clearrupee.app.ui.theme.LocalClearRupeeColors
import com.clearrupee.app.ui.theme.categoryAccentColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewScreen(
    state: OverviewUiState,
    quickPresets: List<QuickPreset>,
    hideBalances: Boolean,
    showPresetsDialogRequest: Boolean = false,
    onPresetsDialogRequestConsumed: () -> Unit = {},
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleHideBalances: () -> Unit,
    onCycleTheme: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onQuickPresetClick: (QuickPreset) -> Unit,
    onAddQuickPreset: (title: String, amountPaise: Long, category: ExpenseCategory, paymentMethod: PaymentMethod) -> Unit,
    onRemoveQuickPreset: (id: String) -> Unit,
    onViewReceived: () -> Unit,
    onTryDemoMode: () -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onViewAllHistory: () -> Unit,
    onManageBudgets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalClearRupeeColors.current
    val isDark = extended.isDark
    var showPresetsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(showPresetsDialogRequest) {
        if (showPresetsDialogRequest) {
            showPresetsDialog = true
            onPresetsDialogRequestConsumed()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Clean Top Row: < Month YYYY >   Eye  Theme
        item(key = "top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onPreviousMonth, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = "Previous month",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = state.monthLabel,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    IconButton(onClick = onNextMonth, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Next month",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleHideBalances) {
                        Icon(
                            imageVector = if (hideBalances) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (hideBalances) "Show balances" else "Hide balances",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onCycleTheme) {
                        Icon(
                            imageVector = if (isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                            contentDescription = "Switch theme",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (!state.hasAnyExpensesEver) {
            item(key = "empty_welcome") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = "Your private rupee ledger is ready",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Add your first expense, tap a quick cash preset below, or connect FamApp Gmail sync in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onAddExpenseClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("Add First Expense")
                        }
                        OutlinedButton(
                            onClick = onTryDemoMode,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Load Sample Data")
                        }
                    }
                }
            }

            item(key = "quick_cash_empty") {
                QuickPresetsRow(
                    presets = quickPresets,
                    hideBalances = hideBalances,
                    onPresetClick = onQuickPresetClick,
                    onManageClick = { showPresetsDialog = true }
                )
            }
        } else {
            // Hero "Spent this month" Card with Received & Net Cashflow pills
            item(key = "hero_summary") {
                HeroSpentCard(
                    totalSpentPaise = state.totalSpentPaise,
                    totalReceivedPaise = state.totalReceivedPaise,
                    netCashflowPaise = state.netCashflowPaise,
                    overallBudget = state.overallBudget,
                    hideBalances = hideBalances,
                    onViewReceived = onViewReceived,
                    onManageBudgets = onManageBudgets
                )
            }

            // One-Tap Quick Cash Presets Strip
            item(key = "quick_cash_presets") {
                QuickPresetsRow(
                    presets = quickPresets,
                    hideBalances = hideBalances,
                    onPresetClick = onQuickPresetClick,
                    onManageClick = { showPresetsDialog = true }
                )
            }

            // Interactive Donut Chart Card
            item(key = "donut_chart") {
                DonutChartCard(
                    monthKey = state.monthKey,
                    totalSpentPaise = state.totalSpentPaise,
                    transactionCount = state.transactionCount,
                    slices = state.slices,
                    hideBalances = hideBalances
                )
            }

            // Category Budgets Card
            item(key = "budget_snapshot") {
                BudgetSnapshotCard(
                    categoryBudgets = state.categoryBudgets,
                    hideBalances = hideBalances,
                    onManageBudgets = onManageBudgets
                )
            }

            // Recent Activity Header
            item(key = "recent_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Activity",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onViewAllHistory) {
                        Text(
                            text = "See all (${state.transactionCount})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (state.recentExpenses.isEmpty()) {
                item(key = "empty_month") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No transactions recorded in ${state.monthLabel}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(
                    items = state.recentExpenses,
                    key = { "recent_${it.id}" },
                    contentType = { "expense_row" }
                ) { expense ->
                    ExpenseRowItem(
                        expense = expense,
                        hideBalances = hideBalances,
                        onClick = { onExpenseClick(expense) }
                    )
                }
            }
        }
    }

    if (showPresetsDialog) {
        ManageQuickPresetsDialog(
            presets = quickPresets,
            onAdd = onAddQuickPreset,
            onRemove = onRemoveQuickPreset,
            onDismiss = { showPresetsDialog = false }
        )
    }
}

@Composable
private fun QuickPresetsRow(
    presets: List<QuickPreset>,
    hideBalances: Boolean,
    onPresetClick: (QuickPreset) -> Unit,
    onManageClick: () -> Unit
) {
    val isDark = LocalClearRupeeColors.current.isDark
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Quick Cash",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Edit presets",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onManageClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { preset ->
                val accent = categoryAccentColor(preset.category, isDark)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPresetClick(preset) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = if (isDark) 0.18f else 0.13f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = categoryIcon(preset.category),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = InrFormatter.formatPaise(preset.amountPaise, masked = hideBalances),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onManageClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add preset",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "New",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSpentCard(
    totalSpentPaise: Long,
    totalReceivedPaise: Long,
    netCashflowPaise: Long,
    overallBudget: BudgetStatus?,
    hideBalances: Boolean,
    onViewReceived: () -> Unit,
    onManageBudgets: () -> Unit
) {
    val extended = LocalClearRupeeColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surface,
            extended.heroTint,
            MaterialTheme.colorScheme.surface
        )
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(20.dp)
        ) {
            Text(
                text = "Spent this month",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = InrFormatter.formatPaise(totalSpentPaise, masked = hideBalances),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (overallBudget != null) {
                val barColor = when (overallBudget.health) {
                    BudgetHealth.HEALTHY -> MaterialTheme.colorScheme.primary
                    BudgetHealth.WARNING -> extended.warning
                    BudgetHealth.OVER_BUDGET -> MaterialTheme.colorScheme.error
                }
                val progress by animateFloatAsState(
                    targetValue = overallBudget.utilizationRatio.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 400),
                    label = "heroBudgetProgress"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Monthly Budget",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${InrFormatter.formatPaise(overallBudget.spentPaise, masked = hideBalances)} / ${InrFormatter.formatPaise(overallBudget.limitPaise, masked = hideBalances)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(barColor)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                val remainingText = if (overallBudget.remainingPaise >= 0L) {
                    "${InrFormatter.formatPaise(overallBudget.remainingPaise, masked = hideBalances)} remaining"
                } else {
                    "${InrFormatter.formatPaise(-overallBudget.remainingPaise, masked = hideBalances)} over budget"
                }
                Text(
                    text = remainingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overallBudget.health == BudgetHealth.OVER_BUDGET) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "No overall monthly cap set",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onManageBudgets,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(text = "Set Cap", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Cashflow Strip: Received Money & Net (tapping Received opens History → Received)
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onViewReceived)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SouthWest,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = "Received",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val recText = InrFormatter.formatPaise(totalReceivedPaise, masked = hideBalances)
                            Text(
                                text = if (totalReceivedPaise > 0L && !hideBalances) "+$recText" else recText,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = "Net cashflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val netFormatted = InrFormatter.formatPaise(netCashflowPaise, masked = hideBalances)
                        Text(
                            text = if (netCashflowPaise > 0L && !hideBalances) "+$netFormatted" else netFormatted,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = when {
                                hideBalances -> MaterialTheme.colorScheme.onSurface
                                netCashflowPaise >= 0L -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageQuickPresetsDialog(
    presets: List<QuickPreset>,
    onAdd: (title: String, amountPaise: Long, category: ExpenseCategory, paymentMethod: PaymentMethod) -> Unit,
    onRemove: (id: String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalClearRupeeColors.current.isDark
    var titleInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ExpenseCategory.FOOD) }
    var selectedPayment by remember { mutableStateOf(PaymentMethod.CASH) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Quick Cash Presets")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (presets.isNotEmpty()) {
                    presets.forEach { preset ->
                        val accent = categoryAccentColor(preset.category, isDark)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = categoryIcon(preset.category),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${preset.title} · ${InrFormatter.formatPaise(preset.amountPaise)}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            IconButton(onClick = { onRemove(preset.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove preset",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }

                Text(
                    text = "Add new preset (first 4 appear on widget)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it; error = null },
                    label = { Text("Label (e.g., Tea, Bus)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it; error = null },
                    label = { Text("Amount (₹)") },
                    prefix = { Text("₹ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ExpenseCategory.FOOD,
                        ExpenseCategory.TRANSPORT,
                        ExpenseCategory.GROCERIES,
                        ExpenseCategory.OTHER
                    ).forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.CASH, PaymentMethod.UPI).forEach { method ->
                        FilterChip(
                            selected = selectedPayment == method,
                            onClick = { selectedPayment = method },
                            label = { Text(method.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                error?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = {
                        val paise = InrFormatter.parseRupeesToPaise(amountInput)
                        if (titleInput.isBlank() || paise == null) {
                            error = "Enter a label and valid ₹ amount."
                            return@Button
                        }
                        onAdd(titleInput.trim(), paise, selectedCategory, selectedPayment)
                        titleInput = ""
                        amountInput = ""
                        error = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Add Preset")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
