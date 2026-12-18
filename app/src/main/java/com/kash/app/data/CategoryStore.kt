package com.kash.app.data

import com.kash.insights.Category
import com.kash.insights.CategoryNames
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Names and icons the user chose. [version] changes on every edit so screens redraw. */
data class CategorySettings(
    val names: Map<Category, String> = emptyMap(),
    val icons: Map<Category, String> = emptyMap(),
    val version: Int = 0,
)

/** Process-wide icon choices, read by Category.icon(). */
object CategoryIconChoices {
    @Volatile var chosen: Map<Category, String> = emptyMap()
}

/**
 * The user's categories: rename any, pick icons, add up to 12 of their own, delete their own.
 * Deleting one forgets every answer that pointed at it, so those payments go back to unsorted,
 * and removes its budgets. Everything is stored encrypted.
 */
class CategoryStore(
    private val prefs: KashPrefs,
    private val learned: PrefsLearnedRules,
    private val budgets: BudgetStore,
) {
    private val _state = MutableStateFlow(CategorySettings())
    val state: StateFlow<CategorySettings> = _state.asStateFlow()

    init { publish() }

    private fun publish() {
        val names = prefs.categoryNames().filterValues { it.isNotBlank() }
        val icons = prefs.categoryIcons()
        CategoryNames.names = names
        CategoryIconChoices.chosen = icons
        _state.value = CategorySettings(names, icons, _state.value.version + 1)
    }

    /** Built-ins: blank name goes back to the original. */
    fun rename(c: Category, name: String) {
        prefs.setCategoryName(c, name.trim().takeIf { it.isNotEmpty() && it != c.defaultLabel })
        publish()
    }

    fun setIcon(c: Category, icon: String?) {
        prefs.setCategoryIcon(c, icon)
        publish()
    }

    /** A new category of the user's own. Null when all 12 slots are used. */
    fun add(name: String, icon: String): Category? {
        val slot = Category.freeSlot() ?: return null
        val clean = name.trim().take(30).ifEmpty { return null }
        prefs.setCategoryName(slot, clean)
        prefs.setCategoryIcon(slot, icon)
        publish()
        return slot
    }

    /** Only the user's own categories can be deleted. */
    fun delete(c: Category) {
        if (!c.isCustom) return
        learned.forget(c)
        budgets.remove(c)
        budgets.state.value.plans.filter { it.category == c }.forEach { budgets.removePlan(c, it.date) }
        prefs.setCategoryName(c, null)
        prefs.setCategoryIcon(c, null)
        publish()
    }
}
