package com.clearrupee.app.domain.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class QuickPreset(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amountPaise: Long,
    val category: ExpenseCategory = ExpenseCategory.FOOD,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH
) {
    fun toExpense(nowMillis: Long = System.currentTimeMillis()): Expense = Expense(
        title = title.trim(),
        merchant = title.trim(),
        amountPaise = amountPaise,
        category = category,
        paymentMethod = paymentMethod,
        source = ExpenseSource.MANUAL,
        note = "Quick preset",
        occurredAtMillis = nowMillis,
        monthKey = com.clearrupee.app.domain.util.InrFormatter.monthKeyFromMillis(nowMillis),
        updatedAtMillis = nowMillis,
        type = TransactionType.EXPENSE
    )

    companion object {
        val DEFAULTS: List<QuickPreset> = listOf(
            QuickPreset(id = "default_chai", title = "Chai", amountPaise = 2_000L, category = ExpenseCategory.FOOD, paymentMethod = PaymentMethod.CASH),
            QuickPreset(id = "default_auto", title = "Auto", amountPaise = 5_000L, category = ExpenseCategory.TRANSPORT, paymentMethod = PaymentMethod.CASH),
            QuickPreset(id = "default_metro", title = "Metro", amountPaise = 4_000L, category = ExpenseCategory.TRANSPORT, paymentMethod = PaymentMethod.CASH),
            QuickPreset(id = "default_lunch", title = "Lunch", amountPaise = 12_000L, category = ExpenseCategory.FOOD, paymentMethod = PaymentMethod.CASH)
        )

        fun encodeList(presets: List<QuickPreset>): String {
            val array = JSONArray()
            for (preset in presets) {
                val obj = JSONObject()
                    .put("id", preset.id)
                    .put("title", preset.title)
                    .put("amountPaise", preset.amountPaise)
                    .put("category", preset.category.name)
                    .put("paymentMethod", preset.paymentMethod.name)
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeList(raw: String?): List<QuickPreset> {
            if (raw.isNullOrBlank()) return DEFAULTS
            return runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val title = obj.optString("title").trim()
                        val amountPaise = obj.optLong("amountPaise", 0L)
                        if (title.isEmpty() || amountPaise <= 0L) continue
                        add(
                            QuickPreset(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                title = title,
                                amountPaise = amountPaise,
                                category = ExpenseCategory.fromKey(obj.optString("category")),
                                paymentMethod = PaymentMethod.fromKey(obj.optString("paymentMethod"))
                            )
                        )
                    }
                }
            }.getOrDefault(DEFAULTS)
        }
    }
}
