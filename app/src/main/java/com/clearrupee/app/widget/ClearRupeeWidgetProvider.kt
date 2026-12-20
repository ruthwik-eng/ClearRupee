package com.clearrupee.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.clearrupee.app.ClearRupeeApp
import com.clearrupee.app.MainActivity
import com.clearrupee.app.R
import com.clearrupee.app.domain.model.QuickPreset
import com.clearrupee.app.domain.model.TransactionType
import com.clearrupee.app.domain.util.BillingCycle
import com.clearrupee.app.domain.util.InrFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 4x2 home-screen widget displaying monthly Spent / Received totals, a "+ Cash" launcher,
 * and up to 4 one-tap Quick Cash preset buttons that save straight into Room SQLite.
 */
class ClearRupeeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_QUICK_ADD_PRESET) return

        val presetId = intent.getStringExtra(EXTRA_PRESET_ID) ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as ClearRupeeApp
                val presets = app.preferencesRepository.preferencesFlow.first().quickPresets
                val preset = presets.firstOrNull { it.id == presetId } ?: return@launch
                app.expenseRepository.upsertExpense(preset.toExpense())

                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(ComponentName(appContext, ClearRupeeWidgetProvider::class.java))
                updateWidgets(appContext, manager, ids)

                withContext(Dispatchers.Main) {
                    val amt = InrFormatter.formatPaise(preset.amountPaise)
                    Toast.makeText(
                        appContext,
                        "Logged ${preset.title} • $amt (${preset.paymentMethod.label})",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_QUICK_ADD_PRESET = "com.clearrupee.app.action.WIDGET_QUICK_ADD_PRESET"
        private const val EXTRA_PRESET_ID = "extra_preset_id"

        private val PRESET_CONTAINER_IDS = intArrayOf(
            R.id.widget_preset_0,
            R.id.widget_preset_1,
            R.id.widget_preset_2,
            R.id.widget_preset_3
        )
        private val PRESET_TITLE_IDS = intArrayOf(
            R.id.widget_preset_0_title,
            R.id.widget_preset_1_title,
            R.id.widget_preset_2_title,
            R.id.widget_preset_3_title
        )
        private val PRESET_AMOUNT_IDS = intArrayOf(
            R.id.widget_preset_0_amt,
            R.id.widget_preset_1_amt,
            R.id.widget_preset_2_amt,
            R.id.widget_preset_3_amt
        )

        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, ClearRupeeWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    updateWidgets(appContext, manager, ids)
                }
            }
        }

        private suspend fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return
            val app = context as ClearRupeeApp
            val prefs = app.preferencesRepository.preferencesFlow.first()
            val cycleKey = BillingCycle.currentCycleKey(prefs.cycleStartDay)
            val range = BillingCycle.rangeForKey(cycleKey, prefs.cycleStartDay)
            val monthItems = app.database.expenseDao()
                .getByDateRangeOnce(range.startMillis, range.endExclusiveMillis)
                .map { it.toDomain() }
            val spentPaise = monthItems
                .filter { it.type == TransactionType.EXPENSE }
                .sumOf { it.amountPaise }
            val receivedPaise = monthItems
                .filter { it.type == TransactionType.INCOME }
                .sumOf { it.amountPaise }
            val hide = prefs.hideBalances
            val presets: List<QuickPreset> = prefs.quickPresets.take(4)

            val openAppPending = PendingIntent.getActivity(
                context,
                1,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val addCashPending = PendingIntent.getActivity(
                context,
                2,
                Intent(Intent.ACTION_VIEW, Uri.parse("clearrupee://add-cash"), context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val editPresetsPending = PendingIntent.getActivity(
                context,
                3,
                Intent(Intent.ACTION_VIEW, Uri.parse("clearrupee://edit-presets"), context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_clearrupee).apply {
                    setTextViewText(R.id.widget_month_label, "ClearRupee • ${range.label}")
                    setTextViewText(
                        R.id.widget_spent_amount,
                        InrFormatter.formatPaise(spentPaise, masked = hide)
                    )
                    if (receivedPaise > 0L) {
                        val recText = InrFormatter.formatPaise(receivedPaise, masked = hide)
                        setTextViewText(
                            R.id.widget_received_badge,
                            if (hide) recText else "↓ +$recText"
                        )
                        setViewVisibility(R.id.widget_received_badge, View.VISIBLE)
                    } else {
                        setViewVisibility(R.id.widget_received_badge, View.GONE)
                    }

                    setOnClickPendingIntent(R.id.widget_summary_tap, openAppPending)
                    setOnClickPendingIntent(R.id.widget_edit_presets_btn, editPresetsPending)
                    setOnClickPendingIntent(R.id.widget_add_cash_btn, addCashPending)

                    for (i in PRESET_CONTAINER_IDS.indices) {
                        val preset = presets.getOrNull(i)
                        if (preset == null) {
                            setViewVisibility(PRESET_CONTAINER_IDS[i], View.GONE)
                        } else {
                            setViewVisibility(PRESET_CONTAINER_IDS[i], View.VISIBLE)
                            setTextViewText(PRESET_TITLE_IDS[i], preset.title)
                            setTextViewText(
                                PRESET_AMOUNT_IDS[i],
                                InrFormatter.formatPaise(preset.amountPaise, masked = hide)
                            )
                            val broadcastIntent = Intent(context, ClearRupeeWidgetProvider::class.java).apply {
                                action = ACTION_QUICK_ADD_PRESET
                                `package` = context.packageName
                                putExtra(EXTRA_PRESET_ID, preset.id)
                            }
                            val presetPending = PendingIntent.getBroadcast(
                                context,
                                100 + i,
                                broadcastIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            setOnClickPendingIntent(PRESET_CONTAINER_IDS[i], presetPending)
                        }
                    }
                }
                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}
