package com.chimu.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chimu.BudgetLevel
import com.chimu.BudgetRules
import com.chimu.ChimuApp
import com.chimu.DashboardMath
import com.chimu.GoalProgress
import com.chimu.GoalRules
import com.chimu.Identity
import com.chimu.Ledger
import com.chimu.MonthTotals
import com.chimu.DonutModel
import com.chimu.TopCategories
import com.chimu.VsLastMonth
import com.chimu.ui.theme.ChimuIcons
import com.chimu.ui.theme.chimu
import java.time.LocalDate
import java.time.YearMonth

/**
 * Dashboard tab, the "Donut first" layout: pick a month and year, see the month as a glowing ring (what was spent out of the
 * monthly budget), the top categories, a small income / spent / net panel with a look back at last month, and then the three
 * Plan ahead cards (Budgets, Recurring, Goals). Each card's pencil opens its own screen, and the arrow under the Budgets and
 * Goals cards opens the rows that are not shown at first. When a goal is reached, Chimu cheers once.
 *
 * [active] is true only while this tab is the one on screen. The pager keeps the next tab ready off-screen, and the
 * "Goal reached!" sheet must not pop up over a different tab.
 */
@Composable
fun DashboardScreen(
    app: ChimuApp,
    identity: Identity,
    onBudgets: () -> Unit,
    onRecurring: () -> Unit,
    onGoals: () -> Unit,
    active: Boolean = true,
) {
    val me = identity.userId
    val txns by app.repo.txns.collectAsState()
    val budgets by app.repo.budgets.collectAsState()
    val goals by app.repo.goals.collectAsState()
    val wallets by app.repo.allWallets.collectAsState()
    val groupSnapshot by app.repo.groups.collectAsState()
    val rules by app.recurring.rules.collectAsState()
    LaunchedEffect(me, txns) { app.recurring.load(me) }

    val today = remember { LocalDate.now() }
    // The chosen month, kept as "YYYY-MM" so it survives a rotation.
    var picked by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val month = remember(picked) { YearMonth.parse(picked) }

    val totals = remember(txns, picked) { Ledger.monthTotals(txns, picked) }
    val categories = remember(txns, picked, me) { TopCategories.spentByCategory(txns, picked, me) }
    val limit = remember(budgets, me) { DashboardMath.monthlyLimit(me, budgets) }
    val donut = remember(categories, totals, limit) { DashboardMath.donut(categories, totals.spent, limit) }
    val topCategories = remember(categories) { categories.take(TopCategories.HOME_LIMIT) }
    val vsLast = remember(txns, month, today) { DashboardMath.vsLastMonth(txns, month, today) }
    val usages = remember(budgets, txns, groupSnapshot, picked, me) {
        BudgetRules.usageList(me, budgets, txns, groupSnapshot, picked).sortedByDescending { it.percent }
    }
    val due = remember(rules, me, today) { DashboardMath.dueSoon(me, rules, today) }
    val progress = remember(goals, wallets, txns, me, today) {
        // Goals still being saved for come first; the ones that are done follow.
        GoalRules.progressList(GoalRules.visible(me, goals), wallets, txns, today.toString()).sortedBy { it.reached }
    }
    val yearChoices = remember(txns, today, month) { (DashboardMath.years(txns, today) + month.year).distinct().sortedDescending() }

    // Donut or bars, and the one category whose expenses are open. Both survive a rotation; the open one closes when the month changes.
    var showBars by rememberSaveable { mutableStateOf(false) }
    var openSlug by rememberSaveable(picked) { mutableStateOf<String?>(null) }
    val expenses = remember(topCategories, txns, picked, me, wallets) {
        topCategories.associate { it.slug to DashboardMath.categoryExpenses(txns, picked, me, it.slug, wallets) }
    }

    // The page's entrance waits until this tab is in view (the pager composes the next tab early), then plays once.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (active) entered = true }

    // "Goal reached!" shows once per goal, and only while this tab is the one in view.
    var celebrating by remember { mutableStateOf<GoalProgress?>(null) }
    LaunchedEffect(progress, active) {
        if (active && celebrating == null) celebrating = app.celebrations.pending(me, progress)
    }
    val finishCelebration: () -> Unit = {
        celebrating?.let { app.celebrations.markCelebrated(me, it.goal.id) }
        celebrating = null
    }

    Box(Modifier.fillMaxSize()) {
        TopWash(Modifier.align(Alignment.TopStart))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = LocalNavInset.current),
        ) {
            Text(
                "Dashboard",
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp).semantics { heading() },
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                PickerPill(
                    title = "Month",
                    valueText = DashboardMath.monthName(month),
                    choices = DashboardMath.monthNames,
                    selectedIndex = month.monthValue - 1,
                    menuWidth = 200.dp,
                    onSelect = { picked = DashboardMath.withMonth(month, it + 1).toString() },
                )
                PickerPill(
                    title = "Year",
                    valueText = month.year.toString(),
                    choices = yearChoices.map { it.toString() },
                    selectedIndex = yearChoices.indexOf(month.year).coerceAtLeast(0),
                    menuWidth = 132.dp,
                    onSelect = { picked = DashboardMath.withYear(month, yearChoices[it]).toString() },
                )
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.fillMaxWidth().riseIn(entered, 200),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Spending",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        ChartSwitch(ChimuIcons.DonutChart, "Donut chart", ChimuIcons.BarChart, "Bar chart", showBars, onChange = { showBars = it })
                    }
                    ChartSwapper(showBars, donut, entered)
                    DonutStatus(donut)
                }

                Column(
                    Modifier.fillMaxWidth().riseIn(entered, 330),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SectionTitle("Top categories")
                    TopCategoriesList(
                        topCategories,
                        totals.spent,
                        DashboardMath.monthName(month),
                        expenses,
                        openSlug,
                        onToggle = { slug -> openSlug = if (openSlug == slug) null else slug },
                    )
                }

                Column(Modifier.fillMaxWidth().riseIn(entered, 460), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SectionTitle("Net Worth")
                    NetPanel(totals, vsLast)
                }

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SectionTitle("Plan ahead")
                    BudgetsPlanCard(usages, groupSnapshot, me, onEdit = onBudgets, modifier = Modifier.riseIn(entered, 590), play = entered)
                    RecurringPlanCard(
                        due,
                        hasRules = DashboardMath.hasRecurringExpenses(me, rules),
                        onEdit = onRecurring,
                        modifier = Modifier.riseIn(entered, 710),
                    )
                    GoalsPlanCard(progress, onEdit = onGoals, modifier = Modifier.riseIn(entered, 830), play = entered)
                }

                Footer(showChimu = celebrating == null)
            }
        }
    }

    celebrating?.let { reached ->
        GoalReachedSheet(
            goalName = reached.goal.name,
            onDone = finishCelebration,
            onNewGoal = {
                finishCelebration()
                onGoals()
            },
        )
    }
}

/**
 * The donut or the bars. Swapping fades the old chart out and brings the new one in from 96% of its size (260 ms); the new
 * chart then draws itself, so the ring sweeps or the bars grow each time it is chosen. With animations off it just changes.
 */
@Composable
private fun ChartSwapper(showBars: Boolean, donut: DonutModel, play: Boolean) {
    val reduce = rememberReduceMotion()
    AnimatedContent(
        targetState = showBars,
        transitionSpec = {
            if (reduce) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn(tween(260, delayMillis = 60, easing = DashboardEase)) + scaleIn(tween(260, delayMillis = 60, easing = DashboardEase), initialScale = 0.96f)) togetherWith
                    fadeOut(tween(160))
            }
        },
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
        label = "chartSwap",
    ) { bars ->
        if (bars) SpendBars(donut, play) else SpendDonut(donut, play = play)
    }
}

/** A subheading, left-aligned across the full width (Barlow, as the other screens' subheadings). */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { heading() },
    )
}

/** "On track · 43% of your budget used", with the state in words and a little heavier. */
@Composable
private fun DonutStatus(model: DonutModel) {
    val scheme = MaterialTheme.colorScheme
    val text = DashboardMath.donutStatus(model)
    val stateColor = when {
        model.limit != null && model.spent > model.limit -> scheme.error
        model.level == BudgetLevel.OVER -> scheme.error
        model.level == BudgetLevel.WARN -> MaterialTheme.chimu.warning
        else -> scheme.onSurface
    }
    val parts = text.split(" · ", limit = 2)
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = stateColor)) { append(parts[0]) }
            if (parts.size > 1) withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append(" · ${parts[1]}") }
        },
        fontSize = 16.sp,
        lineHeight = 22.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The month's money in and out: income, spent, a dashed rule, and net. When there is something to compare with, one more
 * line says how this month so far stands against the same days of last month. Signs and words carry the meaning, not colour.
 */
@Composable
private fun NetPanel(totals: MonthTotals, vsLast: VsLastMonth?) {
    val scheme = MaterialTheme.colorScheme
    val reduce = rememberReduceMotion()
    // More out than in: the Net figure takes the quieter Spent colour (not the grey `loss`, which is not allowed on this wash).
    // The minus sign still carries it, so colour alone says nothing. The change eases over 300 ms.
    val netColor by animateColorAsState(
        targetValue = if (DashboardMath.isNetNegative(totals.income, totals.spent)) scheme.onSurfaceVariant else scheme.onSurface,
        animationSpec = if (reduce) snap<Color>() else tween<Color>(300, easing = DashboardEase),
        label = "netColor",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.chimu.detailWash)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AmountRow("Income", DashboardMath.incomeText(totals.income), 20.sp, FontWeight.Normal, scheme.onSurface)
        AmountRow("Spent", DashboardMath.spentText(totals.spent), 20.sp, FontWeight.Normal, scheme.onSurfaceVariant)
        DashedRule()
        AmountRow("Net", DashboardMath.netText(totals.income, totals.spent), 24.sp, FontWeight.SemiBold, netColor)
        if (vsLast != null) VsLastMonthRow(vsLast)
    }
}

@Composable
private fun AmountRow(label: String, value: String, valueSize: androidx.compose.ui.unit.TextUnit, labelWeight: FontWeight, valueColor: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = labelWeight,
            color = if (labelWeight == FontWeight.SemiBold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, fontSize = valueSize, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun DashedRule() {
    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
        drawLine(
            color = Color(0xFFC9CBD9),
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx())),
        )
    }
}

/** "Spent ₱1,312.40 less than Nov 1–3": a white pill with a small arrow that points the way the number went. */
@Composable
private fun VsLastMonthRow(vs: VsLastMonth) {
    val (lead, change, tail) = DashboardMath.vsParts(vs)
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = DashboardMath.vsText(vs) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            vs.difference < 0 -> Icon(ChimuIcons.ChevronDown, null, tint = MaterialTheme.chimu.loss, modifier = Modifier.size(18.dp))
            vs.difference > 0 -> Icon(ChimuIcons.ChevronUp, null, tint = MaterialTheme.chimu.loss, modifier = Modifier.size(18.dp))
            else -> Spacer(Modifier.width(18.dp))
        }
        Text(
            buildAnnotatedString {
                append(lead)
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(change) }
                withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append(tail) }
            },
            fontSize = 16.sp,
            lineHeight = 22.sp,
        )
    }
}

/** The closing line, with Chimu peeking over a ledge above it. Chimu steps aside while the Goal reached sheet has its own. */
@Composable
private fun Footer(showChimu: Boolean) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showChimu) ChimuPoseArt(ChimuPose.CaughtUp, Modifier.width(136.dp), description = "Chimu peeking over a ledge")
        Text(
            "You're all caught up!",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
