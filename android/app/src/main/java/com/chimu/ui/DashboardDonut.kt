package com.chimu.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chimu.CategorySpend
import com.chimu.DashboardMath
import com.chimu.DonutModel
import com.chimu.DonutSegment
import com.chimu.Money
import com.chimu.TopCategories
import com.chimu.ui.theme.ChimuIcons
import com.chimu.ui.theme.chimu

/**
 * The colours of the donut's arcs and of the dots beside the top categories, in rank order: the Dusk palette. A
 * category's dot and its arc always match because both read this list by the category's rank.
 */
private val SegmentColors = listOf(
    Color(0xFF455799),
    Color(0xFF7B8BC8),
    Color(0xFFB295C9),
    Color(0xFFE2A9CA),
    Color(0xFF9AA0BC),
)

/** The arc for "everything past the fifth category". */
private val RestColor = Color(0xFFC9CBD9)

private fun colorAt(rank: Int): Color = SegmentColors.getOrElse(rank) { RestColor }

internal fun colorFor(model: DonutModel, segment: DonutSegment): Color =
    if (segment.slug == null) RestColor else colorAt(model.segments.indexOf(segment))

/** The ring's size, and how thick it is, in the 248-unit space the design is drawn in. */
private const val DESIGN = 248f
private const val RING_RADIUS = 96f
private const val RING_STROKE = 26f

/** A small gap between arcs, in degrees, so neighbours do not run together. */
private const val GAP_DEGREES = 2.9f

/**
 * This month's spending as a segmented ring with a soft glow under each arc (the "Donut first" design). The ring is the
 * monthly budget: each arc is one category's share of it, so a ring that is 43% filled means 43% of the budget is used. In
 * the middle: "Spent", the amount, and "of" the limit. The arcs sweep in once when they first appear; with Android's
 * "remove animations" on they are just drawn.
 *
 * The picture is not the only way to read it: the whole thing carries one spoken sentence, and the status line and the top
 * categories list below it say the same things in words (RULES 21).
 */
@Composable
fun SpendDonut(model: DonutModel, modifier: Modifier = Modifier, play: Boolean = true) {
    val reduce = rememberReduceMotion()
    val sweep = remember { Animatable(if (reduce) 1f else 0f) }
    // The ring waits at empty until [play] (the tab is in view), then sweeps; the amount counts up with it.
    LaunchedEffect(model, reduce, play) {
        when {
            reduce -> sweep.snapTo(1f)
            !play -> sweep.snapTo(0f)
            else -> {
                sweep.snapTo(0f)
                sweep.animateTo(1f, tween(900, easing = DashboardEase))
            }
        }
    }
    val shownSpent = rememberCountUp(model.spent, play)
    val track = MaterialTheme.chimu.lossContainer

    Box(
        modifier
            .size(248.dp)
            .clearAndSetSemantics { contentDescription = DashboardMath.donutDescription(model) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(248.dp)) {
            val unit = size.minDimension / DESIGN
            val stroke = RING_STROKE * unit
            val radius = RING_RADIUS * unit
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2, radius * 2)

            drawCircle(track, radius = radius, center = center, style = Stroke(stroke))

            val progress = sweep.value
            // A soft glow: wider, fainter copies of the arcs under the crisp ones.
            for ((extra, alpha) in listOf(22f to 0.10f, 14f to 0.14f, 7f to 0.18f)) {
                drawArcs(model, topLeft, arcSize, stroke + extra * unit, progress) { colorFor(model, it).copy(alpha = alpha) }
            }
            drawArcs(model, topLeft, arcSize, stroke, progress) { colorFor(model, it) }

            // A thin light line just outside the filled part, as on the design.
            val filled = model.segments.sumOf { it.fraction.toDouble() }.toFloat().coerceIn(0f, 1f)
            if (filled > 0f) {
                val outer = 104f * unit
                drawArc(
                    color = Color.White.copy(alpha = 0.35f),
                    startAngle = -90f,
                    sweepAngle = 360f * filled * progress,
                    useCenter = false,
                    topLeft = Offset(center.x - outer, center.y - outer),
                    size = Size(outer * 2, outer * 2),
                    style = Stroke(3f * unit),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Spent", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Money.format(shownSpent),
                // Sized for the final amount, so the text does not change size while it counts.
                fontSize = amountSize(Money.format(model.spent)),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
            Text(
                DashboardMath.donutLimitLine(model),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Long amounts get a smaller size so they stay inside the hole of the ring. */
private fun amountSize(text: String): TextUnit = when {
    text.length <= 9 -> 30.sp
    text.length <= 11 -> 26.sp
    else -> 22.sp
}

/** Draws every arc of [model], each in the colour [colorOf] gives, starting at twelve o'clock and going clockwise. */
private fun DrawScope.drawArcs(
    model: DonutModel,
    topLeft: Offset,
    arcSize: Size,
    strokeWidth: Float,
    progress: Float,
    colorOf: (DonutSegment) -> Color,
) {
    val gap = if (model.segments.size > 1) GAP_DEGREES else 0f
    var start = -90f
    for (segment in model.segments) {
        val whole = segment.fraction * 360f * progress
        val sweep = (whole - gap).coerceAtLeast(if (progress > 0f) 1.2f else 0f)
        drawArc(
            color = colorOf(segment),
            startAngle = start + gap / 2f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(strokeWidth, cap = StrokeCap.Butt),
        )
        start += whole
    }
}

/**
 * The "Top categories" list: a glowing dot in the arc's colour, the name, the share, the amount and a chevron. The dot is
 * only decoration; the name and the numbers carry the meaning. Pressing a row opens a panel under it with every expense in
 * that category this month (v10); [openSlug] is the one that is open, and pressing it again closes it. [expenses] holds each
 * category's rows, so a panel keeps its content while it folds away. Nothing spent shows a sentence instead of an empty list.
 */
@Composable
fun TopCategoriesList(
    entries: List<CategorySpend>,
    total: Long,
    monthName: String,
    expenses: Map<String, List<DashboardMath.CategoryExpense>>,
    openSlug: String?,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = rememberReduceMotion()
    Column(modifier.fillMaxWidth()) {
        if (entries.isEmpty()) {
            Text(
                "Nothing spent in $monthName yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            entries.forEachIndexed { i, entry ->
                val open = entry.slug == openSlug
                val turn by animateFloatAsState(
                    targetValue = if (open) 180f else 0f,
                    animationSpec = tween(if (reduce) 0 else 320, easing = DashboardEase),
                    label = "categoryChevron",
                )
                // The press patch follows the row's rounded shape, and the content sits 6 dp in from it (DESIGN: Shape).
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClickLabel = DashboardMath.categoryToggleLabel(entry, open)) { onToggle(entry.slug) }
                        .padding(horizontal = 6.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = TopCategories.describe(entry, total)
                            stateDescription = if (open) "Showing expenses" else "Expenses hidden"
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlowDot(colorAt(i))
                    Text(
                        entry.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (open) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${TopCategories.percent(entry.spent, total)}%",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(40.dp),
                    )
                    Text(
                        Money.format(entry.spent),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(96.dp),
                    )
                    Icon(
                        ChimuIcons.ChevronDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = turn },
                    )
                }
                AnimatedVisibility(
                    visible = open,
                    enter = if (reduce) EnterTransition.None else expandVertically(tween(380, easing = DashboardEase)) + fadeIn(tween(220)),
                    exit = if (reduce) ExitTransition.None else shrinkVertically(tween(260, easing = DashboardEase)) + fadeOut(tween(140)),
                ) {
                    CategoryExpensesPanel(expenses[entry.slug].orEmpty(), monthName)
                }
                if (i < entries.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/**
 * Every expense under one category: the day over the month, the merchant over the wallet, and the amount. On the soft wash
 * the amount is in ink, not the grey `loss` colour (that one is not allowed on the wash, DESIGN: Color), and the minus
 * sign carries the direction. The rows come in one after another ([staggerIn]).
 */
@Composable
private fun CategoryExpensesPanel(rows: List<DashboardMath.CategoryExpense>, monthName: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 36.dp, bottom = 14.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.chimu.detailWash)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            DashboardMath.expenseCountLine(rows.size, monthName),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
        )
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .staggerIn(i)
                    .semantics(mergeDescendants = true) { contentDescription = row.description },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(row.day, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(row.monthShort, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(Modifier.weight(1f)) {
                    Text(row.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(row.walletName, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(row.amountText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** A 12 dp dot with a soft halo, drawn in a 24 dp box so the glow is not cut off. */
@Composable
private fun GlowDot(color: Color) {
    Box(
        Modifier
            .size(24.dp)
            .drawBehind {
                val mid = center
                drawCircle(color.copy(alpha = 0.14f), radius = 12.dp.toPx(), center = mid)
                drawCircle(color.copy(alpha = 0.26f), radius = 9.dp.toPx(), center = mid)
                drawCircle(color, radius = 6.dp.toPx(), center = mid)
            },
    )
}
