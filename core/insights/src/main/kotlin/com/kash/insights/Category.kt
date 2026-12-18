package com.kash.insights

/**
 * Spending categories. The built-in ones can be renamed; CUSTOM_1..CUSTOM_12 are free slots the user
 * turns into their own categories (see [CategoryNames]). A custom slot with no name doesn't exist
 * as far as the user is concerned: it's never suggested, listed or picked.
 */
enum class Category(val defaultLabel: String, val isSpending: Boolean = true) {
    FOOD("Food"),
    FUEL_TRANSPORT("Fuel & transport"),
    AIRTIME_DATA("Airtime & data"),
    RENT_HOUSING("Rent & housing"),
    UTILITIES("Bills & utilities"),
    SCHOOL("School"),
    SHOPPING("Shopping"),
    GOING_OUT("Going out"),
    BETTING("Betting"),
    HEALTH("Health"),
    FAMILY("Family"),
    FRIENDS("Friends"),
    SUBSCRIPTIONS("Subscriptions"),
    CASH("Cash withdrawal"),
    FEES("Fees & Fuliza charges"),
    LOAN_REPAYMENT("Loan repayment"),
    SAVINGS("Savings & investments", isSpending = false),
    TRANSFER("Between your accounts", isSpending = false),
    MONEY_IN("Money in", isSpending = false),
    OTHER("Other"),
    CUSTOM_1("Custom"), CUSTOM_2("Custom"), CUSTOM_3("Custom"), CUSTOM_4("Custom"),
    CUSTOM_5("Custom"), CUSTOM_6("Custom"), CUSTOM_7("Custom"), CUSTOM_8("Custom"),
    CUSTOM_9("Custom"), CUSTOM_10("Custom"), CUSTOM_11("Custom"), CUSTOM_12("Custom"),
    ;

    val isCustom: Boolean get() = name.startsWith("CUSTOM_")

    /** The name shown everywhere: the user's name for it if they gave one. */
    val label: String get() = CategoryNames.names[this] ?: defaultLabel

    /** Built-ins always; a custom slot only once the user has named it. */
    val isActive: Boolean get() = !isCustom || CategoryNames.names.containsKey(this)

    companion object {
        /** Categories the user can see and pick, in display order (their own ones after the built-ins). */
        val active: List<Category> get() = entries.filter { it.isActive }

        /** The next free slot for a new category, or null when all 12 are used. */
        fun freeSlot(): Category? = entries.firstOrNull { it.isCustom && !it.isActive }
    }
}

/**
 * The user's names for categories (renamed built-ins and their own ones). Set by the app from
 * encrypted storage at start-up and whenever the user edits a category.
 */
object CategoryNames {
    @Volatile var names: Map<Category, String> = emptyMap()
}

/** Where a category came from; shown when the user taps "Why is this Food?". */
enum class Source { LEARNED, BUILT_IN, KEYWORD, TRANSACTION_TYPE, LINKED_TRANSFER, SCHEME }

data class Categorized(
    val category: Category,
    val source: Source,
    val reason: String,
    /** Set when the payment is a contribution to / withdrawal from a known scheme (see [SchemeRegistry]). */
    val schemeId: String? = null,
)
