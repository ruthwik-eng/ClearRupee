package com.clearrupee.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.util.InrFormatter
import com.clearrupee.app.ui.state.CategorySlice
import com.clearrupee.app.ui.theme.LocalClearRupeeColors
import com.clearrupee.app.ui.theme.categoryAccentColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonutChartCard(
    monthKey: String,
    totalSpentPaise: Long,
    transactionCount: Int,
    slices: List<CategorySlice>,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalClearRupeeColors.current.isDark
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    var selectedCategory by remember(monthKey) { mutableStateOf<ExpenseCategory?>(null) }

    // Smooth animated sweep entrance on load or month change
    val sweepProgress = remember { Animatable(0f) }
    LaunchedEffect(monthKey, slices) {
        sweepProgress.snapTo(0f)
        sweepProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }

    val selectedSlice = slices.firstOrNull { it.category == selectedCategory }

    // Spring-animated selection expansion factor
    val selectedExpansion by animateFloatAsState(
        targetValue = if (selectedSlice != null) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "sliceExpansion"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Spending Breakdown",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .size(228.dp)
                    .semantics {
                        contentDescription = "Interactive monthly spending donut chart. Tap a slice to inspect category totals."
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(220.dp)
                        .pointerInput(slices) {
                            detectTapGestures { tapOffset ->
                                if (slices.isEmpty()) return@detectTapGestures
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = tapOffset.x - cx
                                val dy = tapOffset.y - cy
                                val radius = hypot(dx, dy)
                                val outerR = minOf(size.width, size.height) / 2f
                                val innerR = outerR * 0.48f

                                if (radius < innerR || radius > outerR) {
                                    selectedCategory = null
                                    return@detectTapGestures
                                }

                                // Convert tap coordinates to angle starting from -90 deg (12 o'clock)
                                var angleDeg = (atan2(dy, dx) * 180.0 / PI).toFloat() + 90f
                                if (angleDeg < 0f) angleDeg += 360f

                                var cursor = 0f
                                var hit: ExpenseCategory? = null
                                for (slice in slices) {
                                    val sweep = slice.shareFraction * 360f
                                    if (angleDeg in cursor..(cursor + sweep)) {
                                        hit = slice.category
                                        break
                                    }
                                    cursor += sweep
                                }
                                selectedCategory = if (hit == selectedCategory) null else hit
                            }
                        }
                ) {
                    val baseStrokePx = 32.dp.toPx()
                    val expandedExtraPx = 8.dp.toPx() * selectedExpansion
                    val inset = baseStrokePx / 2f + 10.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    // Base track ring
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = baseStrokePx)
                    )

                    if (slices.isNotEmpty()) {
                        val gapDegrees = if (slices.size > 1) 2.2f else 0f
                        var startAngle = -90f
                        val progress = sweepProgress.value

                        slices.forEach { slice ->
                            val rawSweep = slice.shareFraction * 360f * progress
                            val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                            val isSelected = slice.category == selectedCategory
                            val accent = categoryAccentColor(slice.category, isDark)
                            val alpha = when {
                                selectedCategory == null -> 1f
                                isSelected -> 1f
                                else -> 0.38f
                            }

                            if (isSelected) {
                                // Subtle outward halo ring for the selected slice
                                val haloInset = inset - expandedExtraPx * 0.55f
                                val haloSize = Size(size.width - haloInset * 2f, size.height - haloInset * 2f)
                                drawArc(
                                    color = accent.copy(alpha = 0.22f),
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = Offset(haloInset, haloInset),
                                    size = haloSize,
                                    style = Stroke(width = baseStrokePx + expandedExtraPx * 1.4f, cap = StrokeCap.Butt)
                                )
                            }

                            val sliceInset = if (isSelected) inset - expandedExtraPx * 0.35f else inset
                            val sliceSize = Size(size.width - sliceInset * 2f, size.height - sliceInset * 2f)
                            val strokeW = if (isSelected) baseStrokePx + expandedExtraPx * 0.7f else baseStrokePx

                            drawArc(
                                color = accent.copy(alpha = alpha),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(sliceInset, sliceInset),
                                size = sliceSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                            )

                            startAngle += rawSweep
                        }
                    }
                }

                // Animated Center Readout
                AnimatedContent(
                    targetState = selectedSlice,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "donutCenterReadout"
                ) { active ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        if (active == null) {
                            Text(
                                text = "Total Spent",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = InrFormatter.formatPaise(totalSpentPaise, masked = hideBalances),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Tap a slice",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = active.category.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = categoryAccentColor(active.category, isDark),
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = InrFormatter.formatPaise(active.totalPaise, masked = hideBalances),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            val pct = (active.shareFraction * 100f).roundToInt()
                            Text(
                                text = "$pct% · ${active.count} ${if (active.count == 1) "txn" else "txns"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (slices.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slices.forEach { slice ->
                        val isSelected = slice.category == selectedCategory
                        val accent = categoryAccentColor(slice.category, isDark)
                        val pct = (slice.shareFraction * 100f).roundToInt()
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    selectedCategory = if (isSelected) null else slice.category
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = "${slice.category.label} $pct%",
                                    style = MaterialTheme.typography.labelMedium,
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
    }
}
