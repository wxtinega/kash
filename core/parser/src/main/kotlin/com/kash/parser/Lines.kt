package com.kash.parser

import java.time.Duration
import java.time.LocalDateTime

/**
 * Two M-Pesa lines on one phone. Android tells which SIM each message came in on; both lines send
 * from "MPESA", so the SIM is the only way to keep two balances apart.
 */
object Lines {

    /** SIMs with M-Pesa messages since [since], in a stable order. Two or more = show a card per line. */
    fun mpesaLines(txs: List<Transaction>, since: LocalDateTime): List<Int> =
        txs.filter { it.provider == Provider.MPESA && it.line != null && it.occurredAt.isAfter(since) }
            .mapNotNull { it.line }.distinct().sorted()

    /** Which line a transaction belongs to; messages without a SIM go to the first line. */
    fun lineOf(tx: Transaction, lines: List<Int>): Int? =
        if (lines.size < 2) null else tx.line?.takeIf { it in lines } ?: lines.first()

    /**
     * Money the user moved between their own two lines: a send on one line and a receipt of the same
     * amount on the other within [window]. Returns the codes of both sides (they're transfers, not
     * spending or income).
     */
    fun ownTransfers(txs: List<Transaction>, lines: List<Int>, window: Duration = Duration.ofMinutes(3)): Set<String> {
        if (lines.size < 2) return emptySet()
        val mp = txs.filter { it.provider == Provider.MPESA }
        val sends = mp.filter { it.type == TxType.SENT }
        val receipts = mp.filter { it.type == TxType.RECEIVED }.toMutableList()
        val out = mutableSetOf<String>()
        for (s in sends.sortedBy { it.occurredAt }) {
            val from = lineOf(s, lines)
            val match = receipts.firstOrNull { r ->
                lineOf(r, lines) != from && r.amount == s.amount &&
                    Duration.between(s.occurredAt, r.occurredAt).abs() <= window
            } ?: continue
            receipts.remove(match)
            out += s.code; out += match.code
        }
        return out
    }
}
