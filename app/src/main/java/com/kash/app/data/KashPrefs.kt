package com.kash.app.data

import android.content.Context
import com.kash.app.security.SecureStore
import com.kash.parser.Money
import com.kash.parser.Provider
import java.time.LocalDateTime

/**
 * Small choices that change how messages are read, all kept encrypted:
 *  - sender IDs the user confirmed as their bank (or said are not),
 *  - accounts the user removed,
 *  - balances the user typed in for accounts whose messages never state one.
 * Values saved by older (unencrypted) versions are moved in once and the old file deleted.
 */
class KashPrefs(context: Context) {
    private val store = SecureStore(context, "prefs")

    init {
        SecureStore.migrate(context, "kash_prefs") { old ->
            old.forEach { (k, v) ->
                @Suppress("UNCHECKED_CAST")
                when (v) {
                    is String -> store.putString(k, v)
                    is Long -> store.putLong(k, v)
                    is Set<*> -> store.putStringSet(k, (v as Set<String>))
                }
            }
        }
    }

    fun confirmedSenders(): Map<String, Provider> =
        store.getStringSet("confirmed_senders").mapNotNull { e ->
            val (sender, provider) = e.split('|').takeIf { it.size == 2 } ?: return@mapNotNull null
            runCatching { sender to Provider.valueOf(provider) }.getOrNull()
        }.toMap()

    fun rejectedSenders(): Set<String> = store.getStringSet("rejected_senders")

    fun confirmSender(sender: String, provider: Provider) =
        store.putStringSet("confirmed_senders", store.getStringSet("confirmed_senders") + "$sender|${provider.name}")

    fun rejectSender(sender: String) = store.putStringSet("rejected_senders", rejectedSenders() + sender)

    /** Accounts the user removed: their messages are ignored completely. */
    fun ignoredProviders(): Set<Provider> =
        store.getStringSet("ignored_providers").mapNotNull { runCatching { Provider.valueOf(it) }.getOrNull() }.toSet()

    fun setTracked(provider: Provider, tracked: Boolean) {
        val now = store.getStringSet("ignored_providers")
        store.putStringSet("ignored_providers", if (tracked) now - provider.name else now + provider.name)
    }

    /** Balance the user entered, and when. Messages after that time move it up or down. */
    fun manualBalances(): Map<Provider, Pair<Money, LocalDateTime>> =
        Provider.entries.mapNotNull { p ->
            val cents = store.getLong("bal_${p.name}") ?: return@mapNotNull null
            val at = store.getString("bal_at_${p.name}") ?: return@mapNotNull null
            runCatching { p to (Money(cents) to LocalDateTime.parse(at)) }.getOrNull()
        }.toMap()

    fun setManualBalance(provider: Provider, balance: Money, at: LocalDateTime = LocalDateTime.now()) {
        store.putLong("bal_${provider.name}", balance.cents)
        store.putString("bal_at_${provider.name}", at.toString())
    }

    /** Only transactions that arrive after this moment get a notification (no history spam). */
    fun notifyAfter(): LocalDateTime? = store.getString("notify_after")?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    fun setNotifyAfter(at: LocalDateTime) = store.putString("notify_after", at.toString())

    /** Transactions already asked about once by notification; never asked again that way. */
    fun notified(): Set<String> = store.getStringSet("notified_tx")
    fun markNotified(ids: Collection<String>) {
        // Keep the list small: only the most recent few hundred matter.
        store.putStringSet("notified_tx", (notified() + ids).toList().takeLast(400).toSet())
    }

    /** Budgets: optional, off until the user turns them on. Stored as "FOOD|500000" ("ALL" = all spending). */
    fun budgetsEnabled(): Boolean = store.getString("budgets_on") == "1"
    fun setBudgetsEnabled(on: Boolean) = store.putString("budgets_on", if (on) "1" else "0")

    fun budgets(): List<com.kash.insights.Budget> =
        store.getStringSet("budgets").mapNotNull { e ->
            val (cat, cents) = e.split('|').takeIf { it.size == 2 } ?: return@mapNotNull null
            val category = if (cat == "ALL") null else runCatching { com.kash.insights.Category.valueOf(cat) }.getOrNull() ?: return@mapNotNull null
            val limit = cents.toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            com.kash.insights.Budget(category, Money(limit))
        }.sortedBy { it.category?.ordinal ?: -1 } // "All spending" first, then category order

    fun setBudgets(list: List<com.kash.insights.Budget>) =
        store.putStringSet("budgets", list.map { "${it.category?.name ?: "ALL"}|${it.limit.cents}" }.toSet())

    /** Budget heads-ups already sent ("2026-11:FOOD:76"), so each goes out once. */
    fun budgetAlertsSent(): Set<String> = store.getStringSet("budget_alerts")
    fun markBudgetAlerts(keys: Collection<String>) =
        store.putStringSet("budget_alerts", (budgetAlertsSent() + keys).toList().takeLast(200).toSet())

    /** Limits for specific days: "ALL|2026-12-02|100000". Kept for 60 days, then dropped. */
    fun dayPlans(): List<com.kash.insights.DayPlan> {
        val cutoff = java.time.LocalDate.now().minusDays(60)
        return store.getStringSet("day_plans").mapNotNull { e ->
            val p = e.split('|').takeIf { it.size == 3 } ?: return@mapNotNull null
            val category = if (p[0] == "ALL") null else runCatching { com.kash.insights.Category.valueOf(p[0]) }.getOrNull() ?: return@mapNotNull null
            val date = runCatching { java.time.LocalDate.parse(p[1]) }.getOrNull()?.takeIf { !it.isBefore(cutoff) } ?: return@mapNotNull null
            val cents = p[2].toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            com.kash.insights.DayPlan(category, date, Money(cents))
        }.sortedBy { it.date }
    }

    fun setDayPlans(list: List<com.kash.insights.DayPlan>) =
        store.putStringSet("day_plans", list.map { "${it.category?.name ?: "ALL"}|${it.date}|${it.amount.cents}" }.toSet())

    /** Answers to "Is this your own bank account?" keyed like "COOP|acct|2547…" or "COOP|from". */
    fun ownAccounts(): Map<String, Boolean> =
        store.getStringSet("own_accounts").mapNotNull { e ->
            val i = e.lastIndexOf('=')
            if (i <= 0) null else e.substring(0, i) to (e.substring(i + 1) == "1")
        }.toMap()

    fun setOwnAccount(key: String, own: Boolean) {
        val rest = store.getStringSet("own_accounts").filterNot { it.startsWith("$key=") }
        store.putStringSet("own_accounts", (rest + "$key=${if (own) "1" else "0"}").toSet())
    }

    /** Names the user gave accounts, e.g. "MPESA#3" -> "Biz line". */
    fun accountNames(): Map<String, String> =
        store.getStringSet("account_names").mapNotNull { e ->
            val i = e.indexOf('=')
            if (i <= 0) null else e.substring(0, i) to e.substring(i + 1)
        }.toMap()

    fun setAccountName(id: String, name: String?) {
        val rest = store.getStringSet("account_names").filterNot { it.startsWith("$id=") }
        val clean = name?.trim()?.take(30)?.takeIf { it.isNotEmpty() }
        store.putStringSet("account_names", (rest + listOfNotNull(clean?.let { "$id=$it" })).toSet())
    }

    /** The user's names for categories ("FOOD=Chakula", "CUSTOM_1=Church"). */
    fun categoryNames(): Map<com.kash.insights.Category, String> = pairs("category_names")
    fun setCategoryName(c: com.kash.insights.Category, name: String?) = setPair("category_names", c.name, name?.trim()?.take(30))

    /** Icon chosen per category ("CUSTOM_1=church"). */
    fun categoryIcons(): Map<com.kash.insights.Category, String> = pairs("category_icons")
    fun setCategoryIcon(c: com.kash.insights.Category, icon: String?) = setPair("category_icons", c.name, icon)

    private fun pairs(key: String): Map<com.kash.insights.Category, String> =
        store.getStringSet(key).mapNotNull { e ->
            val i = e.indexOf('=')
            if (i <= 0) return@mapNotNull null
            val cat = runCatching { com.kash.insights.Category.valueOf(e.substring(0, i)) }.getOrNull() ?: return@mapNotNull null
            cat to e.substring(i + 1)
        }.toMap()

    private fun setPair(key: String, name: String, value: String?) {
        val rest = store.getStringSet(key).filterNot { it.startsWith("$name=") }
        store.putStringSet(key, (rest + listOfNotNull(value?.takeIf { it.isNotEmpty() }?.let { "$name=$it" })).toSet())
    }
}
