package com.chimu.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chimu.BudgetLevel
import com.chimu.BudgetText
import com.chimu.BudgetUsage
import com.chimu.DashboardMath
import com.chimu.DueSoon
import com.chimu.GoalProgress
import com.chimu.GroupSnapshot
import com.chimu.Money
import com.chimu.ui.theme.ChimuIcons
import com.chimu.ui.theme.chimu
import java.time.LocalDate

/**
 * One of the three "Plan ahead" cards: a bordered 24 dp box with a title and a pencil that opens the full screen for it
 * (Budgets, Recurring or Goals). [editDescription] is what a screen reader calls the pencil ("Edit budgets").
 */
@Composable
private fun PlanCard(
    title: String,
    editDescription: String,
    onEdit: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(24.dp))
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = bottomPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            IconButton(onClick = onEdit, modifier = Modifier.semantics { contentDescription = editDescription }) {
                Icon(
                    ChimuIcons.Pencil,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        // The card's content sits a little in from the pencil's side, so its right edge lines up with the title's left.
        Column(Modifier.padding(end = 8.dp), content = content)
    }
}

/** The arrow under the last row. Pressing it opens or closes the rest of the rows; it turns over to say which. */
@Composable
private fun ExpandArrow(expanded: Boolean, label: String, onToggle: () -> Unit) {
    val reduce = rememberReduceMotion()
    val turn by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduce) snap<Float>() else tween<Float>(320, easing = DashboardEase),
        label = "planArrowTurn",
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        IconButton(
            onClick = onToggle,
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = if (expanded) "Showing all" else "Showing the first few"
            },
        ) {
            Icon(
                ChimuIcons.ArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = turn },
            )
        }
    }
}

/** The reveal for the rows past the third: they grow open and fade in, or fold away. With animations off they just appear. */
@Composable
private fun ColumnScope.Reveal(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val reduce = rememberReduceMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reduce) EnterTransition.None else expandVertically(tween(320, easing = DashboardEase)) + fadeIn(tween(220)),
        exit = if (reduce) ExitTransition.None else shrinkVertically(tween(260, easing = DashboardEase)) + fadeOut(tween(140)),
    ) {
        Column(content = content)
    }
}

// ------------------------------------------------------------------------------------------------ Budgets

/**
 * Budgets: the three fullest, each with its state in words ("80% · Close to the limit"). When there are more than three,
 * an arrow under the last row opens the rest. The pencil opens the Budgets screen.
 */
@Composable
fun BudgetsPlanCard(usages: List<BudgetUsage>, snapshot: GroupSnapshot, me: String, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val head = DashboardMath.shownRows(usages, expanded = false)
    val tail = usages.drop(head.size)
    val more = DashboardMath.hasMore(usages.size)

    PlanCard("Budgets", "Edit budgets", onEdit, bottomPadding = if (more) 4.dp else 18.dp, modifier = modifier) {
        if (usages.isEmpty()) {
            Text(
                "No budgets yet. Use the pencil to add one.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                head.forEach { PlanBudgetRow(it, snapshot, me) }
            }
            if (more) {
                Reveal(expanded) {
                    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        tail.forEach { PlanBudgetRow(it, snapshot, me) }
                    }
                }
                ExpandArrow(expanded, DashboardMath.toggleLabel("budgets", usages.size, expanded)) { expanded = !expanded }
            }
        }
    }
}

@Composable
private fun PlanBudgetRow(usage: BudgetUsage, snapshot: GroupSnapshot, me: String) {
    val title = BudgetText.title(usage, snapshot) +
        if (usage.budget.groupId == null) "" else " · ${BudgetText.scope(usage.budget, snapshot)}"
    val stateColor = when (usage.level) {
        BudgetLevel.OK -> MaterialTheme.colorScheme.onSurfaceVariant
        BudgetLevel.WARN -> MaterialTheme.chimu.warning
        BudgetLevel.OVER -> MaterialTheme.colorScheme.error
    }
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = BudgetFormRules.rowDescription(usage, snapshot, me) },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(
                DashboardMath.budgetRight(usage),
                fontSize = 14.sp,
                fontWeight = if (usage.level == BudgetLevel.OK) FontWeight.Normal else FontWeight.SemiBold,
                color = stateColor,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(top = 2.dp).weight(1f, fill = false),
            )
        }
        BudgetProgress(usage, Modifier.padding(top = 6.dp))
    }
}

// ------------------------------------------------------------------------------------------------ Recurring

/**
 * Recurring: how much falls due in the next 30 days and the next three dates. The pencil opens the Recurring screen,
 * where every rule can be edited, paused or deleted.
 */
@Composable
fun RecurringPlanCard(due: DueSoon, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    PlanCard("Recurring", "Edit recurring", onEdit, bottomPadding = 14.dp, modifier = modifier) {
        Text(
            DashboardMath.dueLine(due),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        due.items.take(DashboardMath.UPCOMING_SHOWN).forEach { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) { contentDescription = DashboardMath.dueDescription(item) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DateBlock(item.date)
                Text(
                    com.chimu.RecurringText.title(item.rule),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(Money.format(item.rule.amount), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The day of the week over the day of the month: "SAT" over "5". */
@Composable
private fun DateBlock(date: LocalDate) {
    Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            DashboardMath.weekdayShort(date),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(date.dayOfMonth.toString(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

// ------------------------------------------------------------------------------------------------ Goals

/**
 * Goals: each with a bar and "₱saved of ₱target · ₱ a month". When there are more than three, an arrow under the last row
 * opens the rest. The pencil opens the Goals screen.
 */
@Composable
fun GoalsPlanCard(progress: List<GoalProgress>, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val head = DashboardMath.shownRows(progress, expanded = false)
    val tail = progress.drop(head.size)
    val more = DashboardMath.hasMore(progress.size)

    PlanCard("Goals", "Edit goals", onEdit, bottomPadding = if (more) 4.dp else 18.dp, modifier = modifier) {
        if (progress.isEmpty()) {
            Text(
                "No goals yet. Use the pencil to add one.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                head.forEach { PlanGoalRow(it) }
            }
            if (more) {
                Reveal(expanded) {
                    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        tail.forEach { PlanGoalRow(it) }
                    }
                }
                ExpandArrow(expanded, DashboardMath.toggleLabel("goals", progress.size, expanded)) { expanded = !expanded }
            }
        }
    }
}

@Composable
private fun PlanGoalRow(p: GoalProgress) {
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "${p.goal.name} goal, ${p.percent} percent. ${DashboardMath.goalLine(p)}."
            },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(p.goal.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("${p.percent}%", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        GoalProgressBar(p, Modifier.padding(top = 6.dp))
        Text(
            DashboardMath.goalLine(p),
            fontSize = 14.sp,
            fontWeight = if (p.reached) FontWeight.SemiBold else FontWeight.Normal,
            color = if (p.reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
