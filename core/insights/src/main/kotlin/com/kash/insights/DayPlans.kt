package com.kash.insights

import com.kash.parser.Money
import java.time.LocalDate
import java.time.YearMonth

/** A limit for one specific day: all spending ([category] null) or one category. */
data class DayPlan(val category: Category?, val date: LocalDate, val amount: Money)

/** One day against its limit. */
data class DayStatus(
    val date: LocalDate,
    /** The day's limit: the planned amount, or the automatic share of the monthly budget. Null = no limit. */
    val allowance: Money?,
    val planned: Boolean,
    val spent: Money,
) {
    val left: Money? get() = allowance?.let { it - spent }
    /** Whole percent of the limit used; above 100 means over. Null when there's no limit. */
    val percent: Int? get() {
        val a = allowance ?: return null
        if (!a.isPositive) return if (spent.isPositive) 101 else 0
        val p = ((spent.cents.toDouble() / a.cents) * 100).toInt()
        return if (p == 100 && spent.cents > a.cents) 101 else p
    }
    val level: BudgetLevel? get() = percent?.let { Budgets.level(it) }
}

/**
 * Today's picture for one budget line (all spending, or a category), with the day-by-day maths:
 *
 *   left at the start of today = monthly limit − spent on earlier days this month
 *   set aside                  = planned amounts for today and the days after
 *   each unplanned day         = (left at start of today − set aside) ÷ unplanned days left
 *
 * So spending more than a day's limit leaves less for the remaining unplanned days, and spending
 * less leaves more. Planned days keep the amount the user chose. The figure for today stays the
 * same all day (it doesn't shrink as you spend today); the change shows up from tomorrow.
 */
data class DayBudget(
    val category: Category?,
    val today: DayStatus,
    val yesterday: DayStatus?,
    /** Share for each day without its own plan (needs a monthly budget). */
    val autoPerDay: Money?,
    /** Days left this month (today included) that use [autoPerDay]. */
    val unplannedDays: Int,
    /** Plans after today, soonest first. */
    val upcoming: List<DayPlan>,
    /** How much the planned days need beyond what's left of the monthly budget. */
    val shortfall: Money,
    /** Yesterday's spending minus yesterday's limit: positive = over, negative = under. */
    val yesterdayDifference: Money?,
) {
    val label: String get() = category?.label ?: "All spending"
}

object DayPlans {

    /** What counts as spending on [date] for [category] (null = everything), same rules as the monthly report. */
    fun spentOn(entries: List<ReportEntry>, category: Category?, date: LocalDate): Money {
        val lines = entries.filter { it.date == date && !it.incoming && it.category?.isSpending != false }
        val total = when (category) {
            null -> lines.sumOf { it.amount.cents + it.fee.cents }
            Category.FEES -> lines.filter { it.category == Category.FEES }.sumOf { it.amount.cents } + entries.filter { it.date == date }.sumOf { it.fee.cents }
            else -> lines.filter { it.category == category }.sumOf { it.amount.cents }
        }
        return Money(total)
    }

    /** The day's limit and the unplanned-day share, worked out as of the start of [date]. */
    private fun limitsAt(
        date: LocalDate,
        monthly: Money?,
        plans: Map<LocalDate, Money>,
        entries: List<ReportEntry>,
        category: Category?,
    ): Triple<Money?, Money?, Pair<Int, Money>> {
        val month = YearMonth.from(date)
        val planned = plans[date]
        if (monthly == null) return Triple(planned, null, 0 to Money.ZERO)
        val spentBefore = (1 until date.dayOfMonth).sumOf { spentOn(entries, category, month.atDay(it)).cents }
        val leftAtStart = monthly.cents - spentBefore
        val rest = (date.dayOfMonth..month.lengthOfMonth()).map { month.atDay(it) }
        val setAside = rest.sumOf { plans[it]?.cents ?: 0 }
        val unplanned = rest.count { it !in plans }
        val available = leftAtStart - setAside
        val shortfall = Money(maxOf(0, -available))
        val auto = if (unplanned == 0) null else Money(maxOf(0, available) / unplanned / 100 * 100)
        return Triple(planned ?: auto, auto, unplanned to shortfall)
    }

    fun status(
        category: Category?,
        monthly: Money?,
        plans: List<DayPlan>,
        entries: List<ReportEntry>,
        today: LocalDate,
    ): DayBudget {
        val mine = plans.filter { it.category == category && YearMonth.from(it.date) == YearMonth.from(today) }
            .associate { it.date to it.amount }
        val (allowance, auto, rest) = limitsAt(today, monthly, mine, entries, category)
        val todayStatus = DayStatus(today, allowance, today in mine, spentOn(entries, category, today))

        val y = today.minusDays(1)
        val yesterday = if (YearMonth.from(y) != YearMonth.from(today)) null else {
            val (yAllowance, _, _) = limitsAt(y, monthly, mine, entries, category)
            DayStatus(y, yAllowance, y in mine, spentOn(entries, category, y))
        }
        val upcoming = plans.filter { it.category == category && it.date.isAfter(today) }.sortedBy { it.date }
        return DayBudget(
            category = category,
            today = todayStatus,
            yesterday = yesterday,
            autoPerDay = auto,
            unplannedDays = rest.first,
            upcoming = upcoming,
            shortfall = rest.second,
            yesterdayDifference = yesterday?.allowance?.let { yesterday.spent - it },
        )
    }

    /** Lines to show: every monthly budget, plus anything with a plan this month or later. */
    fun lines(budgets: List<Budget>, plans: List<DayPlan>, today: LocalDate): List<Category?> =
        (budgets.map { it.category } + plans.filter { !it.date.isBefore(YearMonth.from(today).atDay(1)) }.map { it.category })
            .distinct()
            .sortedBy { it?.ordinal ?: -1 }

    /** A one-off heads-up the first time today's spending goes over today's limit. */
    fun overToday(d: DayBudget, alreadySent: Set<String>): BudgetAlert? {
        val left = d.today.left ?: return null
        if (left.cents >= 0) return null
        val key = "${d.today.date}:${d.category?.name ?: "ALL"}:day"
        if (key in alreadySent) return null
        return BudgetAlert(
            key,
            "${d.label}: over today's limit",
            "Spent ${d.today.spent.format()} of ${d.today.allowance!!.format()} today. " +
                if (d.autoPerDay != null) "The rest of the month adjusts from tomorrow." else "",
        )
    }
}
