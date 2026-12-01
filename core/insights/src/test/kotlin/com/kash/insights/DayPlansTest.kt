package com.kash.insights

import com.kash.parser.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DayPlansTest {
    private fun k(s: String) = Money.parseNumber(s)!!
    private fun d(day: Int) = LocalDate.of(2026, 12, day)
    private fun spend(day: Int, amt: String, cat: Category = Category.FOOD, fee: String = "0") =
        ReportEntry(d(day), k(amt), k(fee), false, cat, "X")

    // December: 31 days. Monthly all-spending budget 31,000 -> 1,000 a day if nothing is planned.
    private val month = k("31,000")

    @Test fun evenShareWhenNothingPlanned() {
        val s = DayPlans.status(null, month, emptyList(), emptyList(), d(1))
        assertEquals(k("1,000"), s.autoPerDay)
        assertEquals(k("1,000"), s.today.allowance)
        assertEquals(31, s.unplannedDays)
    }

    @Test fun plannedDaysAreSetAsideFirst() {
        // Today 800, tomorrow 1,000 (the example). Other 29 days share 31,000 - 1,800.
        val plans = listOf(DayPlan(null, d(1), k("800")), DayPlan(null, d(2), k("1,000")))
        val s = DayPlans.status(null, month, plans, emptyList(), d(1))
        assertEquals(k("800"), s.today.allowance)
        assertTrue(s.today.planned)
        assertEquals(29, s.unplannedDays)
        assertEquals(k("1,006"), s.autoPerDay) // 29,200 / 29 = 1,006.89 -> 1,006
        assertEquals(listOf(d(2)), s.upcoming.map { it.date })
    }

    @Test fun overspendingLeavesLessForTheRest() {
        // Day 1 limit was 1,000; spent 1,600 (600 over). From day 2: 29,400 over 30 days = 980.
        val s = DayPlans.status(null, month, emptyList(), listOf(spend(1, "1,600")), d(2))
        assertEquals(k("980"), s.autoPerDay)
        assertEquals(k("1,000"), s.yesterday!!.allowance)
        assertEquals(k("600"), s.yesterdayDifference)
    }

    @Test fun underspendingLeavesMore() {
        val s = DayPlans.status(null, month, emptyList(), listOf(spend(1, "400")), d(2))
        assertEquals(k("1,020"), s.autoPerDay) // 30,600 / 30
        assertEquals(Money.ZERO - k("600"), s.yesterdayDifference)
    }

    @Test fun todayLimitDoesNotShrinkWhileSpendingToday() {
        val s = DayPlans.status(null, month, emptyList(), listOf(spend(1, "300")), d(1))
        assertEquals(k("1,000"), s.today.allowance)
        assertEquals(k("700"), s.today.left)
        assertEquals(30, s.today.percent)
        assertEquals(BudgetLevel.GREEN, s.today.level)
    }

    @Test fun plannedDayKeepsItsAmountEvenAfterOverspending() {
        val plans = listOf(DayPlan(null, d(3), k("1,000")))
        val s = DayPlans.status(null, month, plans, listOf(spend(1, "5,000"), spend(2, "5,000")), d(3))
        assertEquals(k("1,000"), s.today.allowance)
        // 21,000 left, 1,000 set aside, 28 unplanned days (4..31): 20,000/28 = 714
        assertEquals(k("714"), s.autoPerDay)
    }

    @Test fun shortfallWhenPlansNeedMoreThanIsLeft() {
        val plans = listOf(DayPlan(null, d(30), k("3,000")), DayPlan(null, d(31), k("3,000")))
        val s = DayPlans.status(null, month, plans, listOf(spend(1, "27,000")), d(29))
        // 4,000 left, 6,000 planned: 2,000 short, unplanned day 29 gets nothing.
        assertEquals(k("2,000"), s.shortfall)
        assertEquals(Money.ZERO, s.autoPerDay)
    }

    @Test fun categoryDayPlanWithoutMonthlyBudget() {
        val plans = listOf(DayPlan(Category.FOOD, d(5), k("500")))
        val s = DayPlans.status(Category.FOOD, null, plans, listOf(spend(5, "650"), spend(5, "200", Category.FUEL_TRANSPORT)), d(5))
        assertEquals(k("500"), s.today.allowance)
        assertEquals(k("650"), s.today.spent) // transport not counted for food
        assertEquals(BudgetLevel.OVER, s.today.level)
        assertNull(s.autoPerDay)
        assertEquals("2026-12-05:FOOD:day", DayPlans.overToday(s, emptySet())!!.key)
        assertNull(DayPlans.overToday(s, setOf("2026-12-05:FOOD:day")))
    }

    @Test fun allSpendingCountsFees() {
        assertEquals(k("1,030"), DayPlans.spentOn(listOf(spend(1, "1,000", fee = "30")), null, d(1)))
        assertEquals(k("30"), DayPlans.spentOn(listOf(spend(1, "1,000", fee = "30")), Category.FEES, d(1)))
    }

    @Test fun linesIncludeBudgetsAndPlans() {
        val lines = DayPlans.lines(
            listOf(Budget(Category.FOOD, k("9,000"))),
            listOf(DayPlan(null, d(2), k("800")), DayPlan(Category.GOING_OUT, LocalDate.of(2026, 11, 3), k("100"))),
            d(1),
        )
        assertEquals(listOf<Category?>(null, Category.FOOD), lines) // November plan is old
    }
}
