package com.kash.app.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.kash.parser.Money
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kash.app.data.AccountCard
import androidx.compose.runtime.setValue
import com.kash.app.data.Question
import com.kash.app.ui.common.TxRow
import com.kash.app.ui.components.ButtonStyle
import com.kash.app.ui.components.EmptyState
import com.kash.app.ui.components.GlassCard
import com.kash.app.ui.components.KashButton
import com.kash.app.ui.components.Notice
import com.kash.app.ui.components.Pill
import com.kash.app.ui.components.Skeleton
import com.kash.app.ui.components.SkeletonRow
import com.kash.app.ui.components.Tone
import com.kash.app.ui.components.pressable
import com.kash.app.ui.components.rememberShowLoading
import com.kash.app.ui.display
import com.kash.app.ui.icon
import com.kash.app.ui.icons.Lucide
import com.kash.app.ui.spoken
import com.kash.app.ui.theme.Kash
import com.kash.app.ui.theme.Space
import com.kash.insights.Category
import com.kash.insights.OUTGOING_CATEGORIES
import com.kash.insights.SafeToSpend
import com.kash.parser.Provider
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    hidden: Boolean,
    onToggleHidden: () -> Unit,
    onSeeAll: () -> Unit,
    onRequestSms: () -> Unit,
    snackbar: SnackbarHostState,
    contentPadding: PaddingValues,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    var editing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<AccountCard?>(null) }
    editing?.let { acct ->
        SetBalanceDialog(
            acct,
            onDismiss = { editing = null },
            onSave = { m -> acct.provider?.let { vm.setBalance(it, m) }; editing = null },
            onStopTracking = { acct.provider?.let { vm.stopTracking(it) }; editing = null },
        )
    }
    var renaming by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<AccountCard?>(null) }
    renaming?.let { acct ->
        RenameAccountDialog(acct, onDismiss = { renaming = null }, onSave = { n -> vm.renameAccount(acct.id, n); renaming = null })
    }
    var budgetEdit by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<BudgetEdit?>(null) }
    budgetEdit?.let { e ->
        BudgetEditorDialog(
            edit = e,
            taken = ui.budgets.map { it.budget.category }.toSet(),
            suggestions = ui.budgetSuggestions,
            onSave = { cat, m -> vm.setBudget(cat, m); budgetEdit = null },
            onRemove = { cat -> vm.removeBudget(cat); budgetEdit = null },
            onDismiss = { budgetEdit = null },
        )
    }
    var planEdit by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<DayPlanEdit?>(null) }
    planEdit?.let { e ->
        DayPlanDialog(
            edit = e,
            plans = ui.dayPlans,
            onSave = { cat, date, m -> vm.setDayPlan(cat, date, m); planEdit = null },
            onRemove = { cat, date -> vm.removeDayPlan(cat, date); planEdit = null },
            onDismiss = { planEdit = null },
        )
    }
    val showSkeleton = rememberShowLoading(!ui.ready)

    LazyColumn(
        contentPadding = PaddingValues(
            start = Space.screen, end = Space.screen,
            top = contentPadding.calculateTopPadding() + Space.s,
            bottom = contentPadding.calculateBottomPadding() + Space.l,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        item(key = "header") { Header(ui, hidden, onToggleHidden, showSkeleton) }

        if (!ui.ready) {
            if (showSkeleton) items(4) { SkeletonRow() }
            return@LazyColumn
        }

        if (!ui.smsAccess) {
            item(key = "no-access") {
                EmptyState(
                    Lucide.Lock,
                    "Kash can't see your messages yet",
                    "Allow access to your SMS and Kash will build your balances and spending from your M-Pesa and bank messages. Everything stays on this phone.",
                    actionLabel = "Allow access",
                    onAction = onRequestSms,
                )
            }
            return@LazyColumn
        }

        if (!ui.hasData) {
            item(key = "no-data") {
                EmptyState(
                    Lucide.Inbox,
                    "No money messages found yet",
                    "Kash looked through the last 6 months of messages and found no M-Pesa or bank transactions. New ones will appear here as they arrive.",
                )
            }
            return@LazyColumn
        }

        ui.safe?.let { safe -> item(key = "safe") { SafeToSpendCard(safe, ui, hidden) } }

        if (ui.accounts.isNotEmpty() || ui.savingsTotal.isPositive) {
            item(key = "accounts") { Accounts(ui.accounts, ui.savingsTotal, hidden, onSetBalance = { editing = it }, onRename = { renaming = it }) }
        }

        // Budgets: only when switched on in Settings.
        if (ui.budgetsOn) {
            item(key = "budgets") { BudgetsCard(ui.budgets, ui.dayBudgets, ui.dayPlans, hidden, onEdit = { budgetEdit = it }, onPlan = { planEdit = it }, modifier = Modifier.animateItem()) }
        }

        ui.ownAccountQuestions.forEach { q ->
            item(key = "own-" + q.key) {
                GlassCard(strong = true, modifier = Modifier.animateItem()) {
                    Text(
                        if (q.intoBank) "You sent ${q.example.display(hidden)} from M-Pesa to ${q.what}. Is that your own account?"
                        else "You received ${q.example.display(hidden)} on M-Pesa from ${q.bank.displayName}. Did it come from your own ${q.bank.displayName} account?",
                        style = MaterialTheme.typography.bodyLarge, color = Kash.colors.text,
                    )
                    Spacer(Modifier.height(Space.xxs))
                    Text(
                        "If yes, Kash moves your ${q.bank.displayName} balance with these and doesn't count them as spending or income.",
                        style = MaterialTheme.typography.bodySmall, color = Kash.colors.textMuted,
                    )
                    Spacer(Modifier.height(Space.s))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        KashButton("Yes, it's mine", { vm.answerOwnAccount(q.key, true) }, Modifier.weight(1f), icon = Lucide.Check)
                        KashButton("No", { vm.answerOwnAccount(q.key, false) }, style = ButtonStyle.QUIET)
                    }
                }
            }
        }

        ui.senderQuestions.forEach { q ->
            item(key = "sender-" + q.sender) {
                GlassCard(strong = true, modifier = Modifier.animateItem()) {
                    Text(
                        "Messages from \"${q.sender}\" look like ${q.provider.displayName} (for example ${q.example.display(hidden)}). Is this your bank?",
                        style = MaterialTheme.typography.bodyLarge, color = Kash.colors.text,
                    )
                    Spacer(Modifier.height(Space.s))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        KashButton("Yes, it's my bank", { vm.answerSender(q, true) }, Modifier.weight(1f), icon = Lucide.Check)
                        KashButton("No", { vm.answerSender(q, false) }, style = ButtonStyle.QUIET)
                    }
                }
            }
        }

        ui.scams.firstOrNull()?.let { s ->
            item(key = "scam") {
                Notice(
                    "Possible scam from ${s.sender}: ${s.reasons.first().explanation.lowercase()}. Kash didn't count it as money.",
                    tone = Tone.ERROR,
                    modifier = Modifier.animateItem(),
                )
            }
        }
        ui.gaps.firstOrNull()?.let { g ->
            item(key = "gap") {
                Notice(
                    "${g.amount.display(hidden).removePrefix("−")} left your ${g.account} with no message on this phone explaining it. Usually a deleted SMS, or a charge sent without a message.",
                    tone = Tone.WARNING,
                    modifier = Modifier.animateItem(),
                )
            }
        }

        if (ui.questions.isNotEmpty()) {
            item(key = "q-title") { SectionTitle("Help Kash sort these") }
            items(ui.questions, key = { "q-" + it.txId }) { q ->
                QuestionCard(q, onAnswer = { vm.answer(q, it) }, modifier = Modifier.animateItem())
            }
        } else {
            // All caught up: a line about money, new every day.
            item(key = "quote") { QuoteCard(ui.quote, Modifier.animateItem()) }
        }

        // Older unsorted payments stay unsorted unless the user chooses to deal with them.
        if (ui.olderQuestions.isNotEmpty()) {
            item(key = "older-toggle") {
                val n = ui.olderQuestions.size
                KashButton(
                    if (ui.showOlder) "Done sorting older payments" else "Sort older payments ($n)",
                    { vm.setShowOlder(!ui.showOlder) },
                    style = ButtonStyle.QUIET,
                    icon = if (ui.showOlder) Lucide.Check else Lucide.History,
                    modifier = Modifier.animateItem(),
                )
            }
            if (ui.showOlder) {
                items(ui.olderQuestions, key = { "oq-" + it.txId }) { q ->
                    QuestionCard(q, onAnswer = { vm.answer(q, it) }, modifier = Modifier.animateItem(), showDate = true)
                }
            }
        }

        item(key = "recent-title") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Recent", Modifier.weight(1f))
                if (ui.recent.isNotEmpty()) KashButton("See all", onSeeAll, style = ButtonStyle.QUIET, icon = Lucide.ChevronRight)
            }
        }
        if (ui.recent.isNotEmpty()) {
            item(key = "recent") {
                GlassCard(contentPadding = PaddingValues(horizontal = Space.m, vertical = Space.xs)) {
                    ui.recent.forEach { TxRow(it, hidden) }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = Kash.colors.text,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun Header(ui: HomeUi, hidden: Boolean, onToggleHidden: () -> Unit, loading: Boolean) {
    val c = Kash.colors
    val ink = c.onAccent
    // "Your money": the one big number, on the accent, with the last 7 days underneath.
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.accent)
            .padding(start = Space.l, end = Space.s, top = Space.s, bottom = Space.m),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your money", style = MaterialTheme.typography.labelLarge, color = ink, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(Space.touch).pressable(onToggleHidden, CircleShape, onClickLabel = if (hidden) "Show amounts" else "Hide amounts"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (hidden) Lucide.Eye else Lucide.EyeOff, if (hidden) "Show amounts" else "Hide amounts", tint = ink, modifier = Modifier.size(20.dp))
            }
        }
        if (loading) {
            Skeleton(Modifier.width(200.dp).height(44.dp))
        } else {
            val full = if (ui.ready && ui.hasData) ui.netWorth.display(hidden) else "—"
            val dot = full.lastIndexOf('.')
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    append(if (dot > 0) full.substring(0, dot) else full)
                    if (dot > 0) withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold)) { append(full.substring(dot)) }
                },
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.03).em),
                color = ink,
                maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "Your money " + ui.netWorth.spoken(hidden) },
            )
        }
        ui.weekChange?.takeIf { ui.ready && ui.hasData }?.let { diff ->
            val less = diff.cents < 0
            val amount = if (less) Money.ZERO - diff else diff
            Spacer(Modifier.height(Space.xs))
            Text(
                if (diff.cents == 0L) "Same spending as last week"
                else "${amount.display(hidden)} ${if (less) "less" else "more"} spent than last week",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = ink,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(ink.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        if (ui.ready && ui.hasData && ui.week.isNotEmpty()) {
            Spacer(Modifier.height(Space.m))
            WeekBars(ui.week, hidden, ink, Modifier.padding(end = Space.s))
        }
    }
}

/** Last 7 days as small bars, today solid. Amounts are read out for screen readers. */
@Composable
private fun WeekBars(week: List<Pair<java.time.LocalDate, Money>>, hidden: Boolean, ink: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val max = week.maxOf { it.second.cents }.coerceAtLeast(1)
    val dayFmt = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Spending, last 7 days: " + week.joinToString(", ") { (d, m) -> "${d.format(dayFmt)} ${m.spoken(hidden)}" }
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        week.forEachIndexed { i, (day, amount) ->
            val today = i == week.lastIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((56f * amount.cents / max).coerceAtLeast(4f).dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(if (today) ink else ink.copy(alpha = 0.28f)),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(day.format(dayFmt), style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (today) FontWeight.Bold else FontWeight.Medium), color = ink)
            }
        }
    }
}

@Composable
private fun SafeToSpendCard(safe: SafeToSpend.Result, ui: HomeUi, hidden: Boolean) {
    val c = Kash.colors
    val until = ui.nextIncome?.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)) ?: ""
    val short = safe.status == SafeToSpend.Status.SHORT
    val leftFraction = if (safe.perDay.cents <= 0) 0f else (safe.leftToday.cents.toFloat() / safe.perDay.cents).coerceIn(0f, 1f)
    GlassCard(strong = true, modifier = Modifier.animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Safe to spend today", style = MaterialTheme.typography.labelLarge, color = c.textMuted)
                if (short) {
                    Text("Money is short until $until", style = MaterialTheme.typography.headlineSmall, color = c.text)
                } else if (safe.leftToday.cents >= 0) {
                    Text(
                        androidx.compose.ui.text.buildAnnotatedString {
                            append(safe.leftToday.display(hidden))
                            withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.textMuted)) {
                                append("  left of ${safe.perDay.display(hidden)}")
                            }
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold),
                        color = c.text,
                    )
                } else {
                    Text("${(Money.ZERO - safe.leftToday).display(hidden)} over today", style = MaterialTheme.typography.headlineSmall, color = c.negative)
                }
            }
            if (!short) {
                // Ring: how much of today's amount is left.
                val ringColor = if (safe.leftToday.cents < 0) c.negative else c.accent
                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.size(56.dp)) {
                        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 7.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        val inset = 3.5.dp.toPx()
                        val box = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset)
                        val at = androidx.compose.ui.geometry.Offset(inset, inset)
                        drawArc(c.skeleton, 0f, 360f, false, at, box, style = stroke)
                        if (leftFraction > 0f) drawArc(ringColor, -90f, 360f * leftFraction, false, at, box, style = stroke)
                    }
                    Text("${(leftFraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = c.text)
                }
            }
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            "${safe.perDay.display(hidden)} a day until $until" +
                (if (ui.fuliza.isPositive) " · includes ${ui.fuliza.display(hidden)} Fuliza owed" else "") +
                ". Assumes your next money arrives on $until.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
        )
    }
}

@Composable
private fun Accounts(
    accounts: List<AccountCard>,
    savings: com.kash.parser.Money,
    hidden: Boolean,
    onSetBalance: (AccountCard) -> Unit,
    onRename: (AccountCard) -> Unit = {},
) {
    val c = Kash.colors
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        items(accounts, key = { it.id }) { a ->
            val real = a.realBalance
            val isBank = a.provider?.isBank == true
            AccountTile(
                if (a.provider?.isMobileMoney == true) Lucide.Smartphone else Lucide.Landmark,
                a.name,
                real?.display(hidden) ?: "Set balance",
                negative = real != null && real.cents < 0,
                note = when {
                    a.owed.isPositive -> "Fuliza owed ${a.owed.display(hidden)}"
                    real == null -> "Messages don't state it"
                    a.estimated -> "Estimated · tap to correct"
                    else -> null
                },
                // Banks: set the balance. One of two M-Pesa lines: give it a name.
                onClick = when {
                    isBank -> ({ onSetBalance(a) })
                    a.id.contains('#') -> ({ onRename(a) })
                    else -> null
                },
            )
        }
        if (savings.isPositive) item(key = "savings") { AccountTile(Lucide.PiggyBank, "Savings", savings.display(hidden)) }
    }
}

@Composable
private fun AccountTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    name: String,
    amount: String,
    negative: Boolean = false,
    note: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = Kash.colors
    GlassCard(
        modifier = Modifier.widthIn(min = 160.dp),
        contentPadding = PaddingValues(Space.m),
        onClick = onClick,
        onClickLabel = if (onClick != null) "Set $name balance" else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(16.dp), tint = c.textMuted)
            Spacer(Modifier.width(6.dp))
            Text(name, style = MaterialTheme.typography.labelMedium, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(Space.xs))
        Text(amount, style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold), color = if (negative) c.negative else c.text, maxLines = 1)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionCard(q: Question, onAnswer: (Category) -> Unit, modifier: Modifier = Modifier, showDate: Boolean = false) {
    val c = Kash.colors
    var showAll by androidx.compose.runtime.saveable.rememberSaveable(q.txId) { androidx.compose.runtime.mutableStateOf(false) }
    GlassCard(strong = true, modifier = modifier.animateContentSize()) {
        if (showDate && q.at != null) {
            Text(q.at.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
            Spacer(Modifier.height(Space.xxs))
        }
        Text(q.prompt, style = MaterialTheme.typography.bodyLarge, color = c.text)
        Spacer(Modifier.height(Space.s))
        // Wraps onto a second line at large font sizes instead of overflowing.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            if (!showAll) {
                q.choices.filter { it != Category.OTHER }.forEach { cat ->
                    Pill(cat.label, selected = false, onClick = { onAnswer(cat) }, icon = cat.icon())
                }
                // "Other…" opens the full list instead of filing it as "Other".
                Pill("Other…", selected = false, onClick = { showAll = true }, icon = Lucide.Ellipsis)
            } else {
                OUTGOING_CATEGORIES.forEach { cat ->
                    Pill(cat.label, selected = false, onClick = { onAnswer(cat) }, icon = cat.icon())
                }
            }
        }
    }
}


/** The daily money line: big and calm, filling the space when there's nothing to sort. */
@Composable
private fun QuoteCard(quote: DailyQuote, modifier: Modifier = Modifier) {
    val c = Kash.colors
    GlassCard(strong = true, modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(Space.l)) {
        Icon(Lucide.Quote, null, Modifier.size(24.dp), tint = c.accent)
        Spacer(Modifier.height(Space.s))
        Text(quote.text, style = MaterialTheme.typography.headlineSmall, color = c.text)
        quote.meaning?.let {
            Spacer(Modifier.height(Space.xs))
            Text(it, style = MaterialTheme.typography.bodyLarge, color = c.textMuted)
        }
        Spacer(Modifier.height(Space.m))
        Text(quote.source, style = MaterialTheme.typography.labelMedium, color = c.textMuted)
        Text("You're all caught up", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
    }
}

/** For banks whose messages don't state a balance: enter it once; Kash keeps it up to date after that. */
@Composable
private fun SetBalanceDialog(
    account: AccountCard,
    onDismiss: () -> Unit,
    onSave: (com.kash.parser.Money) -> Unit,
    onStopTracking: () -> Unit,
) {
    val c = Kash.colors
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val parsed = com.kash.parser.Money.parseNumber(text.replace(" ", ""))
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.background,
        title = { Text("${account.name} balance", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column {
                Text(
                    "Check your balance in the ${account.name} app or USSD, and enter it here. Kash keeps it up to date from your messages after that.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textMuted,
                )
                Spacer(Modifier.height(Space.m))
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(14) },
                    label = { Text("Balance in KSh") },
                    singleLine = true,
                    isError = text.isNotEmpty() && parsed == null,
                    supportingText = { if (text.isNotEmpty() && parsed == null) Text("Enter an amount like 12,500 or 12500.50") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                )
                Spacer(Modifier.height(Space.s))
                // Not your bank (e.g. a one-off message)? Remove it; it can be brought back in Settings.
                KashButton("Stop tracking ${account.name}", onStopTracking, style = ButtonStyle.QUIET, icon = Lucide.EyeOff)
            }
        },
        confirmButton = { KashButton("Save", { parsed?.let(onSave) }, enabled = parsed != null) },
        dismissButton = { KashButton("Cancel", onDismiss, style = ButtonStyle.QUIET) },
    )
}

/** Name one of two M-Pesa lines (e.g. "Personal", "Biz line"). Blank goes back to "M-Pesa · Line 1". */
@Composable
private fun RenameAccountDialog(account: AccountCard, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    val c = Kash.colors
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(account.name) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.background,
        title = { Text("Name this line", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column {
                Text(
                    "Your phone has two M-Pesa lines. A name makes it easy to tell them apart.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textMuted,
                )
                Spacer(Modifier.height(Space.m))
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(30) },
                    label = { Text("Name") },
                    singleLine = true,
                )
            }
        },
        confirmButton = { KashButton("Save", { onSave(text) }) },
        dismissButton = { KashButton("Cancel", onDismiss, style = ButtonStyle.QUIET) },
    )
}
