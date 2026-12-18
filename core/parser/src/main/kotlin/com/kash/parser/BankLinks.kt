package com.kash.parser

import java.time.LocalDateTime

/**
 * Money moving between M-Pesa and the user's own bank, seen from the M-Pesa side:
 *  - "Ksh300 sent to Co-operative Bank Money Transfer for account 2547…3101"  → into the bank (+300)
 *  - "You have received Ksh900 from CO-OP BANK 149444"                        → out of the bank (−900)
 *
 * Kash can't know the account is the user's own (it could be someone else's account at that bank),
 * so each [Candidate] has a [Candidate.key] the user answers once ("Is Co-op account …3101 yours?").
 */
object BankLinks {

    private val NAMES: List<Pair<Provider, Regex>> = listOf(
        Provider.COOP to Regex("""\bco-?op(?:erative)?\s+bank\b|\bco-?op\b""", RegexOption.IGNORE_CASE),
        Provider.EQUITY to Regex("""\bequity\b""", RegexOption.IGNORE_CASE),
        Provider.KCB to Regex("""\bKCB\b""", RegexOption.IGNORE_CASE),
        Provider.NCBA to Regex("""\bNCBA\b""", RegexOption.IGNORE_CASE),
        Provider.ABSA to Regex("""\babsa\b|\bbarclays\b""", RegexOption.IGNORE_CASE),
        Provider.STANCHART to Regex("""standard chartered|\bstanchart\b""", RegexOption.IGNORE_CASE),
        Provider.FAMILY to Regex("""\bfamily bank\b""", RegexOption.IGNORE_CASE),
        Provider.IM to Regex("""\bI\s?&\s?M\b""", RegexOption.IGNORE_CASE),
        Provider.DTB to Regex("""\bDTB\b|diamond trust""", RegexOption.IGNORE_CASE),
        Provider.CITI to Regex("""\bciti(?:bank)?\b""", RegexOption.IGNORE_CASE),
        Provider.STANBIC to Regex("""\bstanbic\b""", RegexOption.IGNORE_CASE),
    )

    /** The bank an M-Pesa counterparty name refers to, if any. */
    fun bankIn(name: String?): Provider? = name?.let { n -> NAMES.firstOrNull { it.second.containsMatchIn(n) }?.first }

    data class Candidate(
        val tx: Transaction,
        val bank: Provider,
        /** What the user answers once, e.g. "COOP|acct|25471621423101" or "COOP|from". */
        val key: String,
        /** Change to the bank's balance if it's the user's own account. */
        val delta: Money,
        /** Short description for the question, e.g. "Co-op Bank account …3101". */
        val what: String,
    ) {
        val at: LocalDateTime get() = tx.occurredAt
    }

    /**
     * Candidates among M-Pesa transactions. Fund accounts (e.g. Co-op MMF "CL42326") are left out:
     * those are savings, handled elsewhere.
     */
    fun candidates(mpesa: List<Transaction>, fundAccounts: Set<String> = emptySet()): List<Candidate> =
        mpesa.mapNotNull { tx ->
            val bank = bankIn(tx.counterparty) ?: return@mapNotNull null
            when (tx.type) {
                TxType.PAYBILL, TxType.SENT -> {
                    val acct = tx.accountNumber?.trim()?.takeIf { it.isNotEmpty() }
                    if (acct != null && acct.uppercase() in fundAccounts) return@mapNotNull null
                    Candidate(
                        tx, bank,
                        key = "${bank.name}|acct|${acct ?: "-"}",
                        delta = tx.amount,
                        what = "${bank.displayName} account" + (acct?.let { " …${it.takeLast(4)}" } ?: ""),
                    )
                }
                TxType.RECEIVED -> Candidate(tx, bank, "${bank.name}|from", Money.ZERO - tx.amount, "${bank.displayName} (money sent to your M-Pesa)")
                else -> null
            }
        }

    data class Folded(val balance: Money?, val at: LocalDateTime?, val estimated: Boolean)

    /**
     * One account's balance: the newest of (a balance a message stated, a balance the user typed),
     * moved by every later change: this account's own messages without a balance, and [external]
     * movements seen from M-Pesa (own-account transfers).
     */
    fun fold(
        own: List<Transaction>,
        typed: Pair<Money, LocalDateTime>?,
        external: List<Pair<LocalDateTime, Money>> = emptyList(),
    ): Folded {
        val ordered = own.filter { it.type.flow != Flow.NONE }.sortedWith(compareBy<Transaction> { it.occurredAt }.thenBy { it.receivedAt })
        val stated = ordered.lastOrNull { it.balanceAfter != null }
        var balance: Money
        var at: LocalDateTime
        when {
            typed != null && (stated == null || typed.second.isAfter(stated.occurredAt)) -> { balance = typed.first; at = typed.second }
            stated != null -> { balance = stated.balanceAfter!!; at = stated.occurredAt }
            else -> return Folded(null, null, false)
        }
        val from = at
        var estimated = false
        val changes = ordered.filter { it.occurredAt.isAfter(from) && it.balanceAfter == null }.map { it.occurredAt to BalanceChain.delta(it) } +
            external.filter { it.first.isAfter(from) }
        for ((t, d) in changes.sortedBy { it.first }) {
            balance += d; at = t; estimated = true
        }
        return Folded(balance, at, estimated)
    }
}
