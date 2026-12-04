package com.chimu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The rules behind the Dashboard tab: the donut, the vs-last-month line, the pickers, the cards that open, due soon, goals. */
class DashboardMathTest {
    private val me = "user-me"
    private val ana = "user-ana"
    private val today = LocalDate.of(2026, 12, 3)

    // ------------------------------------------------------------------ builders

    private fun txn(
        id: String,
        amount: Long,
        date: String,
        type: TxnType = TxnType.EXPENSE,
        deleted: Boolean = false,
    ) = Txn(
        id = id, ownerId = me, type = type, walletId = "w", toWalletId = if (type == TxnType.TRANSFER) "w2" else null,
        amount = amount, date = date, category = "food", merchant = null, note = null, isBusiness = false,
        status = "confirmed", deleted = deleted,
    )

    private fun budget(
        id: String,
        limit: Long,
        category: String? = null,
        owner: String = me,
        group: String? = null,
        deleted: Boolean = false,
    ) = Budget(id = id, ownerId = owner, groupId = group, category = category, monthlyLimit = limit, deleted = deleted)

    private fun cat(slug: String, spent: Long) = CategorySpend(slug, Categories.label(slug), spent)

    private fun rule(
        id: String,
        amount: Long,
        nextDate: String,
        frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
        anchorDay: Int? = null,
        type: TxnType = TxnType.EXPENSE,
        active: Boolean = true,
        owner: String = me,
        merchant: String? = id,
    ) = RecurringRule(
        id = id, ownerId = owner, type = type, walletId = "w", amount = amount, category = null, merchant = merchant, note = null,
        frequency = frequency, nextDate = nextDate, remindDaysBefore = 0, active = active, anchorDay = anchorDay,
    )

    private fun progress(
        id: String = "g1",
        saved: Long,
        target: Long,
        plan: GoalPlan,
        reached: Boolean = plan == GoalPlan.Reached,
    ) = GoalProgress(
        goal = Goal(id = id, ownerId = me, name = "Trip", target = target, deadline = null, walletId = "w"),
        saved = saved, left = (target - saved).coerceAtLeast(0), percent = BudgetRules.percent(saved, target),
        reached = reached, plan = plan,
    )

    private class MapStore : AlertStore {
        val map = HashMap<String, String>()
        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String) {
            map[key] = value
        }
    }

    // ------------------------------------------------------------------ monthlyLimit

    @Test
    fun limit_prefersTheOverallBudget() {
        val budgets = listOf(budget("o", 100_000), budget("f", 30_000, "food"))
        assertEquals(100_000L, DashboardMath.monthlyLimit(me, budgets))
    }

    @Test
    fun limit_withoutAnOverallBudget_isTheSumOfTheCategoryBudgets() {
        val budgets = listOf(budget("f", 30_000, "food"), budget("t", 20_000, "transport"))
        assertEquals(50_000L, DashboardMath.monthlyLimit(me, budgets))
    }

    @Test
    fun limit_ignoresGroupBudgetsOtherPeopleDeletedRowsAndZeroLimits() {
        val budgets = listOf(
            budget("g", 90_000, group = "fam"),
            budget("a", 80_000, owner = ana),
            budget("d", 70_000, deleted = true),
            budget("z", 0, "food"),
        )
        assertNull(DashboardMath.monthlyLimit(me, budgets))
        assertNull(DashboardMath.monthlyLimit(me, emptyList()))
    }

    // ------------------------------------------------------------------ donut

    @Test
    fun donut_ringIsTheLimit_soArcsAreSharesOfIt() {
        val categories = listOf(cat("food", 30_000), cat("transport", 10_000), cat("bills", 3_000))
        val model = DashboardMath.donut(categories, spent = 43_000, limit = 100_000)
        val fractions = model.segments.map { it.fraction }
        assertEquals(0.30f, fractions[0], 0.0001f)
        assertEquals(0.10f, fractions[1], 0.0001f)
        assertEquals(0.03f, fractions[2], 0.0001f)
        assertEquals(43, model.percent)
        assertEquals(BudgetLevel.OK, model.level)
        assertEquals(100_000L, model.limit)
    }

    @Test
    fun donut_overTheLimit_theArcsFillTheWholeRing() {
        val model = DashboardMath.donut(listOf(cat("food", 150_000)), spent = 150_000, limit = 100_000)
        assertEquals(1.0f, model.segments.single().fraction, 0.0001f)
        assertEquals(150, model.percent)
        assertEquals(BudgetLevel.OVER, model.level)
    }

    @Test
    fun donut_noLimit_theArcsFillTheRingAndThereIsNoPercent() {
        val model = DashboardMath.donut(listOf(cat("food", 30_000), cat("bills", 10_000)), spent = 40_000, limit = null)
        assertEquals(1.0f, model.segments.sumOf { it.fraction.toDouble() }.toFloat(), 0.0001f)
        assertNull(model.limit)
        assertNull(model.percent)
        assertNull(model.level)
    }

    @Test
    fun donut_aLimitOfZeroCountsAsNoLimit() {
        val model = DashboardMath.donut(listOf(cat("food", 1_000)), spent = 1_000, limit = 0)
        assertNull(model.limit)
        assertNull(model.percent)
    }

    @Test
    fun donut_nothingSpent_hasNoArcs() {
        val model = DashboardMath.donut(emptyList(), spent = 0, limit = 100_000)
        assertTrue(model.segments.isEmpty())
        assertEquals(0, model.percent)
        assertEquals(BudgetLevel.OK, model.level)
    }

    @Test
    fun donut_categoriesPastTheFifthFoldIntoOneGreyArc() {
        val slugs = listOf("food", "groceries", "transport", "bills", "shopping", "health", "education")
        val model = DashboardMath.donut(slugs.map { cat(it, 1_000) }, spent = 7_000, limit = 70_000)
        assertEquals(DashboardMath.DONUT_NAMED + 1, model.segments.size)
        val rest = model.segments.last()
        assertNull(rest.slug)
        assertEquals("Other categories", rest.label)
        assertEquals(2_000L, rest.spent)
        assertEquals(slugs.take(5), model.segments.dropLast(1).map { it.slug })
    }

    @Test
    fun donut_exactlyFiveCategories_makeNoGreyArc() {
        val slugs = listOf("food", "groceries", "transport", "bills", "shopping")
        val model = DashboardMath.donut(slugs.map { cat(it, 1_000) }, spent = 5_000, limit = 50_000)
        assertEquals(5, model.segments.size)
        assertTrue(model.segments.all { it.slug != null })
    }

    // ------------------------------------------------------------------ donut words

    private fun status(spent: Long, limit: Long?) =
        DashboardMath.donutStatus(DashboardMath.donut(listOf(cat("food", spent)), spent, limit))

    @Test
    fun status_sayingTheStateInWords() {
        assertEquals("On track · 43% of your budget used", status(43_000, 100_000))
        assertEquals("Close to the limit · 80% of your budget used", status(80_000, 100_000))
        assertEquals("At the limit · 100% of your budget used", status(100_000, 100_000))
        assertEquals("Over the limit by ₱500.00 · 150% of your budget used", status(150_000, 100_000))
        assertEquals("No monthly budget set", status(40_000, null))
    }

    @Test
    fun status_neverMentionsDaysLeftOrLeftThisMonth() {
        val text = status(43_000, 100_000).lowercase()
        assertFalse("days left" in text)
        assertFalse("left this month" in text)
    }

    @Test
    fun limitLine_andDescription() {
        val model = DashboardMath.donut(listOf(cat("food", 30_000), cat("transport", 10_000)), 40_000, 100_000)
        assertEquals("of ₱1,000.00", DashboardMath.donutLimitLine(model))
        assertEquals(
            "Spent ₱400.00, of ₱1,000.00. On track · 40% of your budget used. Food & Dining ₱300.00. Transport ₱100.00.",
            DashboardMath.donutDescription(model),
        )
        val none = DashboardMath.donut(emptyList(), 0, null)
        assertEquals("no limit set", DashboardMath.donutLimitLine(none))
        assertEquals("Spent ₱0.00, no limit set. No monthly budget set.", DashboardMath.donutDescription(none))
    }

    // ------------------------------------------------------------------ income, spent, net

    @Test
    fun netPanelText() {
        assertEquals("-₱9,418.75", DashboardMath.spentText(941_875))
        assertEquals("₱0.00", DashboardMath.spentText(0))
        assertEquals("+₱32,000.00", DashboardMath.incomeText(3_200_000))
        assertEquals("₱0.00", DashboardMath.incomeText(0))
        assertEquals("+₱22,581.25", DashboardMath.netText(3_200_000, 941_875))
        assertEquals("-₱1,200.00", DashboardMath.netText(0, 120_000))
        assertEquals("+₱0.00", DashboardMath.netText(500, 500))
    }

    // ------------------------------------------------------------------ versus last month

    private val novAndDec = listOf(
        txn("n1", 50_000, "2026-11-01"),
        txn("n3", 30_000, "2026-11-03"),
        txn("n4", 999_900, "2026-11-04"), // after the range: not compared
        txn("d1", 20_000, "2026-12-01"),
        txn("d2", 10_000, "2026-12-02"),
    )

    @Test
    fun vsLastMonth_currentMonth_comparesTheSameDayRange() {
        val v = DashboardMath.vsLastMonth(novAndDec, YearMonth.of(2026, 12), today)!!
        assertEquals("Nov 1–3", v.rangeLabel)
        assertEquals(-50_000L, v.difference)
        assertEquals("Spent ₱500.00 less than Nov 1–3", DashboardMath.vsText(v))
    }

    @Test
    fun vsParts_joinBackIntoTheSentence() {
        val v = DashboardMath.vsLastMonth(novAndDec, YearMonth.of(2026, 12), today)!!
        assertEquals(Triple("Spent ", "₱500.00 less", " than Nov 1–3"), DashboardMath.vsParts(v))
        assertEquals(Triple("Spent ", "the same", " as Nov 1–3"), DashboardMath.vsParts(VsLastMonth("Nov 1–3", 0)))
    }

    @Test
    fun vsLastMonth_moreAndSame() {
        val more = listOf(txn("a", 10_000, "2026-11-02"), txn("b", 25_000, "2026-12-02"))
        assertEquals(
            "Spent ₱150.00 more than Nov 1–3",
            DashboardMath.vsText(DashboardMath.vsLastMonth(more, YearMonth.of(2026, 12), today)!!),
        )
        val same = listOf(txn("a", 10_000, "2026-11-02"), txn("b", 10_000, "2026-12-02"))
        assertEquals(
            "Spent the same as Nov 1–3",
            DashboardMath.vsText(DashboardMath.vsLastMonth(same, YearMonth.of(2026, 12), today)!!),
        )
    }

    @Test
    fun vsLastMonth_onTheFirstOfTheMonth_labelsASingleDay() {
        val v = DashboardMath.vsLastMonth(novAndDec, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 1))!!
        assertEquals("Nov 1", v.rangeLabel)
        assertEquals(20_000L - 50_000L, v.difference)
    }

    @Test
    fun vsLastMonth_aShorterPreviousMonthEndsOnItsLastDay() {
        val txns = listOf(txn("f", 40_000, "2026-02-28"), txn("m", 10_000, "2026-03-31"))
        val v = DashboardMath.vsLastMonth(txns, YearMonth.of(2026, 3), LocalDate.of(2026, 3, 31))!!
        assertEquals("Feb 1–28", v.rangeLabel)
        assertEquals(10_000L - 40_000L, v.difference)
    }

    @Test
    fun vsLastMonth_anEarlierMonthUsesItsWholeMonth() {
        val txns = listOf(
            txn("s1", 10_000, "2026-09-30"), txn("s2", 5_000, "2026-09-01"),
            txn("o1", 40_000, "2026-10-31"),
        )
        val v = DashboardMath.vsLastMonth(txns, YearMonth.of(2026, 10), today)!!
        assertEquals("Sep 1–30", v.rangeLabel)
        assertEquals(40_000L - 15_000L, v.difference)
    }

    @Test
    fun vsLastMonth_aFutureMonth_hasNothingToCompare() {
        assertNull(DashboardMath.vsLastMonth(novAndDec, YearMonth.of(2027, 1), today))
    }

    @Test
    fun vsLastMonth_whenThePreviousMonthIsEmpty_isHidden() {
        val txns = listOf(txn("d1", 20_000, "2026-12-01"))
        assertNull(DashboardMath.vsLastMonth(txns, YearMonth.of(2026, 12), today))
        // A deleted row in the previous month is not history.
        val deletedOnly = txns + txn("x", 1_000, "2026-11-02", deleted = true)
        assertNull(DashboardMath.vsLastMonth(deletedOnly, YearMonth.of(2026, 12), today))
    }

    @Test
    fun vsLastMonth_countsOnlyLiveExpenses() {
        val txns = listOf(
            txn("e", 10_000, "2026-11-02"),
            txn("income", 90_000, "2026-11-02", type = TxnType.INCOME),
            txn("transfer", 80_000, "2026-11-02", type = TxnType.TRANSFER),
            txn("gone", 70_000, "2026-11-02", deleted = true),
            txn("now", 4_000, "2026-12-02"),
        )
        val v = DashboardMath.vsLastMonth(txns, YearMonth.of(2026, 12), today)!!
        assertEquals(4_000L - 10_000L, v.difference)
    }

    // ------------------------------------------------------------------ the pickers

    @Test
    fun years_areEveryYearWithARowPlusThisOne_newestFirst() {
        val txns = listOf(
            txn("a", 1, "2025-03-01"), txn("b", 1, "2026-11-10"), txn("c", 1, "2025-12-31"),
            txn("old", 1, "2024-05-05", deleted = true),
        )
        assertEquals(listOf(2026, 2025), DashboardMath.years(txns, today))
        assertEquals(listOf(2026), DashboardMath.years(emptyList(), today))
        assertEquals(listOf(2026, 2023), DashboardMath.years(listOf(txn("z", 1, "2023-01-01")), today))
    }

    @Test
    fun monthNames_areTwelve_januaryFirst() {
        assertEquals(12, DashboardMath.monthNames.size)
        assertEquals("January", DashboardMath.monthNames.first())
        assertEquals("December", DashboardMath.monthNames.last())
        assertEquals("November", DashboardMath.monthName(YearMonth.of(2026, 11)))
    }

    @Test
    fun choosingAYearKeepsTheMonth_andChoosingAMonthKeepsTheYear() {
        val nov = YearMonth.of(2026, 11)
        assertEquals(YearMonth.of(2025, 11), DashboardMath.withYear(nov, 2025))
        assertEquals(YearMonth.of(2026, 2), DashboardMath.withMonth(nov, 2))
        assertEquals(YearMonth.of(2026, 12), DashboardMath.withMonth(nov, 99))
        assertEquals(YearMonth.of(2026, 1), DashboardMath.withMonth(nov, 0))
    }

    // ------------------------------------------------------------------ the cards that open

    @Test
    fun shownRows_showThreeUntilTheArrowIsPressed() {
        val rows = listOf(1, 2, 3, 4, 5)
        assertEquals(listOf(1, 2, 3), DashboardMath.shownRows(rows, expanded = false))
        assertEquals(rows, DashboardMath.shownRows(rows, expanded = true))
        assertEquals(listOf(1, 2), DashboardMath.shownRows(listOf(1, 2), expanded = false))
        assertEquals(emptyList<Int>(), DashboardMath.shownRows(emptyList<Int>(), expanded = false))
    }

    @Test
    fun hasMore_onlyWhenThereAreRowsPastTheThird() {
        assertFalse(DashboardMath.hasMore(0))
        assertFalse(DashboardMath.hasMore(3))
        assertTrue(DashboardMath.hasMore(4))
    }

    @Test
    fun toggleLabel_saysWhatThePressWillDo() {
        assertEquals("Show 2 more budgets", DashboardMath.toggleLabel("budgets", 5, expanded = false))
        assertEquals("Show fewer budgets", DashboardMath.toggleLabel("budgets", 5, expanded = true))
        assertEquals("Show 1 more goals", DashboardMath.toggleLabel("goals", 4, expanded = false))
    }

    // ------------------------------------------------------------------ recurring: due soon

    @Test
    fun dueSoon_addsUpTheExpensesInTheNext30Days() {
        val rules = listOf(
            rule("Home internet", 169_900, "2026-12-05", anchorDay = 5),
            rule("Electricity", 285_000, "2026-12-12", anchorDay = 12),
            rule("Streaming plan", 14_900, "2026-12-18", anchorDay = 18),
        )
        val due = DashboardMath.dueSoon(me, rules, today)
        assertEquals(469_800L, due.total)
        assertEquals(listOf("Home internet", "Electricity", "Streaming plan"), due.items.map { it.rule.id })
        assertEquals(listOf(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 18)), due.items.map { it.date })
        assertEquals("₱4,698.00 due in the next 30 days", DashboardMath.dueLine(due))
    }

    @Test
    fun dueSoon_aWeeklyRuleListsEachDateInTheWindow() {
        val due = DashboardMath.dueSoon(me, listOf(rule("Allowance", 10_000, "2026-12-04", RecurringFrequency.WEEKLY)), today)
        // Dec 4, 11, 18, 25 and Jan 1. Jan 8 is past the window (it ends Jan 2).
        assertEquals(5, due.items.size)
        assertEquals(50_000L, due.total)
        assertEquals(LocalDate.of(2027, 1, 1), due.items.last().date)
    }

    @Test
    fun dueSoon_todayAndTheLastDayOfTheWindowCount_theDayAfterDoesNot() {
        val rules = listOf(
            rule("today", 100, "2026-12-03"),
            rule("last", 200, "2027-01-02"),
            rule("after", 400, "2027-01-03"),
        )
        val due = DashboardMath.dueSoon(me, rules, today)
        assertEquals(listOf("today", "last"), due.items.map { it.rule.id })
        assertEquals(300L, due.total)
    }

    @Test
    fun dueSoon_aDatePassedAlreadyMovesToItsNextTurn() {
        // Due Nov 20 and not logged yet: the server logs it tonight, so what is still ahead is Dec 20.
        val due = DashboardMath.dueSoon(me, listOf(rule("Rent", 1_000_000, "2026-11-20", anchorDay = 20)), today)
        assertEquals(listOf(LocalDate.of(2026, 12, 20)), due.items.map { it.date })
    }

    @Test
    fun dueSoon_skipsPausedIncomeOthersAndOddDates() {
        val rules = listOf(
            rule("paused", 100, "2026-12-05", active = false),
            rule("salary", 100, "2026-12-05", type = TxnType.INCOME),
            rule("hers", 100, "2026-12-05", owner = ana),
            rule("broken", 100, "not-a-date"),
            rule("ok", 700, "2026-12-05"),
        )
        val due = DashboardMath.dueSoon(me, rules, today)
        assertEquals(listOf("ok"), due.items.map { it.rule.id })
        assertEquals(700L, due.total)
    }

    @Test
    fun dueSoon_sortsByDateThenName_andNothingDueSaysSo() {
        val rules = listOf(
            rule("b", 100, "2026-12-10", merchant = "Beta"),
            rule("a", 100, "2026-12-10", merchant = "alpha"),
            rule("c", 100, "2026-12-07", merchant = "Zed"),
        )
        assertEquals(listOf("c", "a", "b"), DashboardMath.dueSoon(me, rules, today).items.map { it.rule.id })
        val none = DashboardMath.dueSoon(me, emptyList(), today)
        assertEquals(0L, none.total)
        assertEquals("Nothing due in the next 30 days", DashboardMath.dueLine(none))
    }

    @Test
    fun dueDate_labelsForTheRow() {
        val item = DueItem(rule("Home internet", 169_900, "2026-12-05"), LocalDate.of(2026, 12, 5))
        assertEquals("SAT", DashboardMath.weekdayShort(item.date))
        assertEquals("Home internet, ₱1,699.00, due Sat, Dec 5", DashboardMath.dueDescription(item))
    }

    // ------------------------------------------------------------------ goals and budgets

    @Test
    fun goalLine_oneSentencePerPlan() {
        assertEquals(
            "₱7,560.00 of ₱18,000.00 · ₱2,610.00 a month",
            DashboardMath.goalLine(progress(saved = 756_000, target = 1_800_000, plan = GoalPlan.Monthly(261_000, 4))),
        )
        assertEquals(
            "₱21,500.00 of ₱50,000.00 · No deadline",
            DashboardMath.goalLine(progress(saved = 2_150_000, target = 5_000_000, plan = GoalPlan.NoDeadline)),
        )
        assertEquals(
            "₱15,000.00 saved · Goal reached",
            DashboardMath.goalLine(progress(saved = 1_500_000, target = 1_500_000, plan = GoalPlan.Reached)),
        )
        assertEquals(
            "₱100.00 of ₱500.00 · Deadline passed",
            DashboardMath.goalLine(progress(saved = 10_000, target = 50_000, plan = GoalPlan.Overdue)),
        )
        assertEquals(
            "Target ₱500.00 · Savings wallet unavailable",
            DashboardMath.goalLine(progress(saved = 0, target = 50_000, plan = GoalPlan.WalletUnavailable)),
        )
    }

    @Test
    fun budgetRight_isJustThePercent_neverTheStateWords() {
        fun usage(spent: Long, limit: Long): BudgetUsage {
            val b = budget("b", limit, "food")
            return BudgetUsage(b, spent, BudgetRules.percent(spent, limit), BudgetRules.level(spent, limit))
        }
        assertEquals("51%", DashboardMath.budgetRight(usage(51_000, 100_000)))
        assertEquals("80%", DashboardMath.budgetRight(usage(80_000, 100_000)))
        assertEquals("100%", DashboardMath.budgetRight(usage(100_000, 100_000)))
        assertEquals("120%", DashboardMath.budgetRight(usage(120_000, 100_000)))
        // Not one of the three states Plan ahead used to write, whatever the level.
        listOf(usage(10_000, 100_000), usage(85_000, 100_000), usage(100_000, 100_000), usage(150_000, 100_000)).forEach {
            val text = DashboardMath.budgetRight(it) + DashboardMath.budgetDetail(it)
            assertFalse(text, text.contains("On track") || text.contains("Close to") || text.contains("Over the limit") || text.contains("At the limit"))
        }
    }

    @Test
    fun budgetRightAndDetail_aBudgetWithNoLimitSaysSo() {
        val b = budget("b", 0, "food")
        val u = BudgetUsage(b, 25_000, 0, BudgetLevel.OK)
        assertEquals("No limit set", DashboardMath.budgetRight(u))
        assertEquals("₱250.00 spent", DashboardMath.budgetDetail(u))
    }

    @Test
    fun budgetDetail_spentOfLimit() {
        val b = budget("b", 600_000, "food")
        val u = BudgetUsage(b, 480_000, 80, BudgetLevel.WARN)
        assertEquals("₱4,800.00 of ₱6,000.00", DashboardMath.budgetDetail(u))
    }

    // ------------------------------------------------------------------ empty cards

    @Test
    fun emptyCardWording() {
        assertEquals("No budgets set yet", DashboardMath.NO_BUDGETS)
        assertEquals("No recurring expenses set yet", DashboardMath.NO_RECURRING)
        assertEquals("No goals yet", DashboardMath.NO_GOALS)
    }

    @Test
    fun hasRecurringExpenses_countsSetUpExpensesEvenWhenPaused() {
        assertFalse(DashboardMath.hasRecurringExpenses(me, emptyList()))
        assertTrue(DashboardMath.hasRecurringExpenses(me, listOf(rule("a", 100, "2026-12-05"))))
        // Paused is still set up: the card then says "Nothing due", not "No recurring expenses set yet".
        assertTrue(DashboardMath.hasRecurringExpenses(me, listOf(rule("a", 100, "2026-12-05", active = false))))
    }

    @Test
    fun hasRecurringExpenses_ignoresIncomeDeletedAndOtherPeoplesRules() {
        val rules = listOf(
            rule("income", 100, "2026-12-05", type = TxnType.INCOME),
            rule("theirs", 100, "2026-12-05", owner = ana),
        )
        assertFalse(DashboardMath.hasRecurringExpenses(me, rules))
        assertFalse(DashboardMath.hasRecurringExpenses(me, listOf(rule("gone", 100, "2026-12-05").copy(deleted = true))))
    }

    // ------------------------------------------------------------------ net

    @Test
    fun isNetNegative_onlyWhenMoreWentOutThanCameIn() {
        assertTrue(DashboardMath.isNetNegative(income = 100_000, spent = 100_001))
        assertFalse(DashboardMath.isNetNegative(income = 100_000, spent = 100_000))
        assertFalse(DashboardMath.isNetNegative(income = 100_000, spent = 40_000))
        assertTrue(DashboardMath.isNetNegative(income = 0, spent = 1))
    }

    // ------------------------------------------------------------------ the bar view

    private fun seg(slug: String?, label: String, spent: Long) = DonutSegment(slug, label, spent, 0.1f)

    @Test
    fun barOrder_smallestFirstSoTheBiggestIsOnTheRight() {
        val segs = listOf(seg("food", "Food & Dining", 500), seg("bills", "Bills & Utilities", 120), seg(null, "Other categories", 30), seg("health", "Health", 900))
        assertEquals(listOf(30L, 120L, 500L, 900L), DashboardMath.barOrder(segs).map { it.spent })
        assertNull(DashboardMath.barOrder(segs).first().slug)
        assertEquals("health", DashboardMath.barOrder(segs).last().slug)
    }

    @Test
    fun barOrder_tiesFallBackToTheNameSoItNeverJumps() {
        val segs = listOf(seg("travel", "Travel", 100), seg("health", "Health", 100), seg("bills", "Bills & Utilities", 100))
        assertEquals(listOf("bills", "health", "travel"), DashboardMath.barOrder(segs).map { it.slug })
        assertEquals(DashboardMath.barOrder(segs), DashboardMath.barOrder(segs.reversed()))
    }

    @Test
    fun barOrder_emptyIsEmpty() {
        assertTrue(DashboardMath.barOrder(emptyList()).isEmpty())
    }

    @Test
    fun barFraction_tallestIsFull_smallStillShows_nothingIsNothing() {
        assertEquals(1f, DashboardMath.barFraction(900, 900), 0f)
        assertEquals(0.5f, DashboardMath.barFraction(450, 900), 0.0001f)
        assertEquals(DashboardMath.BAR_MIN_FRACTION, DashboardMath.barFraction(1, 900), 0f)
        assertEquals(0f, DashboardMath.barFraction(0, 900), 0f)
        assertEquals(0f, DashboardMath.barFraction(100, 0), 0f)
    }

    @Test
    fun barLabel_shortNamesForTheNarrowColumns() {
        assertEquals("Food", DashboardMath.barLabel(seg("food", "Food & Dining", 1)))
        assertEquals("Bills", DashboardMath.barLabel(seg("bills", "Bills & Utilities", 1)))
        assertEquals("Others", DashboardMath.barLabel(seg(null, "Other categories", 1)))
        assertEquals("Misc", DashboardMath.barLabel(seg(Categories.OTHER, "Other", 1)))
        // Every expense category has a label short enough for a column (7 letters), and the labels are all different.
        val labels = Categories.expense.map { DashboardMath.barLabel(seg(it.slug, it.label, 1)) }
        assertTrue(labels.toString(), labels.all { it.length <= 7 })
        assertEquals(labels.size, (labels + "Others").toSet().size - 1)
    }

    @Test
    fun compactMoney_fitsAboveABar() {
        assertEquals("₱0", DashboardMath.compactMoney(0))
        assertEquals("₱850", DashboardMath.compactMoney(85_000))
        assertEquals("₱999", DashboardMath.compactMoney(99_949))
        assertEquals("₱1k", DashboardMath.compactMoney(100_000))
        assertEquals("₱1.2k", DashboardMath.compactMoney(123_456))
        assertEquals("₱13.9k", DashboardMath.compactMoney(1_386_150))
        assertEquals("₱999.5k", DashboardMath.compactMoney(99_950_000))
        assertEquals("₱1M", DashboardMath.compactMoney(99_999_900))
        assertEquals("₱1.5M", DashboardMath.compactMoney(150_000_000))
        assertEquals("-₱1.2k", DashboardMath.compactMoney(-123_456))
    }

    @Test
    fun compactMoney_roundingNeverShowsFourDigitsOrAThousandK() {
        // 999.60 pesos rounds up to a thousand: "₱1k", not "₱1000".
        assertEquals("₱1k", DashboardMath.compactMoney(99_960))
        // 999,960 pesos rounds up to a million: "₱1M", not "₱1000k".
        assertEquals("₱1M", DashboardMath.compactMoney(99_996_000))
    }

    @Test
    fun barsDescription_readsFromTheSmallestBar() {
        val model = DashboardMath.donut(listOf(cat("food", 50_000), cat("bills", 12_000)), 62_000, 100_000)
        val text = DashboardMath.barsDescription(model)
        assertEquals(
            "Bar chart, smallest to largest. Spent ₱620.00, of ₱1,000.00. Bills & Utilities ₱120.00. Food & Dining ₱500.00.",
            text,
        )
    }

    // ------------------------------------------------------------------ a category's expenses

    private fun exp(
        id: String,
        amount: Long,
        date: String = "2026-11-10",
        category: String? = "food",
        merchant: String? = null,
        wallet: String = "w1",
        owner: String = me,
        status: String = "confirmed",
        type: TxnType = TxnType.EXPENSE,
        deleted: Boolean = false,
    ) = Txn(
        id = id, ownerId = owner, type = type, walletId = wallet, toWalletId = if (type == TxnType.TRANSFER) "w2" else null,
        amount = amount, date = date, category = category, merchant = merchant, note = null, isBusiness = false,
        status = status, deleted = deleted,
    )

    private val wallets = listOf(Wallet("w1", me, "GCash", WalletType.GCASH, 0), Wallet("w2", me, "Cash", WalletType.CASH, 0))

    @Test
    fun expensesIn_isExactlyWhatTheCategoryRowAddsUp() {
        val txns = listOf(
            exp("a", 12_000, "2026-11-28", "food", "Jollibee"),
            exp("b", 6_800, "2026-11-22", "food", "Mang Inasal"),
            exp("c", 30_000, "2026-11-23", "transport", "Shell"),
            exp("d", 500, "2026-11-01", "mystery", "Unknown thing"),   // unknown category counts as Other
            exp("e", 700, "2026-11-02", null, null),                    // so does no category
            exp("f", 9_000, "2026-10-31", "food", "Last month"),       // another month
            exp("g", 9_000, "2026-11-05", "food", "Theirs", owner = ana),
            exp("h", 9_000, "2026-11-05", "food", "Waiting", status = "inbox"),
            exp("i", 9_000, "2026-11-05", "food", "Deleted", deleted = true),
            exp("j", 9_000, "2026-11-05", "food", "Salary", type = TxnType.INCOME),
            exp("k", 9_000, "2026-11-05", "food", "Move", type = TxnType.TRANSFER),
            exp("l", 0, "2026-11-05", "food", "Not read yet"),
        )
        // Every category on the dashboard: its dropdown adds up to its total.
        for (c in TopCategories.spentByCategory(txns, "2026-11", me)) {
            val rows = TopCategories.expensesIn(txns, "2026-11", me, c.slug)
            assertEquals(c.slug, c.spent, rows.sumOf { it.amount })
        }
        assertEquals(listOf("a", "b"), TopCategories.expensesIn(txns, "2026-11", me, "food").map { it.id })
        assertEquals(listOf("e", "d").sorted(), TopCategories.expensesIn(txns, "2026-11", me, "other").map { it.id }.sorted())
        assertTrue(TopCategories.expensesIn(txns, "2026-11", me, "health").isEmpty())
    }

    @Test
    fun expensesIn_newestFirst_sameDayBiggestFirst_thenById() {
        val txns = listOf(
            exp("old", 100, "2026-11-02"),
            exp("sameSmall", 200, "2026-11-20"),
            exp("sameBig", 900, "2026-11-20"),
            exp("tieB", 300, "2026-11-25"),
            exp("tieA", 300, "2026-11-25"),
        )
        assertEquals(listOf("tieA", "tieB", "sameBig", "sameSmall", "old"), TopCategories.expensesIn(txns, "2026-11", me, "food").map { it.id })
    }

    @Test
    fun categoryExpenses_titleWalletAmountAndDate() {
        val rows = DashboardMath.categoryExpenses(
            listOf(exp("a", 124_500, "2026-11-28", "food", "Jollibee"), exp("b", 6_800, "2026-11-03", "food", null, wallet = "gone")),
            "2026-11", me, "food", wallets,
        )
        val a = rows[0]
        assertEquals("Jollibee", a.title)
        assertEquals("GCash", a.walletName)
        assertEquals("-₱1,245.00", a.amountText)
        assertEquals("28", a.day)
        assertEquals("NOV", a.monthShort)
        assertEquals("Jollibee, -₱1,245.00, GCash, Nov 28", a.description)
        // No merchant: named by the category. A wallet that is gone reads "Wallet".
        assertEquals("Food & Dining", rows[1].title)
        assertEquals("Wallet", rows[1].walletName)
        assertEquals("3", rows[1].day)
    }

    @Test
    fun categoryExpenses_aBlankMerchantFallsBackToTheCategory() {
        val rows = DashboardMath.categoryExpenses(listOf(exp("a", 100, merchant = "   ", category = "groceries")), "2026-11", me, "groceries", wallets)
        assertEquals("Groceries", rows.single().title)
    }

    @Test
    fun expenseCountLine_singularAndPlural() {
        assertEquals("1 expense in November", DashboardMath.expenseCountLine(1, "November"))
        assertEquals("5 expenses in November", DashboardMath.expenseCountLine(5, "November"))
    }

    @Test
    fun categoryToggleLabel_saysWhatPressingDoes() {
        val c = cat("food", 100)
        assertEquals("Show expenses for Food & Dining", DashboardMath.categoryToggleLabel(c, expanded = false))
        assertEquals("Hide expenses for Food & Dining", DashboardMath.categoryToggleLabel(c, expanded = true))
    }

    // ------------------------------------------------------------------ goal celebrations

    @Test
    fun celebration_picksTheFirstReachedGoalNotYetCheeredFor() {
        val store = MapStore()
        val celebrations = GoalCelebrations(store)
        val notYet = progress(id = "a", saved = 10, target = 100, plan = GoalPlan.NoDeadline)
        val done = progress(id = "b", saved = 100, target = 100, plan = GoalPlan.Reached)
        assertNull(celebrations.pending(me, listOf(notYet)))
        assertEquals("b", celebrations.pending(me, listOf(notYet, done))?.goal?.id)

        celebrations.markCelebrated(me, "b")
        assertNull(celebrations.pending(me, listOf(notYet, done)))
    }

    @Test
    fun celebration_isRememberedPerPersonAndPerGoal() {
        val celebrations = GoalCelebrations(MapStore())
        val one = progress(id = "one", saved = 100, target = 100, plan = GoalPlan.Reached)
        val two = progress(id = "two", saved = 100, target = 100, plan = GoalPlan.Reached)
        celebrations.markCelebrated(me, "one")
        assertEquals("two", celebrations.pending(me, listOf(one, two))?.goal?.id)
        assertNotNull(celebrations.pending(ana, listOf(one)))
    }

    @Test
    fun trackFraction_nothingToShowIsEmpty() {
        assertEquals(0f, DashboardMath.trackFraction(0.8f, hasAmount = false), 0.0001f)
    }

    @Test
    fun trackFraction_smallAmountsKeepASliver() {
        assertEquals(0.02f, DashboardMath.trackFraction(0.001f, hasAmount = true), 0.0001f)
        assertEquals(0.02f, DashboardMath.trackFraction(0f, hasAmount = true), 0.0001f)
    }

    @Test
    fun trackFraction_stopsAtFullWidth() {
        assertEquals(1f, DashboardMath.trackFraction(3.5f, hasAmount = true), 0.0001f)
        assertEquals(0.5f, DashboardMath.trackFraction(0.5f, hasAmount = true), 0.0001f)
    }
}
