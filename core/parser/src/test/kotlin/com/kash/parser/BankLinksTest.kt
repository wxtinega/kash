package com.kash.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class BankLinksTest {
    private fun k(s: String) = Money.parseNumber(s)!!
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ZoneId.of("Africa/Nairobi")).toInstant()
    private val p = SmsPipeline()
    private fun mpesa(time: String, body: String) = (p.process(RawSms("MPESA", body, at(time))) as ParseOutcome.Parsed).tx

    private val toCoop = mpesa("2026-12-17T22:39:10", "ULHDR70DLT Confirmed. Ksh300.00 sent to Co-operative Bank Money Transfer for account 25471621423101 on 17/12/26 at 10:39 PM New M-PESA balance is Ksh0.00. Transaction cost, Ksh5.00.Amount you can transact within the day is 498,392.00. See all your balances now https://saf.cx/kWQpy")
    private val fromCoop = mpesa("2026-12-18T19:38:05", "ULIDR74BNE Confirmed.You have received Ksh900.00 from CO-OP BANK 149444 on 18/12/26 at 7:38 PM New M-PESA balance is Ksh900.00.  See all your balances now https://saf.cx/kWQpy.")
    private val toFund = mpesa("2026-12-10T10:00:10", "ULAAAAAAAA Confirmed. Ksh1,000.00 sent to Co-operative Bank Money Transfer for account CL42326 on 10/12/26 at 10:00 AM New M-PESA balance is Ksh5,000.00. Transaction cost, Ksh0.00.")
    private val shop = mpesa("2026-12-11T10:00:10", "ULBBBBBBBB Confirmed. Ksh500.00 sent to NAIVAS LTD for account 123 on 11/12/26 at 10:00 AM New M-PESA balance is Ksh4,500.00. Transaction cost, Ksh0.00.")

    @Test fun recognisesBankNames() {
        assertEquals(Provider.COOP, BankLinks.bankIn("Co-operative Bank Money Transfer"))
        assertEquals(Provider.COOP, BankLinks.bankIn("CO-OP BANK 149444"))
        assertEquals(Provider.EQUITY, BankLinks.bankIn("Equity Paybill Account"))
        assertEquals(Provider.KCB, BankLinks.bankIn("KCB Money Transfer"))
        assertNull(BankLinks.bankIn("NAIVAS LTD"))
        assertNull(BankLinks.bankIn("COOPER JAMES")) // a person, not the bank
    }

    @Test fun candidatesAndKeys() {
        val c = BankLinks.candidates(listOf(toCoop, fromCoop, toFund, shop), fundAccounts = setOf("CL42326"))
        assertEquals(2, c.size)
        assertEquals("COOP|acct|25471621423101", c[0].key)
        assertEquals(k("300"), c[0].delta)
        assertEquals("Co-op Bank account …3101", c[0].what)
        assertEquals("COOP|from", c[1].key)
        assertEquals(Money.ZERO - k("900"), c[1].delta)
    }

    @Test fun coopBalanceFollowsMpesaMovesAfterTheTypedBalance() {
        // User typed Co-op = 2,000 on 17 Dec 9 PM. Then sent 300 in (22:39), later took 900 out.
        val typed = k("2,000") to LocalDateTime.of(2026, 12, 17, 21, 0)
        val moves = BankLinks.candidates(listOf(toCoop, fromCoop)).map { it.at to it.delta }
        val f = BankLinks.fold(emptyList(), typed, moves)
        assertEquals(k("1,400"), f.balance) // 2,000 + 300 − 900
        assertTrue(f.estimated)
        assertEquals(LocalDateTime.of(2026, 12, 18, 19, 38), f.at)
    }

    @Test fun movesBeforeTheTypedBalanceAreAlreadyIncluded() {
        val typed = k("2,000") to LocalDateTime.of(2026, 12, 18, 8, 0) // typed after the 300 went in
        val moves = BankLinks.candidates(listOf(toCoop, fromCoop)).map { it.at to it.delta }
        assertEquals(k("1,100"), BankLinks.fold(emptyList(), typed, moves).balance)
    }

    @Test fun noBalanceUntilTypedOrStated() {
        val moves = BankLinks.candidates(listOf(toCoop)).map { it.at to it.delta }
        assertNull(BankLinks.fold(emptyList(), null, moves).balance)
    }
}
