package com.kash.app.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.kash.app.ui.icons.Lucide
import com.kash.insights.Category
import com.kash.parser.Money
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "KSh 1,500" (no cents when whole), or dots when amounts are hidden. */
fun Money.display(hidden: Boolean, sign: Boolean = false, incoming: Boolean = false): String {
    if (hidden) return "KSh ••••"
    val abs = Math.abs(cents)
    val whole = String.format(Locale.US, "%,d", abs / 100)
    val frac = abs % 100
    val body = if (frac == 0L) "KSh $whole" else "KSh $whole.${frac.toString().padStart(2, '0')}"
    val prefix = when {
        sign && incoming -> "+"
        sign -> "−"
        cents < 0 -> "−"
        else -> ""
    }
    return prefix + body
}

/** Screen readers get words, not symbols. */
fun Money.spoken(hidden: Boolean, incoming: Boolean? = null): String {
    if (hidden) return "Amount hidden"
    val dir = when (incoming) { true -> "received "; false -> "spent "; null -> "" }
    return dir + display(false).replace("KSh", "") + " shillings"
}

private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

fun LocalDateTime.shortTime(): String = format(TIME)

fun LocalDate.dayLabel(today: LocalDate = LocalDate.now()): String = when (this) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> format(DAY)
}

/** Icons the user can pick for a category (key = Lucide name, stored with the category). */
val CATEGORY_ICON_CHOICES: List<Pair<String, ImageVector>> by lazy {
    listOf(
        "utensils" to Lucide.Utensils, "coffee" to Lucide.Coffee, "pizza" to Lucide.Pizza, "apple" to Lucide.Apple,
        "fish" to Lucide.Fish, "cake" to Lucide.Cake, "beer" to Lucide.Beer, "wine" to Lucide.Wine,
        "fuel" to Lucide.Fuel, "car" to Lucide.Car, "bus" to Lucide.Bus, "bike" to Lucide.Bike,
        "plane" to Lucide.Plane, "house" to Lucide.House, "zap" to Lucide.Zap, "droplet" to Lucide.Droplet,
        "flame" to Lucide.Flame, "wifi" to Lucide.Wifi, "smartphone" to Lucide.Smartphone, "laptop" to Lucide.Laptop,
        "tv" to Lucide.Tv, "plug" to Lucide.Plug, "shopping-bag" to Lucide.ShoppingBag, "store" to Lucide.Store,
        "shirt" to Lucide.Shirt, "scissors" to Lucide.Scissors, "gift" to Lucide.Gift, "tag" to Lucide.Tag,
        "graduation-cap" to Lucide.GraduationCap, "book-open" to Lucide.BookOpen, "briefcase" to Lucide.Briefcase, "hammer" to Lucide.Hammer,
        "wrench" to Lucide.Wrench, "tractor" to Lucide.Tractor, "sprout" to Lucide.Sprout, "heart-pulse" to Lucide.HeartPulse,
        "stethoscope" to Lucide.Stethoscope, "pill" to Lucide.Pill, "dumbbell" to Lucide.Dumbbell, "baby" to Lucide.Baby,
        "users" to Lucide.Users, "user" to Lucide.User, "heart" to Lucide.Heart, "dog" to Lucide.Dog,
        "church" to Lucide.Church, "music" to Lucide.Music, "film" to Lucide.Film, "gamepad-2" to Lucide.Gamepad2,
        "camera" to Lucide.Camera, "dices" to Lucide.Dices, "banknote" to Lucide.Banknote, "wallet" to Lucide.Wallet,
        "hand-coins" to Lucide.HandCoins, "piggy-bank" to Lucide.PiggyBank, "landmark" to Lucide.Landmark, "receipt" to Lucide.Receipt,
        "percent" to Lucide.Percent, "sparkles" to Lucide.Sparkles, "star" to Lucide.Star, "ellipsis" to Lucide.Ellipsis,
    )
}

/**
 * Each category's own colour, used on its icon so lists are quick to scan. Muted hues that pass
 * contrast on Kash's light surfaces; lifted for dark mode. The user's own categories take turns
 * through the same set.
 */
fun Category.tint(dark: Boolean): androidx.compose.ui.graphics.Color {
    val base = when (this) {
        Category.FOOD -> 0xFFB45309
        Category.FUEL_TRANSPORT -> 0xFF0E7490
        Category.AIRTIME_DATA -> 0xFF1D4ED8
        Category.RENT_HOUSING -> 0xFF6D28D9
        Category.UTILITIES -> 0xFF0369A1
        Category.SCHOOL -> 0xFF4338CA
        Category.SHOPPING -> 0xFF7C3AED
        Category.GOING_OUT -> 0xFFBE185D
        Category.BETTING -> 0xFFB91C1C
        Category.HEALTH -> 0xFF047857
        Category.FAMILY -> 0xFF9D174D
        Category.FRIENDS -> 0xFF0F766E
        Category.SUBSCRIPTIONS -> 0xFF5B21B6
        Category.CASH -> 0xFF4D7C0F
        Category.LOAN_REPAYMENT -> 0xFF92400E
        Category.SAVINGS, Category.MONEY_IN -> 0xFF15803D
        Category.FEES, Category.TRANSFER, Category.OTHER -> 0xFF57534E
        else -> listOf(0xFF0E7490, 0xFFBE185D, 0xFF4338CA, 0xFFB45309, 0xFF047857, 0xFF7C3AED)[ordinal % 6]
    }
    val c = androidx.compose.ui.graphics.Color(base)
    return if (dark) androidx.compose.ui.graphics.lerp(c, androidx.compose.ui.graphics.Color.White, 0.45f) else c
}

/** The category's icon: the one the user picked, else the built-in one. */
fun Category.icon(): ImageVector =
    com.kash.app.data.CategoryIconChoices.chosen[this]?.let { key -> CATEGORY_ICON_CHOICES.firstOrNull { it.first == key }?.second }
        ?: defaultIcon()

fun Category.defaultIcon(): ImageVector = when (this) {
    Category.FOOD -> Lucide.Utensils
    Category.FUEL_TRANSPORT -> Lucide.Fuel
    Category.AIRTIME_DATA -> Lucide.Smartphone
    Category.RENT_HOUSING -> Lucide.House
    Category.UTILITIES -> Lucide.Zap
    Category.SCHOOL -> Lucide.GraduationCap
    Category.SHOPPING -> Lucide.ShoppingBag
    Category.GOING_OUT -> Lucide.Wine
    Category.BETTING -> Lucide.Dices
    Category.HEALTH -> Lucide.HeartPulse
    Category.FAMILY -> Lucide.Users
    Category.FRIENDS -> Lucide.User
    Category.SUBSCRIPTIONS -> Lucide.Tv
    Category.CASH -> Lucide.Banknote
    Category.FEES -> Lucide.Percent
    Category.LOAN_REPAYMENT -> Lucide.HandCoins
    Category.SAVINGS -> Lucide.PiggyBank
    Category.TRANSFER -> Lucide.ArrowLeftRight
    Category.MONEY_IN -> Lucide.ArrowDownLeft
    Category.OTHER -> Lucide.Ellipsis
    else -> Lucide.Tag // the user's own categories, before they pick an icon
}
