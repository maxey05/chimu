package com.chimu

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The numbers and sentences behind the Dashboard tab (the "Donut first" layout). Pure Kotlin with no Android types, so the
 * rules can be tested without a phone. The screen only draws what these functions return.
 *
 * Money is integer centavos (RULES 7). States are said in words, never by colour alone (RULES 21), and nothing here blames
 * the user: "Spent ₱500.00 more than Nov 1–3" is a fact, not a verdict.
 */

/** One arc of the donut. [slug] is null for the "everything else" arc. [fraction] is the share of the whole ring, 0..1. */
data class DonutSegment(val slug: String?, val label: String, val spent: Long, val fraction: Float)

/**
 * What the donut shows. [limit] is the monthly budget the ring is measured against (null when none is set). [percent] and
 * [level] are null when there is no limit.
 */
data class DonutModel(
    val segments: List<DonutSegment>,
    val spent: Long,
    val limit: Long?,
    val percent: Int?,
    val level: BudgetLevel?,
)

/** This month so far against the same days of the month before. [difference] is this minus last, in centavos. */
data class VsLastMonth(val rangeLabel: String, val difference: Long)

/** One date a recurring expense will be logged on. */
data class DueItem(val rule: RecurringRule, val date: LocalDate)

/** What is due in the coming days: the sum, and every date in order. */
data class DueSoon(val total: Long, val items: List<DueItem>)

object DashboardMath {
    /** How many categories get their own arc and colour. Anything past this is one grey "other categories" arc. */
    const val DONUT_NAMED = 5

    /** Rows a Budgets or Goals card shows before its arrow is pressed. */
    const val COLLAPSED_ROWS = 3

    /** The window the Recurring card adds up. */
    const val UPCOMING_DAYS = 30

    /** How many due dates the Recurring card lists. */
    const val UPCOMING_SHOWN = 3

    /** Stops a rule that repeats every week from listing dates forever. 30 days of weekly dates is only 5. */
    private const val MAX_DATES_PER_RULE = 60

    // ---------------------------------------------------------------- the donut

    /**
     * The limit the ring is measured against: the user's own overall budget, else the sum of their own category budgets,
     * else null. Group budgets are not part of "your budget". Deleted rows and rows with no limit above zero are ignored.
     */
    fun monthlyLimit(me: String, budgets: List<Budget>): Long? {
        val mine = budgets.filter { !it.deleted && it.ownerId == me && it.groupId == null && it.monthlyLimit > 0 }
        mine.firstOrNull { it.category == null }?.let { return it.monthlyLimit }
        return mine.sumOf { it.monthlyLimit }.takeIf { it > 0 }
    }

    /**
     * Builds the donut from the month's [categories] (biggest first, as [TopCategories.spentByCategory] returns them).
     *
     * The ring is the limit. Each arc is its category's spend as a share of it, so a ring that is 43% filled means 43% of the
     * budget is used. When more than the limit is spent, or there is no limit, the ring is divided by what was spent, so the
     * arcs fill the whole ring and still show who took what. [spent] is the month's spent total, used for the percent.
     */
    fun donut(categories: List<CategorySpend>, spent: Long, limit: Long?): DonutModel {
        val cap = limit?.takeIf { it > 0 }
        val categoryTotal = categories.sumOf { it.spent }
        val whole = maxOf(cap ?: 0L, categoryTotal)
        val segments = if (whole <= 0) {
            emptyList()
        } else {
            buildList {
                for (c in categories.take(DONUT_NAMED)) add(DonutSegment(c.slug, c.label, c.spent, share(c.spent, whole)))
                val rest = categories.drop(DONUT_NAMED).sumOf { it.spent }
                if (rest > 0) add(DonutSegment(null, "Other categories", rest, share(rest, whole)))
            }
        }
        return DonutModel(
            segments = segments,
            spent = spent,
            limit = cap,
            percent = cap?.let { BudgetRules.percent(spent, it) },
            level = cap?.let { BudgetRules.level(spent, it) },
        )
    }

    private fun share(part: Long, whole: Long): Float = (part.toDouble() / whole).toFloat()

    /** The sentence under the amount: "On track · 43% of your budget used". The state is in words (RULES 21). */
    fun donutStatus(model: DonutModel): String {
        val limit = model.limit ?: return "No monthly budget set"
        val state = when {
            model.spent > limit -> "Over the limit by ${Money.format(model.spent - limit)}"
            model.level == BudgetLevel.OVER -> "At the limit"
            model.level == BudgetLevel.WARN -> "Close to the limit"
            else -> "On track"
        }
        return "$state · ${model.percent}% of your budget used"
    }

    /** The third line in the middle of the ring: "of ₱22,000.00", or "no limit set". */
    fun donutLimitLine(model: DonutModel): String = model.limit?.let { "of ${Money.format(it)}" } ?: "no limit set"

    /** One sentence for a screen reader: the spend, the limit, the state, then each arc in order. */
    fun donutDescription(model: DonutModel): String {
        val head = "Spent ${Money.format(model.spent)}, ${donutLimitLine(model)}. ${donutStatus(model)}."
        if (model.segments.isEmpty()) return head
        val parts = model.segments.joinToString(". ") { "${it.label} ${Money.format(it.spent)}" }
        return "$head $parts."
    }

    // ---------------------------------------------------------------- income, spent, net

    /** "-₱9,418.75" for money going out; plain "₱0.00" when nothing was spent. */
    fun spentText(spent: Long): String = if (spent > 0) "-${Money.format(spent)}" else Money.format(0)

    /** "+₱32,000.00" for money coming in; plain "₱0.00" when nothing came in. */
    fun incomeText(income: Long): String = if (income > 0) "+${Money.format(income)}" else Money.format(0)

    /** Income minus spent, with a plus sign when it is zero or more ("+₱22,581.25", "-₱1,200.00"). */
    fun netText(income: Long, spent: Long): String {
        val net = income - spent
        return if (net >= 0) "+${Money.format(net)}" else Money.format(net)
    }

    // ---------------------------------------------------------------- versus last month

    /**
     * [selected] so far, against the same days of the month before. For the current month "so far" is day 1 to today; for an
     * earlier month it is the whole month. A month in the future has nothing to compare, and neither does a month whose
     * previous month has no rows at all (a first month would read as "spent more than nothing"): both give null.
     * When the previous month is shorter, its last day ends the range (Mar 1–31 against Feb 1–28).
     */
    fun vsLastMonth(txns: List<Txn>, selected: YearMonth, today: LocalDate): VsLastMonth? {
        val current = YearMonth.from(today)
        if (selected.isAfter(current)) return null
        val previous = selected.minusMonths(1)
        if (txns.none { !it.deleted && Ledger.monthOf(it.date) == previous.toString() }) return null
        val days = if (selected == current) today.dayOfMonth else selected.lengthOfMonth()
        val lastDays = minOf(days, previous.lengthOfMonth())
        val thisSpent = spentBetween(txns, selected.atDay(1), selected.atDay(days))
        val lastSpent = spentBetween(txns, previous.atDay(1), previous.atDay(lastDays))
        return VsLastMonth(rangeLabel(previous, lastDays), thisSpent - lastSpent)
    }

    /** Expenses from [from] to [to], both included. Same rule as [Ledger.monthTotals]: deleted rows and transfers never count. */
    fun spentBetween(txns: List<Txn>, from: LocalDate, to: LocalDate): Long {
        val first = from.toString()
        val last = to.toString()
        return txns.filter { !it.deleted && it.type == TxnType.EXPENSE && it.date >= first && it.date <= last }.sumOf { it.amount }
    }

    /** "Nov 1–3", or "Nov 1" for a single day. */
    fun rangeLabel(month: YearMonth, lastDay: Int): String {
        val name = month.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        return if (lastDay <= 1) "$name 1" else "$name 1–$lastDay"
    }

    /**
     * The comparison in three pieces, so the screen can set the middle one in bold: "Spent ", "₱1,312.40 less", " than Nov 1–3".
     * The first and last are plain; read together they are [vsText].
     */
    fun vsParts(v: VsLastMonth): Triple<String, String, String> = when {
        v.difference < 0 -> Triple("Spent ", "${Money.format(-v.difference)} less", " than ${v.rangeLabel}")
        v.difference > 0 -> Triple("Spent ", "${Money.format(v.difference)} more", " than ${v.rangeLabel}")
        else -> Triple("Spent ", "the same", " as ${v.rangeLabel}")
    }

    /** "Spent ₱1,312.40 less than Nov 1–3". */
    fun vsText(v: VsLastMonth): String = vsParts(v).let { (a, b, c) -> a + b + c }

    // ---------------------------------------------------------------- the month and year pickers

    /** Years to offer: every year that has a row, plus this one, newest first. */
    fun years(txns: List<Txn>, today: LocalDate): List<Int> =
        (txns.filter { !it.deleted }.mapNotNull { it.date.take(4).toIntOrNull() } + today.year).distinct().sortedDescending()

    /** The twelve month names the picker lists, January first. */
    val monthNames: List<String> = (1..12).map { java.time.Month.of(it).getDisplayName(TextStyle.FULL, Locale.ENGLISH) }

    /** The pill's text: "November". */
    fun monthName(month: YearMonth): String = monthNames[month.monthValue - 1]

    /** Moves to [year] and keeps the month, so choosing a year never jumps to a different month. */
    fun withYear(selected: YearMonth, year: Int): YearMonth = YearMonth.of(year, selected.monthValue)

    /** Moves to [monthValue] (1..12) and keeps the year. */
    fun withMonth(selected: YearMonth, monthValue: Int): YearMonth = YearMonth.of(selected.year, monthValue.coerceIn(1, 12))

    // ---------------------------------------------------------------- the cards that open

    /** The rows a card shows: all of them when [expanded], else the first [collapsed]. */
    fun <T> shownRows(rows: List<T>, expanded: Boolean, collapsed: Int = COLLAPSED_ROWS): List<T> =
        if (expanded) rows else rows.take(collapsed)

    /** True when there are rows past the first [collapsed], so the card needs its arrow. */
    fun hasMore(rowCount: Int, collapsed: Int = COLLAPSED_ROWS): Boolean = rowCount > collapsed

    /** The arrow's spoken label, e.g. "Show 2 more budgets" or "Show fewer budgets". */
    fun toggleLabel(noun: String, rowCount: Int, expanded: Boolean, collapsed: Int = COLLAPSED_ROWS): String =
        if (expanded) "Show fewer $noun" else "Show ${rowCount - collapsed} more $noun"

    // ---------------------------------------------------------------- recurring: due soon

    /**
     * Every date in the next [days] days (today included) that one of [me]'s active expense rules is due, in date order, and
     * what they add up to. A weekly rule lists each of its dates. A date that has already passed is left out: the server logs
     * it overnight and it is no longer ahead. Paused rules, income rules and other people's rules never count.
     */
    fun dueSoon(me: String, rules: List<RecurringRule>, today: LocalDate, days: Int = UPCOMING_DAYS): DueSoon {
        val end = today.plusDays(days.toLong())
        val items = ArrayList<DueItem>()
        for (rule in RecurringRules.visible(me, rules)) {
            if (!rule.active || rule.type != TxnType.EXPENSE) continue
            val start = runCatching { LocalDate.parse(rule.nextDate) }.getOrNull() ?: continue
            var date = RecurringDates.firstOnOrAfter(rule.frequency, start, rule.anchorDay, today)
            var count = 0
            while (!date.isAfter(end) && count < MAX_DATES_PER_RULE) {
                items += DueItem(rule, date)
                date = RecurringDates.next(rule.frequency, date, rule.anchorDay)
                count++
            }
        }
        items.sortWith(compareBy<DueItem> { it.date }.thenBy { RecurringText.title(it.rule).lowercase() }.thenBy { it.rule.id })
        return DueSoon(items.sumOf { it.rule.amount }, items)
    }

    /** "₱4,698.00 due in the next 30 days", or "Nothing due in the next 30 days". */
    fun dueLine(due: DueSoon, days: Int = UPCOMING_DAYS): String =
        if (due.items.isEmpty()) "Nothing due in the next $days days" else "${Money.format(due.total)} due in the next $days days"

    /** "FRI" for the small day-of-week over the date. */
    fun weekdayShort(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ENGLISH)

    /** One sentence for a screen reader: "Home internet, ₱1,699.00, due Fri, Dec 5". */
    fun dueDescription(item: DueItem): String =
        "${RecurringText.title(item.rule)}, ${Money.format(item.rule.amount)}, due " +
            item.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH))

    // ---------------------------------------------------------------- goals

    /** "₱7,560.00 of ₱18,000.00 · ₱2,610.00 a month" or "... · No deadline", or "₱15,000.00 saved · Goal reached". */
    fun goalLine(p: GoalProgress): String = when (val plan = p.plan) {
        GoalPlan.Reached -> "${Money.format(p.saved)} saved · Goal reached"
        GoalPlan.WalletUnavailable -> "Target ${Money.format(p.goal.target)} · Savings wallet unavailable"
        GoalPlan.NoTarget -> "${Money.format(p.saved)} saved · No target set"
        GoalPlan.NoDeadline -> "${Money.format(p.saved)} of ${Money.format(p.goal.target)} · No deadline"
        GoalPlan.Overdue -> "${Money.format(p.saved)} of ${Money.format(p.goal.target)} · Deadline passed"
        is GoalPlan.Monthly -> "${Money.format(p.saved)} of ${Money.format(p.goal.target)} · ${Money.format(plan.perMonth)} a month"
    }

    /** The one budget row's right-hand text: "80% · Close to the limit". */
    fun budgetRight(usage: BudgetUsage): String =
        if (usage.budget.monthlyLimit <= 0) BudgetText.status(usage) else "${usage.percent}% · ${BudgetText.status(usage)}"
}

/**
 * Remembers which reached goals Chimu has already cheered for, so the "Goal reached!" sheet shows once per goal and not on
 * every visit. Kept on this phone in the app's preferences, per signed-in user; nothing is synced.
 */
class GoalCelebrations(private val store: AlertStore) {
    private fun key(me: String, goalId: String) = "goal_celebrated_${me}_$goalId"

    /** The first reached goal that has not been cheered for yet, or null. A goal with no target or an unavailable wallet never counts as reached. */
    fun pending(me: String, progress: List<GoalProgress>): GoalProgress? =
        progress.firstOrNull { it.reached && store.get(key(me, it.goal.id)) == null }

    /** Records that [goalId] has been cheered for. */
    fun markCelebrated(me: String, goalId: String) {
        store.put(key(me, goalId), "1")
    }
}
