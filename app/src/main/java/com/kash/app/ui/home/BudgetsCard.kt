package com.kash.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kash.app.ui.components.ButtonStyle
import com.kash.app.ui.components.GlassCard
import com.kash.app.ui.components.KashButton
import com.kash.app.ui.components.Pill
import com.kash.app.ui.components.pressable
import com.kash.app.ui.display
import com.kash.app.ui.icon
import com.kash.app.ui.icons.Lucide
import com.kash.app.ui.theme.Kash
import com.kash.app.ui.theme.KashColors
import com.kash.app.ui.theme.Space
import com.kash.insights.BudgetLevel
import com.kash.insights.BudgetStatus
import com.kash.insights.Budgets
import com.kash.insights.Category
import com.kash.insights.DayBudget
import com.kash.insights.DayPlan
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.kash.parser.Money

/** Which budget the editor is open for. [category] null with [isNew] false = "All spending". */
data class BudgetEdit(val isNew: Boolean, val category: Category? = null, val current: Money? = null)

fun KashColors.forLevel(level: BudgetLevel): Color = when (level) {
    BudgetLevel.GREEN -> positive
    BudgetLevel.ORANGE -> warning
    BudgetLevel.RED, BudgetLevel.OVER -> negative
}

/**
 * The Budgets card on Home. Each budget: how much is used (bar + percent + a word, so it never
 * depends on colour alone), what's spent of the limit, and what can still be spent per day.
 */
@Composable
fun BudgetsCard(
    budgets: List<BudgetStatus>,
    dayBudgets: List<DayBudget>,
    plans: List<DayPlan>,
    hidden: Boolean,
    onEdit: (BudgetEdit) -> Unit,
    onPlan: (DayPlanEdit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Kash.colors
    val today = LocalDate.now()
    val byLine = dayBudgets.associateBy { it.category }
    GlassCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.Target, null, Modifier.size(18.dp), tint = c.accentText)
            Spacer(Modifier.width(Space.s))
            Text("Budgets", style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f).semantics { heading() })
        }
        if (budgets.isEmpty() && plans.isEmpty()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                "Set how much you want to spend this month on things like food or transport, or plan a limit for a single day. Kash keeps the maths right as you go.",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            )
        }

        // Today: each line's limit for today, planned or worked out from the month.
        val todayLines = dayBudgets.filter { it.today.allowance != null }
        if (todayLines.isNotEmpty()) {
            SectionLabel("Today")
            todayLines.forEach { d ->
                TodayRow(d, hidden, onClick = { onPlan(DayPlanEdit(d.category, today, plans.firstOrNull { it.category == d.category && it.date == today }?.amount, d.autoPerDay)) })
            }
        }

        if (budgets.isNotEmpty()) {
            SectionLabel("This month")
            budgets.forEach { s ->
                Spacer(Modifier.height(Space.xs))
                BudgetRow(s, byLine[s.budget.category], hidden, onClick = { onEdit(BudgetEdit(false, s.budget.category, s.budget.limit)) })
            }
        }

        val upcoming = plans.filter { it.date.isAfter(today) }.take(6)
        if (upcoming.isNotEmpty()) {
            SectionLabel("Planned days")
            upcoming.forEach { p ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Space.touch)
                        .pressable({ onPlan(DayPlanEdit(p.category, p.date, p.amount, byLine[p.category]?.autoPerDay)) }, RoundedCornerShape(10.dp), onClickLabel = "Change this day's plan"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Lucide.Calendar, null, Modifier.size(16.dp), tint = c.textMuted)
                    Spacer(Modifier.width(Space.s))
                    Text(dayName(p.date, today), style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.width(96.dp), maxLines = 1)
                    Text(p.category?.label ?: "All spending", style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.amount.display(hidden), style = MaterialTheme.typography.bodyMedium, color = c.text)
                }
            }
        }

        Spacer(Modifier.height(Space.s))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            KashButton(
                "Plan a day", { onPlan(DayPlanEdit(null, today, null, byLine[null]?.autoPerDay, isNew = true)) },
                style = ButtonStyle.SECONDARY, icon = Lucide.Calendar, modifier = Modifier.weight(1f),
            )
            KashButton(
                if (budgets.isEmpty()) "Month budget" else "Add budget", { onEdit(BudgetEdit(true)) },
                style = ButtonStyle.QUIET, icon = Lucide.Plus, modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(Space.m))
    Text(text, style = MaterialTheme.typography.labelLarge, color = Kash.colors.textMuted)
}

private fun dayName(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))
}

/** Today's limit for one line, how much of it is used, and what yesterday's over/under did to the rest. */
@Composable
private fun TodayRow(d: DayBudget, hidden: Boolean, onClick: () -> Unit) {
    val c = Kash.colors
    val t = d.today
    val allowance = t.allowance ?: return
    val level = t.level ?: BudgetLevel.GREEN
    val color = c.forLevel(level)
    val left = t.left ?: Money.ZERO
    val leftText = if (left.cents < 0) "Over by ${(Money.ZERO - left).display(hidden)}" else "${left.display(hidden)} left"
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Space.touch)
            .pressable(onClick, RoundedCornerShape(10.dp), onClickLabel = "Set today's limit for ${d.label}")
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${d.label} today: ${if (hidden) "amounts hidden" else "${t.spent.format()} of ${allowance.format()}"}, ${level.word}. $leftText."
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(d.category?.icon() ?: Lucide.Wallet, null, Modifier.size(16.dp), tint = c.textMuted)
            Spacer(Modifier.width(Space.s))
            Text(d.label, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (t.planned) "Planned" else "From month", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        }
        Spacer(Modifier.height(6.dp))
        LevelBar(t.percent ?: 0, color)
        Spacer(Modifier.height(6.dp))
        Row {
            Text("${t.spent.display(hidden)} of ${allowance.display(hidden)}", style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.weight(1f))
            Text(leftText, style = MaterialTheme.typography.bodySmall, color = if (left.cents < 0) c.negative else c.text)
        }
        // How yesterday changed the other days, so the maths is never a mystery.
        val diff = d.yesterdayDifference
        val auto = d.autoPerDay
        if (diff != null && diff.cents != 0L && auto != null && d.unplannedDays > 0) {
            val over = diff.cents > 0
            val amount = if (over) diff else Money.ZERO - diff
            Spacer(Modifier.height(2.dp))
            Text(
                "Yesterday ${amount.display(hidden)} ${if (over) "over" else "under"}, so days without a plan now get ${auto.display(hidden)} each.",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            )
        }
        if (d.shortfall.isPositive) {
            Spacer(Modifier.height(2.dp))
            Text(
                "Your planned days need ${d.shortfall.display(hidden)} more than is left this month.",
                style = MaterialTheme.typography.bodySmall, color = c.negative,
            )
        }
    }
}

@Composable
private fun LevelBar(percent: Int, color: Color) {
    val c = Kash.colors
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(c.skeleton)) {
        Box(Modifier.fillMaxWidth((percent / 100f).coerceIn(0.02f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
    }
}

@Composable
private fun BudgetRow(s: BudgetStatus, day: DayBudget?, hidden: Boolean, onClick: () -> Unit) {
    val c = Kash.colors
    val color = c.forLevel(s.level)
    val levelIcon = when (s.level) {
        BudgetLevel.GREEN -> Lucide.Check
        BudgetLevel.ORANGE -> Lucide.Percent
        BudgetLevel.RED, BudgetLevel.OVER -> Lucide.TriangleAlert
    }
    val auto = day?.autoPerDay
    val unplanned = day?.unplannedDays ?: 0
    val detail = when {
        s.level == BudgetLevel.OVER -> "Over by ${(Money.ZERO - s.left).display(hidden)}"
        s.daysLeft <= 0 -> "${s.left.display(hidden)} left"
        auto != null && unplanned > 0 ->
            "${auto.display(hidden)} a day for $unplanned day${if (unplanned == 1) "" else "s"}"
        else -> "${s.left.display(hidden)} left"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Space.touch)
            .pressable(onClick, RoundedCornerShape(10.dp), onClickLabel = "Change ${s.budget.label} budget")
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${s.budget.label}: ${s.percent} percent used, ${s.level.word}. " +
                    "${if (hidden) "Amounts hidden" else "${s.spent.format()} of ${s.budget.limit.format()}"}. $detail."
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(s.budget.category?.icon() ?: Lucide.Wallet, null, Modifier.size(16.dp), tint = c.textMuted)
            Spacer(Modifier.width(Space.s))
            Text(s.budget.label, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(levelIcon, null, Modifier.size(14.dp), tint = color)
            Spacer(Modifier.width(4.dp))
            Text("${s.percent}% · ${s.level.word}", style = MaterialTheme.typography.labelMedium, color = c.text)
        }
        Spacer(Modifier.height(6.dp))
        LevelBar(s.percent, color)
        Spacer(Modifier.height(6.dp))
        Row {
            Text(
                "${s.spent.display(hidden)} of ${s.budget.limit.display(hidden)}",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.weight(1f),
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, color = if (s.level == BudgetLevel.OVER) c.negative else c.text)
        }
    }
}

/**
 * Add or change a budget. New: pick a category, then an amount (suggested from last month).
 * Existing: change the amount or remove it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetEditorDialog(
    edit: BudgetEdit,
    taken: Set<Category?>,
    suggestions: Map<Category?, Money>,
    onSave: (Category?, Money) -> Unit,
    onRemove: (Category?) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Kash.colors
    // For a new budget, start with the first category that doesn't have one yet.
    val choices: List<Category?> = (listOf<Category?>(null) + Budgets.budgetable).filter { !edit.isNew || it !in taken }
    var category by remember { mutableStateOf(if (edit.isNew) choices.firstOrNull { it != null } ?: choices.firstOrNull() else edit.category) }
    fun prefill(cat: Category?): String = (if (edit.isNew) suggestions[cat] else edit.current)?.let { m -> (m.cents / 100).toString() } ?: ""
    var text by remember { mutableStateOf(prefill(category)) }
    var touched by remember { mutableStateOf(false) }
    val parsed = Money.parseNumber(text.replace(" ", ""))?.takeIf { it.isPositive }
    val label = category?.label ?: "All spending"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.background,
        title = { Text(if (edit.isNew) "New budget" else "$label budget", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (edit.isNew) {
                    if (choices.isEmpty()) {
                        Text("Every category already has a budget.", style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                    } else {
                        Text("What for?", style = MaterialTheme.typography.labelLarge, color = c.text)
                        Spacer(Modifier.height(Space.xs))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            choices.forEach { cat ->
                                Pill(cat?.label ?: "All spending", category == cat, {
                                    category = cat
                                    if (!touched) text = prefill(cat) // follow the suggestion until the user types
                                })
                            }
                        }
                        Spacer(Modifier.height(Space.m))
                    }
                }
                if (!edit.isNew || choices.isNotEmpty()) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { v -> touched = true; text = v.filter { it.isDigit() || it == ',' }.take(10) },
                        label = { Text("$label, per month (KSh)") },
                        singleLine = true,
                        isError = text.isNotEmpty() && parsed == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val hint = suggestions[category]?.let { "Last month you spent about ${it.format()} on ${label.lowercase()}." }
                    if (hint != null) {
                        Spacer(Modifier.height(Space.xxs))
                        Text(hint, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                    }
                    if (!edit.isNew) {
                        Spacer(Modifier.height(Space.s))
                        KashButton("Remove this budget", { onRemove(edit.category) }, style = ButtonStyle.QUIET, icon = Lucide.Trash2)
                    }
                }
            }
        },
        confirmButton = {
            KashButton("Save", { parsed?.let { onSave(category, it) } }, enabled = parsed != null && (!edit.isNew || choices.isNotEmpty()))
        },
        dismissButton = { KashButton("Cancel", onDismiss, style = ButtonStyle.QUIET) },
    )
}

/** Which day plan the editor is open for. [autoPerDay] is what the day gets without a plan, for the hint. */
data class DayPlanEdit(
    val category: Category?,
    val date: LocalDate,
    val current: Money?,
    val autoPerDay: Money?,
    val isNew: Boolean = false,
)

/**
 * Set a limit for one specific day: all spending or one category, today or any of the next 30 days.
 * The other days of the month adjust automatically.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayPlanDialog(
    edit: DayPlanEdit,
    plans: List<DayPlan>,
    onSave: (Category?, LocalDate, Money) -> Unit,
    onRemove: (Category?, LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Kash.colors
    val today = LocalDate.now()
    var category by remember { mutableStateOf(edit.category) }
    var date by remember { mutableStateOf(edit.date) }
    fun existing(cat: Category?, d: LocalDate) = plans.firstOrNull { it.category == cat && it.date == d }?.amount
    var text by remember { mutableStateOf((edit.current ?: existing(edit.category, edit.date))?.let { (it.cents / 100).toString() } ?: "") }
    val parsed = Money.parseNumber(text.replace(" ", ""))?.takeIf { it.isPositive }
    val current = existing(category, date)
    val label = category?.label ?: "All spending"
    val days = (0L..30L).map { today.plusDays(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.background,
        title = { Text("Plan a day", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("For", style = MaterialTheme.typography.labelLarge, color = c.text)
                Spacer(Modifier.height(Space.xs))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    (listOf<Category?>(null) + Budgets.budgetable).forEach { cat ->
                        Pill(cat?.label ?: "All spending", category == cat, {
                            category = cat
                            existing(cat, date)?.let { text = (it.cents / 100).toString() }
                        })
                    }
                }
                Spacer(Modifier.height(Space.m))
                Text("Day", style = MaterialTheme.typography.labelLarge, color = c.text)
                Spacer(Modifier.height(Space.xs))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    items(days.size) { i ->
                        val d = days[i]
                        Pill(dayName(d, today), date == d, {
                            date = d
                            existing(category, d)?.let { text = (it.cents / 100).toString() }
                        })
                    }
                }
                Spacer(Modifier.height(Space.m))
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() || it == ',' }.take(10) },
                    label = { Text("$label on ${dayName(date, today).lowercase().replaceFirstChar { it.uppercase() }} (KSh)") },
                    singleLine = true,
                    isError = text.isNotEmpty() && parsed == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.xxs))
                Text(
                    if (category == edit.category && edit.autoPerDay != null)
                        "Without a plan this day gets about ${edit.autoPerDay.format()}. The other days of the month adjust to whatever you set."
                    else "The other days of the month adjust to whatever you set.",
                    style = MaterialTheme.typography.bodySmall, color = c.textMuted,
                )
                if (current != null) {
                    Spacer(Modifier.height(Space.s))
                    KashButton("Remove this day's plan", { onRemove(category, date) }, style = ButtonStyle.QUIET, icon = Lucide.Trash2)
                }
            }
        },
        confirmButton = { KashButton("Save", { parsed?.let { onSave(category, date, it) } }, enabled = parsed != null) },
        dismissButton = { KashButton("Cancel", onDismiss, style = ButtonStyle.QUIET) },
    )
}
