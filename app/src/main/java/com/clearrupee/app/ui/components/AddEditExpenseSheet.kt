package com.clearrupee.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.model.TransactionType
import com.clearrupee.app.domain.parser.ParseResult
import com.clearrupee.app.domain.util.InrFormatter
import com.clearrupee.app.ui.theme.LocalClearRupeeColors
import com.clearrupee.app.ui.theme.categoryAccentColor

private val INCOME_SUGGESTIONS = listOf("Allowance", "Refund", "Gift", "Salary", "Cashback", "Other")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseSheet(
    existingExpense: Expense?,
    initialSharedSms: String?,
    initialType: TransactionType = TransactionType.EXPENSE,
    initialPaymentMethod: PaymentMethod? = null,
    onParseSms: (String) -> ParseResult,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit,
    onDelete: ((Expense) -> Unit)? = null
) {
    val extended = LocalClearRupeeColors.current
    val isDark = extended.isDark
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEdit = existingExpense != null

    var transactionType by remember(existingExpense, initialType) {
        mutableStateOf(existingExpense?.type ?: initialType)
    }
    var amountText by remember(existingExpense) {
        mutableStateOf(
            existingExpense?.let { InrFormatter.formatPaisePlainDecimal(it.amountPaise).removeSuffix(".00") } ?: ""
        )
    }
    var title by remember(existingExpense) { mutableStateOf(existingExpense?.title ?: "") }
    var merchant by remember(existingExpense) { mutableStateOf(existingExpense?.merchant ?: "") }
    var category by remember(existingExpense) { mutableStateOf(existingExpense?.category ?: ExpenseCategory.FOOD) }
    var paymentMethod by remember(existingExpense, initialPaymentMethod) {
        mutableStateOf(existingExpense?.paymentMethod ?: initialPaymentMethod ?: PaymentMethod.UPI)
    }
    var note by remember(existingExpense) { mutableStateOf(existingExpense?.note ?: "") }
    var occurredAtMillis by remember(existingExpense) {
        mutableLongStateOf(existingExpense?.occurredAtMillis ?: System.currentTimeMillis())
    }
    var source by remember(existingExpense) {
        mutableStateOf(
            existingExpense?.source
                ?: if (!initialSharedSms.isNullOrBlank()) ExpenseSource.SHARE_INTENT else ExpenseSource.MANUAL
        )
    }

    var smsBarExpanded by remember { mutableStateOf(!initialSharedSms.isNullOrBlank()) }
    var smsInput by remember { mutableStateOf(initialSharedSms ?: "") }
    var smsStatusMessage by remember { mutableStateOf<String?>(null) }
    var smsParsedLocally by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline
    )

    fun applySmsParse(raw: String, fromShare: Boolean) {
        when (val result = onParseSms(raw)) {
            is ParseResult.Success -> {
                val d = result.draft
                transactionType = TransactionType.EXPENSE
                amountText = InrFormatter.formatPaisePlainDecimal(d.amountPaise).removeSuffix(".00")
                title = d.title
                merchant = d.merchant
                category = d.category
                paymentMethod = d.paymentMethod
                source = if (fromShare) ExpenseSource.SHARE_INTENT else ExpenseSource.SMS_PASTE
                smsParsedLocally = true
                smsStatusMessage = "Parsed locally · Review or edit any field below"
                validationError = null
            }
            is ParseResult.Failure -> {
                smsParsedLocally = false
                smsStatusMessage = result.reason
            }
        }
    }

    LaunchedEffect(initialSharedSms) {
        if (!initialSharedSms.isNullOrBlank() && !isEdit) {
            applySmsParse(initialSharedSms, fromShare = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val heading = when {
                    isEdit && transactionType == TransactionType.INCOME -> "Edit Received"
                    isEdit -> "Edit Expense"
                    transactionType == TransactionType.INCOME -> "Add Received"
                    else -> "Add Expense"
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!isEdit && transactionType == TransactionType.EXPENSE) {
                    TextButton(onClick = { smsBarExpanded = !smsBarExpanded }) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Paste SMS")
                        Icon(
                            imageVector = if (smsBarExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Expense | Received segmented toggle
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    listOf(
                        TransactionType.EXPENSE to "Expense",
                        TransactionType.INCOME to "Received"
                    ).forEachIndexed { idx, (type, label) ->
                        val selected = transactionType == type
                        if (idx > 0) {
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
                                .background(if (selected) extended.segmentedActive else Color.Transparent)
                                .clickable {
                                    transactionType = type
                                    if (type == TransactionType.INCOME) smsBarExpanded = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) {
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

            // Collapsible Smart SMS Paste Bar
            AnimatedVisibility(visible = smsBarExpanded && !isEdit && transactionType == TransactionType.EXPENSE) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "On-Device Payment Parser",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        OutlinedTextField(
                            value = smsInput,
                            onValueChange = { smsInput = it },
                            placeholder = { Text("e.g., Rs. 285.50 debited via UPI to Swiggy on 19-Dec...") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (smsParsedLocally) "Parsed locally" else "HDFC, ICICI, SBI, Axis, UPI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (smsParsedLocally) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { applySmsParse(smsInput, fromShare = false) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Parse")
                            }
                        }

                        smsStatusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (smsParsedLocally) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Amount (INR)
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; validationError = null },
                label = { Text("Amount (INR)") },
                prefix = {
                    Text(
                        text = if (transactionType == TransactionType.INCOME) "+₹ " else "₹ ",
                        fontWeight = FontWeight.SemiBold,
                        color = if (transactionType == TransactionType.INCOME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                },
                placeholder = { Text("20 or 1,250.50") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Item Name / Source label
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; validationError = null },
                label = {
                    Text(if (transactionType == TransactionType.INCOME) "Source / Reason" else "Item / Expense name")
                },
                placeholder = {
                    Text(if (transactionType == TransactionType.INCOME) "e.g., Allowance, Refund" else "e.g., Masala Chai, Metro")
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Quick source chips for Received mode
            if (transactionType == TransactionType.INCOME) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    INCOME_SUGGESTIONS.forEach { suggestion ->
                        val isSelected = title.equals(suggestion, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { title = suggestion; validationError = null },
                            label = { Text(suggestion) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = MaterialTheme.colorScheme.outline,
                                selectedBorderColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }

            // Merchant/From + Compact Date Pill Side-by-Side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = {
                        Text(if (transactionType == TransactionType.INCOME) "From (optional)" else "Merchant (optional)")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .height(54.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = "Select date",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = InrFormatter.formatShortDate(occurredAtMillis),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Category Chip Grid with Colored Icons (only for Expenses)
            if (transactionType == TransactionType.EXPENSE) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpenseCategory.entries.forEach { cat ->
                            val isSelected = category == cat
                            val accent = categoryAccentColor(cat, isDark)
                            FilterChip(
                                selected = isSelected,
                                onClick = { category = cat },
                                leadingIcon = {
                                    Icon(
                                        imageVector = categoryIcon(cat),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(cat.label) },
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outline,
                                    selectedBorderColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }

            // Payment Method Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Payment method",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        val isSelected = paymentMethod == method
                        FilterChip(
                            selected = isSelected,
                            onClick = { paymentMethod = method },
                            label = { Text(method.label) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = MaterialTheme.colorScheme.outline,
                                selectedBorderColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }

            // Note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            validationError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isEdit && onDelete != null) {
                    val toDelete = existingExpense!!
                    OutlinedButton(
                        onClick = {
                            onDelete(toDelete)
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val paise = InrFormatter.parseRupeesToPaise(amountText)
                        if (paise == null) {
                            validationError = "Enter a valid positive INR amount."
                            return@Button
                        }
                        if (title.isBlank()) {
                            validationError = if (transactionType == TransactionType.INCOME) {
                                "Enter a source (e.g., Allowance, Refund)."
                            } else {
                                "Enter an item name (e.g., Masala Chai)."
                            }
                            return@Button
                        }
                        val expense = Expense(
                            id = existingExpense?.id ?: 0L,
                            title = title.trim(),
                            merchant = merchant.trim(),
                            amountPaise = paise,
                            category = if (transactionType == TransactionType.INCOME) ExpenseCategory.OTHER else category,
                            paymentMethod = paymentMethod,
                            source = source,
                            note = note.trim(),
                            occurredAtMillis = occurredAtMillis,
                            monthKey = InrFormatter.monthKeyFromMillis(occurredAtMillis),
                            updatedAtMillis = System.currentTimeMillis(),
                            externalId = existingExpense?.externalId,
                            type = transactionType
                        )
                        onSave(expense)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    val btnLabel = when {
                        isEdit -> "Save Changes"
                        transactionType == TransactionType.INCOME -> "Save Received"
                        else -> "Save"
                    }
                    Text(
                        text = btnLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { occurredAtMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
