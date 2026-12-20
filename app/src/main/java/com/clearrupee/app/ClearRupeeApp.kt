package com.clearrupee.app

import android.app.Application
import com.clearrupee.app.data.email.EmailCredentialStore
import com.clearrupee.app.data.email.EmailSyncRunner
import com.clearrupee.app.data.local.ClearRupeeDatabase
import com.clearrupee.app.data.preferences.PreferencesRepository
import com.clearrupee.app.data.repository.BudgetRepository
import com.clearrupee.app.data.repository.ExpenseRepository
import com.clearrupee.app.data.repository.RoomBudgetRepository
import com.clearrupee.app.data.repository.RoomExpenseRepository
import com.clearrupee.app.domain.parser.LocalIndianSmsParser
import com.clearrupee.app.domain.parser.PaymentMessageParser
import com.clearrupee.app.widget.ClearRupeeWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ClearRupeeApp : Application() {

    lateinit var database: ClearRupeeDatabase
        private set

    lateinit var expenseRepository: ExpenseRepository
        private set

    lateinit var budgetRepository: BudgetRepository
        private set

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var emailCredentialStore: EmailCredentialStore
        private set

    lateinit var emailSyncRunner: EmailSyncRunner
        private set

    lateinit var smsParser: PaymentMessageParser
        private set

    override fun onCreate() {
        super.onCreate()
        database = ClearRupeeDatabase.getInstance(this)
        expenseRepository = RoomExpenseRepository(database)
        budgetRepository = RoomBudgetRepository(database.budgetDao())
        preferencesRepository = PreferencesRepository(this)
        emailCredentialStore = EmailCredentialStore(this)
        emailSyncRunner = EmailSyncRunner(
            credentialStore = emailCredentialStore,
            preferencesRepository = preferencesRepository,
            expenseRepository = expenseRepository,
            onDataImported = { ClearRupeeWidgetProvider.refreshAll(this) }
        )
        smsParser = LocalIndianSmsParser()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                expenseRepository.cleanImportedMerchantTimestamps()
                ClearRupeeWidgetProvider.refreshAll(this@ClearRupeeApp)
            }
        }
    }
}
