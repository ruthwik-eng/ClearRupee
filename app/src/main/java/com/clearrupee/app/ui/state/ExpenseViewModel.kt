package com.clearrupee.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clearrupee.app.data.export.CsvExporter
import com.clearrupee.app.data.repository.BudgetRepository
import com.clearrupee.app.data.repository.ExpenseRepository
import com.clearrupee.app.domain.model.BudgetKeys
import com.clearrupee.app.domain.model.BudgetStatus
import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSortOrder
import com.clearrupee.app.domain.model.QuickPreset
import com.clearrupee.app.domain.model.TransactionType
import com.clearrupee.app.domain.parser.ParseResult
import com.clearrupee.app.domain.parser.PaymentMessageParser
import com.clearrupee.app.domain.util.BillingCycle
import com.clearrupee.app.domain.util.InrFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CategorySlice(
    val category: ExpenseCategory,
    val totalPaise: Long,
    val count: Int,
    val shareFraction: Float
)

data class ExpenseDayGroup(
    val dateHeader: String,
    val daySpentPaise: Long,
    val dayReceivedPaise: Long,
    val items: List<Expense>
)

data class OverviewUiState(
    val monthKey: String = InrFormatter.currentMonthKey(),
    val monthLabel: String = InrFormatter.formatMonthDisplay(InrFormatter.currentMonthKey()),
    val cycleStartDay: Int = 1,
    val totalSpentPaise: Long = 0L,
    val totalReceivedPaise: Long = 0L,
    val netCashflowPaise: Long = 0L,
    val transactionCount: Int = 0,
    val slices: List<CategorySlice> = emptyList(),
    val overallBudget: BudgetStatus? = null,
    val categoryBudgets: List<BudgetStatus> = emptyList(),
    val recentExpenses: List<Expense> = emptyList(),
    val hasAnyExpensesEver: Boolean = false
)

data class HistoryUiState(
    val selectedType: TransactionType? = null,
    val selectedCategory: ExpenseCategory? = null,
    val sortOrder: ExpenseSortOrder = ExpenseSortOrder.NEWEST,
    val groups: List<ExpenseDayGroup> = emptyList(),
    val totalMatchingCount: Int = 0,
    val totalMatchingSpentPaise: Long = 0L,
    val totalMatchingReceivedPaise: Long = 0L,
    val hasAnyExpensesEver: Boolean = false
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class ShowUndoDelete(val deleted: Expense) : UiEvent
    data class ShowUndoAdd(val added: Expense) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseViewModel(
    private val expenseRepository: ExpenseRepository,
    private val budgetRepository: BudgetRepository,
    private val smsParser: PaymentMessageParser,
    cycleStartDayFlow: Flow<Int> = flowOf(1),
    private val onLedgerChanged: () -> Unit = {}
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(InrFormatter.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _cycleStartDay = MutableStateFlow(1)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTypeFilter = MutableStateFlow<TransactionType?>(null)
    private val _selectedCategoryFilter = MutableStateFlow<ExpenseCategory?>(null)
    private val _sortOrder = MutableStateFlow(ExpenseSortOrder.NEWEST)

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val allExpensesFlow = expenseRepository.observeAllExpenses()

    private val monthBudgetsFlow = _selectedMonthKey.flatMapLatest { monthKey ->
        budgetRepository.observeResolvedBudgets(monthKey)
    }

    val resolvedBudgets: StateFlow<Map<String, Long>> = monthBudgetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    init {
        viewModelScope.launch {
            cycleStartDayFlow
                .distinctUntilChanged()
                .collect { rawDay ->
                    val safeDay = BillingCycle.normalizeStartDay(rawDay)
                    val changed = safeDay != _cycleStartDay.value
                    _cycleStartDay.value = safeDay
                    if (changed) {
                        _selectedMonthKey.value = BillingCycle.currentCycleKey(safeDay)
                    }
                }
        }
    }

    val overviewState: StateFlow<OverviewUiState> = combine(
        _selectedMonthKey,
        _cycleStartDay,
        allExpensesFlow,
        monthBudgetsFlow
    ) { cycleKey, startDay, allExpenses, budgets ->
        val range = BillingCycle.rangeForKey(cycleKey, startDay)
        val cycleAll = allExpenses.filter {
            it.occurredAtMillis >= range.startMillis && it.occurredAtMillis < range.endExclusiveMillis
        }
        val cycleSpent = cycleAll.filter { it.type == TransactionType.EXPENSE }
        val cycleIncome = cycleAll.filter { it.type == TransactionType.INCOME }
        val totalSpentPaise = cycleSpent.sumOf { it.amountPaise }
        val totalReceivedPaise = cycleIncome.sumOf { it.amountPaise }
        val byCategory = cycleSpent.groupBy { it.category }

        val slices = byCategory.entries
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountPaise }
                CategorySlice(
                    category = cat,
                    totalPaise = sum,
                    count = list.size,
                    shareFraction = if (totalSpentPaise > 0L) sum.toFloat() / totalSpentPaise.toFloat() else 0f
                )
            }
            .sortedByDescending { it.totalPaise }

        val overallLimit = budgets[BudgetKeys.OVERALL] ?: 0L
        val overallBudget = if (overallLimit > 0L) {
            BudgetStatus(
                categoryKey = BudgetKeys.OVERALL,
                label = "Monthly Budget",
                spentPaise = totalSpentPaise,
                limitPaise = overallLimit
            )
        } else null

        val categoryBudgets = ExpenseCategory.entries.mapNotNull { cat ->
            val limit = budgets[cat.name] ?: 0L
            if (limit <= 0L) return@mapNotNull null
            val spent = byCategory[cat]?.sumOf { it.amountPaise } ?: 0L
            BudgetStatus(
                categoryKey = cat.name,
                label = cat.label,
                spentPaise = spent,
                limitPaise = limit,
                category = cat
            )
        }.sortedByDescending { it.utilizationRatio }

        OverviewUiState(
            monthKey = cycleKey,
            monthLabel = range.label,
            cycleStartDay = startDay,
            totalSpentPaise = totalSpentPaise,
            totalReceivedPaise = totalReceivedPaise,
            netCashflowPaise = totalReceivedPaise - totalSpentPaise,
            transactionCount = cycleAll.size,
            slices = slices,
            overallBudget = overallBudget,
            categoryBudgets = categoryBudgets,
            recentExpenses = cycleAll.take(5),
            hasAnyExpensesEver = allExpenses.isNotEmpty()
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState())

    val historyState: StateFlow<HistoryUiState> = combine(
        allExpensesFlow,
        _searchQuery,
        _selectedTypeFilter,
        _selectedCategoryFilter,
        _sortOrder
    ) { allExpenses, query, typeFilter, categoryFilter, sortOrder ->
        val trimmed = query.trim()
        val effectiveCategory = if (typeFilter == TransactionType.INCOME) null else categoryFilter
        val filtered = allExpenses.filter { expense ->
            val matchesType = typeFilter == null || expense.type == typeFilter
            val matchesCategory = effectiveCategory == null || (
                expense.type == TransactionType.EXPENSE && expense.category == effectiveCategory
                )
            val matchesQuery = if (trimmed.isEmpty()) {
                true
            } else {
                val formattedAmount = InrFormatter.formatPaise(expense.amountPaise)
                val plainAmount = InrFormatter.formatPaisePlainDecimal(expense.amountPaise)
                expense.title.contains(trimmed, ignoreCase = true) ||
                    expense.merchant.contains(trimmed, ignoreCase = true) ||
                    expense.note.contains(trimmed, ignoreCase = true) ||
                    expense.category.label.contains(trimmed, ignoreCase = true) ||
                    expense.paymentMethod.label.contains(trimmed, ignoreCase = true) ||
                    expense.type.label.contains(trimmed, ignoreCase = true) ||
                    formattedAmount.contains(trimmed, ignoreCase = true) ||
                    plainAmount.contains(trimmed, ignoreCase = true)
            }
            matchesType && matchesCategory && matchesQuery
        }

        val sorted = when (sortOrder) {
            ExpenseSortOrder.NEWEST -> filtered.sortedByDescending { it.occurredAtMillis }
            ExpenseSortOrder.HIGHEST -> filtered.sortedByDescending { it.amountPaise }
            ExpenseSortOrder.LOWEST -> filtered.sortedBy { it.amountPaise }
        }

        val groups = if (sortOrder == ExpenseSortOrder.NEWEST) {
            sorted
                .groupBy { InrFormatter.localDateFromMillis(it.occurredAtMillis) }
                .entries
                .sortedByDescending { it.key }
                .map { (_, items) ->
                    ExpenseDayGroup(
                        dateHeader = InrFormatter.formatDateHeader(items.first().occurredAtMillis),
                        daySpentPaise = items.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise },
                        dayReceivedPaise = items.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise },
                        items = items
                    )
                }
        } else {
            if (sorted.isEmpty()) emptyList() else listOf(
                ExpenseDayGroup(
                    dateHeader = "Sorted by ${sortOrder.label}",
                    daySpentPaise = sorted.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise },
                    dayReceivedPaise = sorted.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise },
                    items = sorted
                )
            )
        }

        HistoryUiState(
            selectedType = typeFilter,
            selectedCategory = effectiveCategory,
            sortOrder = sortOrder,
            groups = groups,
            totalMatchingCount = sorted.size,
            totalMatchingSpentPaise = sorted.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise },
            totalMatchingReceivedPaise = sorted.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise },
            hasAnyExpensesEver = allExpenses.isNotEmpty()
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun previousMonth() {
        _selectedMonthKey.value = InrFormatter.shiftMonthKey(_selectedMonthKey.value, -1)
    }

    fun nextMonth() {
        _selectedMonthKey.value = InrFormatter.shiftMonthKey(_selectedMonthKey.value, 1)
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTypeFilter(type: TransactionType?) {
        _selectedTypeFilter.value = type
        if (type == TransactionType.INCOME) {
            _selectedCategoryFilter.value = null
        }
    }

    fun selectCategoryFilter(category: ExpenseCategory?) {
        _selectedCategoryFilter.value = category
    }

    fun setSortOrder(order: ExpenseSortOrder) {
        _sortOrder.value = order
    }

    fun clearHistoryFilters() {
        _searchQuery.value = ""
        _selectedTypeFilter.value = null
        _selectedCategoryFilter.value = null
        _sortOrder.value = ExpenseSortOrder.NEWEST
    }

    fun parsePaymentSms(rawText: String): ParseResult = smsParser.parse(rawText)

    fun saveExpense(expense: Expense) {
        viewModelScope.launch {
            val isEdit = expense.id != 0L
            expenseRepository.upsertExpense(expense)
            _selectedMonthKey.value = BillingCycle.cycleKeyForMillis(
                expense.occurredAtMillis,
                _cycleStartDay.value
            )
            onLedgerChanged()
            _events.emit(
                UiEvent.ShowMessage(if (isEdit) "Updated \"${expense.title}\"" else "Saved \"${expense.title}\"")
            )
        }
    }

    fun quickAddPreset(preset: QuickPreset) {
        viewModelScope.launch {
            val draft = preset.toExpense()
            val id = expenseRepository.upsertExpense(draft)
            val saved = draft.copy(id = id)
            _selectedMonthKey.value = BillingCycle.cycleKeyForMillis(
                saved.occurredAtMillis,
                _cycleStartDay.value
            )
            onLedgerChanged()
            _events.emit(UiEvent.ShowUndoAdd(saved))
        }
    }

    fun undoQuickAdd(added: Expense) {
        viewModelScope.launch {
            expenseRepository.deleteExpense(added)
            onLedgerChanged()
            _events.emit(UiEvent.ShowMessage("Undid \"${added.title}\""))
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            expenseRepository.deleteExpense(expense)
            onLedgerChanged()
            _events.emit(UiEvent.ShowUndoDelete(expense))
        }
    }

    fun undoDelete(expense: Expense) {
        viewModelScope.launch {
            expenseRepository.upsertExpense(expense.copy(id = 0L))
            onLedgerChanged()
            _events.emit(UiEvent.ShowMessage("Restored \"${expense.title}\""))
        }
    }

    fun saveBudget(categoryKey: String, limitPaise: Long) {
        viewModelScope.launch {
            budgetRepository.setBudget(_selectedMonthKey.value, categoryKey, limitPaise)
            _events.emit(UiEvent.ShowMessage("Budget updated"))
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            val targetMonth = InrFormatter.currentMonthKey()
            expenseRepository.seedDemoData(targetMonth)
            _selectedMonthKey.value = BillingCycle.currentCycleKey(_cycleStartDay.value)
            onLedgerChanged()
            _events.emit(UiEvent.ShowMessage("Loaded sample INR transactions & budgets"))
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            expenseRepository.clearAllData()
            onLedgerChanged()
            _events.emit(UiEvent.ShowMessage("All local expenses and budgets cleared"))
        }
    }

    suspend fun generateCsvContent(): String = withContext(Dispatchers.IO) {
        val expenses = expenseRepository.getAllExpensesOnce()
        CsvExporter.exportToCsv(expenses)
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch { _events.emit(UiEvent.ShowMessage(message)) }
    }

    class Factory(
        private val expenseRepository: ExpenseRepository,
        private val budgetRepository: BudgetRepository,
        private val smsParser: PaymentMessageParser,
        private val cycleStartDayFlow: Flow<Int> = flowOf(1),
        private val onLedgerChanged: () -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ExpenseViewModel(
                expenseRepository = expenseRepository,
                budgetRepository = budgetRepository,
                smsParser = smsParser,
                cycleStartDayFlow = cycleStartDayFlow,
                onLedgerChanged = onLedgerChanged
            ) as T
    }
}
