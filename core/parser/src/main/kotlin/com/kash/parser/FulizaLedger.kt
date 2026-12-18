package com.kash.parser

/**
 * How much Fuliza is owed right now, from the M-Pesa messages:
 *  - a Fuliza notice states the new total owed ("Total Fuliza M-PESA outstanding amount is Ksh145.30");
 *  - a repayment that says "fully pay" means nothing is owed;
 *  - a partial repayment reduces what's owed by its amount.
 * Messages are taken in the order they happened (minute, then arrival).
 */
object FulizaLedger {
    fun outstanding(txs: List<Transaction>): Money {
        var owed = Money.ZERO
        for (t in txs.sortedWith(compareBy<Transaction> { it.occurredAt }.thenBy { it.receivedAt })) {
            when (t.type) {
                TxType.FULIZA_LOAN -> owed = t.fulizaOutstanding ?: (owed + t.amount + t.fee)
                TxType.FULIZA_REPAY -> owed = t.fulizaOutstanding ?: (owed - t.amount).let { if (it.cents < 0) Money.ZERO else it }
                else -> {}
            }
        }
        return owed
    }
}
