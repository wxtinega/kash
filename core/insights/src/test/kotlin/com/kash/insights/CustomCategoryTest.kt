package com.kash.insights

import com.kash.parser.Money
import com.kash.parser.Provider
import com.kash.parser.Transaction
import com.kash.parser.TxType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class CustomCategoryTest {
    @After fun reset() { CategoryNames.names = emptyMap() }

    private val tx = Transaction(
        code = "ULX0000001", provider = Provider.MPESA, type = TxType.SENT, amount = Money.parseNumber("500")!!,
        fee = Money.ZERO, counterparty = "JANE DOE", counterpartyPhone = "0711000111", accountNumber = null,
        occurredAt = LocalDateTime.of(2026, 12, 18, 10, 0), balanceAfter = Money.ZERO,
    )

    @Test fun unnamedSlotsAreInvisible() {
        assertFalse(Category.CUSTOM_1.isActive)
        assertFalse(Category.CUSTOM_1 in OUTGOING_CATEGORIES)
        assertFalse(Category.CUSTOM_1 in Budgets.budgetable)
        assertEquals(Category.CUSTOM_1, Category.freeSlot())
    }

    @Test fun namedSlotIsARealCategory() {
        CategoryNames.names = mapOf(Category.CUSTOM_1 to "Church", Category.FOOD to "Chakula")
        assertTrue(Category.CUSTOM_1.isActive)
        assertEquals("Church", Category.CUSTOM_1.label)
        assertEquals("Chakula", Category.FOOD.label)
        assertTrue(Category.CUSTOM_1 in OUTGOING_CATEGORIES)
        assertTrue(Category.CUSTOM_1 in Budgets.budgetable)
        assertEquals(Category.CUSTOM_2, Category.freeSlot())

        val learned = InMemoryLearnedRules()
        val c = Categorizer(learned = learned)
        learned.put(MerchantKey.single(tx), Category.CUSTOM_1)
        assertEquals(Category.CUSTOM_1, (c.place(tx) as Placement.Known).result.category)

        // Deleted: the answer no longer counts, so the payment is asked about again.
        CategoryNames.names = mapOf(Category.FOOD to "Chakula")
        assertTrue(c.place(tx) is Placement.Ask)
    }
}
