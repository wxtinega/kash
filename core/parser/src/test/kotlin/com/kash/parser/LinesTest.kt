package com.kash.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class LinesTest {
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ZoneId.of("Africa/Nairobi")).toInstant()
    private val p = SmsPipeline()
    private fun mp(time: String, body: String, line: Int?) = (p.process(RawSms("MPESA", body, at(time), line)) as ParseOutcome.Parsed).tx

    private val sendL1 = mp("2026-12-18T10:00:10", "ULAA000001 Confirmed. Ksh500.00 sent to WILLIAM TINEGA 0711000111 on 18/12/26 at 10:00 AM. New M-PESA balance is Ksh1,000.00. Transaction cost, Ksh7.00.", 1)
    private val recvL2 = mp("2026-12-18T10:00:20", "ULAA000002 Confirmed.You have received Ksh500.00 from WILLIAM TINEGA 0722000222 on 18/12/26 at 10:00 AM New M-PESA balance is Ksh800.00.", 2)
    private val shopL1 = mp("2026-12-18T11:00:10", "ULAA000003 Confirmed. Ksh500.00 sent to JANE DOE 0733000333 on 18/12/26 at 11:00 AM. New M-PESA balance is Ksh493.00. Transaction cost, Ksh7.00.", 1)
    private val oldNoSim = mp("2026-12-01T09:00:10", "ULAA000004 Confirmed.You have received Ksh100.00 from JOHN DOE 0744000444 on 1/12/26 at 9:00 AM New M-PESA balance is Ksh1,507.00.", null)

    @Test fun simIsKept() {
        assertEquals(1, sendL1.line)
        assertEquals(2, recvL2.line)
        assertNull(oldNoSim.line)
    }

    @Test fun linesFound() {
        assertEquals(listOf(1, 2), Lines.mpesaLines(listOf(sendL1, recvL2, shopL1, oldNoSim), LocalDateTime.of(2026, 11, 1, 0, 0)))
        assertEquals(1, Lines.lineOf(oldNoSim, listOf(1, 2)))
        assertNull(Lines.lineOf(sendL1, listOf(1))) // one line = no split
    }

    @Test fun ownLineTransferMatchedOnlyAcrossLines() {
        val codes = Lines.ownTransfers(listOf(sendL1, recvL2, shopL1), listOf(1, 2))
        assertEquals(setOf("ULAA000001", "ULAA000002"), codes)
    }

    @Test fun noMatchWithOneLine() {
        assertEquals(emptySet<String>(), Lines.ownTransfers(listOf(sendL1, recvL2), listOf(1)))
    }
}
