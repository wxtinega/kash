package com.kash.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Real Fuliza day (17–18 Dec 2026) reported by a tester; names/numbers kept as they don't identify the tester. */
class RealFulizaTest {
    private fun k(s: String) = Money.parseNumber(s)!!
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ZoneId.of("Africa/Nairobi")).toInstant()

    private val messages = listOf(
        "2026-12-17T22:39:10" to "ULHDR70DLT Confirmed. Ksh300.00 sent to Co-operative Bank Money Transfer for account 25471621423101 on 17/12/26 at 10:39 PM New M-PESA balance is Ksh0.00. Transaction cost, Ksh5.00.Amount you can transact within the day is 498,392.00. See all your balances now https://saf.cx/kWQpy",
        "2026-12-17T22:39:12" to "ULHDR70DLT Confirmed. Fuliza M-PESA amount is Ksh 207.28. Access Fee charged Ksh 2.08. Total Fuliza M-PESA outstanding amount is Ksh209.36 due on 16/01/27. To check daily charges, Dial *334#OK Select Query Charges",
        "2026-12-18T13:06:10" to "ULIDR72DFJ Confirmed. Ksh20.00 sent to SAFARICOM DATA BUNDLES for account SAFARICOM DATA BUNDLES on 18/12/26 at 1:06 PM New M-PESA balance is Ksh0.00. Transaction cost, Ksh0.00.Amount you can transact within the day is 499,980.00. See all your balances now https://saf.cx/kWQpy",
        "2026-12-18T13:06:12" to "ULIDR72DFJ Confirmed. Fuliza M-PESA amount is Ksh 20.00. Access Fee charged Ksh 0.20. Total Fuliza M-PESA outstanding amount is Ksh229.56 due on 16/01/27. To check daily charges, Dial *334#OK Select Query Charges",
        "2026-12-18T13:08:10" to "ULIDR72AS3 Confirmed. Ksh30.00 sent to KENNETH  NJOROGE 0702084282 on 18/12/26 at 1:08 PM. New M-PESA balance is Ksh0.00. Transaction cost, Ksh0.00.  Amount you can transact within the day is 499,950.00. See all your balances now https://saf.cx/iqIzU",
        "2026-12-18T13:08:12" to "ULIDR72AS3 Confirmed. Fuliza M-PESA amount is Ksh 30.00. Access Fee charged Ksh 0.30. Total Fuliza M-PESA outstanding amount is Ksh259.86 due on 16/01/27. To check daily charges, Dial *334#OK Select Query Charges",
        "2026-12-18T19:38:05" to "ULIDR74BNE Confirmed.You have received Ksh900.00 from CO-OP BANK 149444 on 18/12/26 at 7:38 PM New M-PESA balance is Ksh900.00.  See all your balances now https://saf.cx/kWQpy.",
        "2026-12-18T19:38:07" to "ULIDR7491T Confirmed. Ksh 259.86 from your M-PESA has been used to fully pay your outstanding Fuliza M-PESA. Available Fuliza M-PESA limit is Ksh 300.00. Your M-PESA balance is 640.14.",
        "2026-12-18T19:38:50" to "ULIDR74A66 Confirmed. Ksh774.00 sent to AliExpress for account 506904216463 on 18/12/26 at 7:38 PM New M-PESA balance is Ksh0.00. Transaction cost, Ksh10.00.Amount you can transact within the day is 499,176.00. See all your balances now https://saf.cx/kWQpy",
        "2026-12-18T19:38:52" to "ULIDR74A66 Confirmed. Fuliza M-PESA amount is Ksh 143.86. Access Fee charged Ksh 1.44. Total Fuliza M-PESA outstanding amount is Ksh145.30 due on 17/01/27. To check daily charges, Dial *334#OK Select Query Charges",
        "2026-12-18T19:42:10" to "ULIDR74BSS Confirmed. Your account balance was: M-PESA Account : Ksh0.00 M-PESA Pochi Account : Ksh0.00 on 18/12/26 at 7:42 PM. Transaction cost, Ksh0.00. Buy & sell NSE shares NOW with ZIIDI Trader on https://saf.cx/gkMQq",
        "2026-12-18T19:50:10" to "Failed. Insufficient funds in your M-PESA account as well as Fuliza M-PESA to send KSH220.00. Your M-PESA balance KSH0.00. See all your balances now https://saf.cx/lPKcC.",
    )

    private fun parsed(): List<Transaction> {
        val p = SmsPipeline()
        return messages.mapNotNull { (t, b) -> (p.process(RawSms("MPESA", b, at(t))) as? ParseOutcome.Parsed)?.tx }
    }

    @Test fun fulizaNoticesAreKeptNotDroppedAsDuplicates() {
        val loans = parsed().filter { it.type == TxType.FULIZA_LOAN }
        assertEquals(4, loans.size)
        assertEquals(listOf(k("209.36"), k("229.56"), k("259.86"), k("145.30")), loans.map { it.fulizaOutstanding })
    }

    @Test fun owedEndsAt145_30() {
        val txs = parsed()
        assertEquals(k("145.30"), FulizaLedger.outstanding(txs))
        // Just before the AliExpress payment it was fully repaid.
        assertEquals(Money.ZERO, FulizaLedger.outstanding(txs.filter { it.receivedAt!!.isBefore(at("2026-12-18T19:38:40")) }))
    }

    @Test fun latestBalanceIsZeroNot640() {
        val txs = parsed()
        val latest = txs.filter { it.balanceAfter != null }
            .sortedWith(compareBy<Transaction> { it.occurredAt }.thenBy { it.receivedAt }).last()
        assertEquals(Money.ZERO, latest.balanceAfter)
        // Real money = balance − Fuliza owed = −145.30
        assertEquals(Money.ZERO - k("145.30"), latest.balanceAfter!! - FulizaLedger.outstanding(txs))
    }

    @Test fun repaymentWithoutATimeSortsBeforeTheLaterPaymentInTheSameMinute() {
        val txs = parsed().sortedWith(compareBy<Transaction> { it.occurredAt }.thenBy { it.receivedAt })
        val codes = txs.map { it.code }
        assertTrue(codes.indexOf("ULIDR74BNE") < codes.indexOf("ULIDR7491T"))
        assertTrue(codes.indexOf("ULIDR7491T") < codes.indexOf("ULIDR74A66"))
    }

    @Test fun balanceChainHasNoFalseGaps() {
        assertEquals(emptyList<BalanceChain.Break>(), BalanceChain.check(parsed()).filter { it.tx.occurredAt.isAfter(LocalDateTime.of(2026, 12, 18, 0, 0)) })
    }

    @Test fun balanceCheckMessageStatesBalanceAndMovesNoMoney() {
        val b = parsed().single { it.type == TxType.BALANCE }
        assertEquals(Money.ZERO, b.balanceAfter)
        assertEquals(Money.ZERO, b.amount)
        assertEquals(LocalDateTime.of(2026, 12, 18, 19, 42), b.occurredAt)
    }
}
