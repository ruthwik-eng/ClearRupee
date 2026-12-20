package com.clearrupee.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clearrupee.app.domain.model.BudgetHealth
import com.clearrupee.app.domain.model.BudgetStatus
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.util.InrFormatter
import com.clearrupee.app.ui.theme.LocalClearRupeeColors
import com.clearrupee.app.ui.theme.categoryAccentColor

@Composable
fun BudgetSnapshotCard(
    categoryBudgets: List<BudgetStatus>,
    hideBalances: Boolean,
    onManageBudgets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalClearRupeeColors.current.isDark

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Category Budgets",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onManageBudgets) {
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (categoryBudgets.isEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap Edit to set monthly INR caps for Food, Transport, Bills, and more.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                categoryBudgets.take(5).forEachIndexed { index, status ->
                    if (index > 0) Spacer(modifier = Modifier.height(14.dp))
                    val category = runCatching { ExpenseCategory.valueOf(status.categoryKey) }.getOrNull()
                    val baseAccent = if (category != null) {
                        categoryAccentColor(category, isDark)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    BudgetProgressRow(
                        status = status,
                        hideBalances = hideBalances,
                        baseAccent = baseAccent
                    )
                }
            }
        }
    }
}

@Composable
fun BudgetProgressRow(
    status: BudgetStatus,
    hideBalances: Boolean,
    baseAccent: Color = MaterialTheme.colorScheme.primary,
    showDot: Boolean = true
) {
    val warningColor = LocalClearRupeeColors.current.warning
    val barColor: Color = when (status.health) {
        BudgetHealth.HEALTHY -> baseAccent
        BudgetHealth.WARNING -> warningColor
        BudgetHealth.OVER_BUDGET -> MaterialTheme.colorScheme.error
    }

    val animatedProgress by animateFloatAsState(
        targetValue = status.utilizationRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360),
        label = "budgetBar"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showDot) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = "${InrFormatter.formatPaise(status.spentPaise, masked = hideBalances)} / ${InrFormatter.formatPaise(status.limitPaise, masked = hideBalances)}",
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
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        val remainingText = if (status.remainingPaise >= 0L) {
            "${InrFormatter.formatPaise(status.remainingPaise, masked = hideBalances)} remaining"
        } else {
            "${InrFormatter.formatPaise(-status.remainingPaise, masked = hideBalances)} over budget"
        }
        Text(
            text = remainingText,
            style = MaterialTheme.typography.bodySmall,
            color = if (status.health == BudgetHealth.OVER_BUDGET) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}
