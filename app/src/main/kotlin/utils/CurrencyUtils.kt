package utils

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong
import viewModel.UserPreferences

val brMoney: NumberFormat = NumberFormat.getCurrencyInstance().apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}

val toBrMoney: NumberFormat = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR")).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}

val toUsMoney: NumberFormat = NumberFormat.getNumberInstance(Locale.US).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}

val toPlainDot: NumberFormat = NumberFormat.getNumberInstance(Locale.US).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
    isGroupingUsed = false
}

private fun numberFormatter(): NumberFormat = when (UserPreferences.currencyFormat) {
    "comma-dot" -> toUsMoney
    "plain-dot" -> toPlainDot
    else -> toBrMoney
}

/** Drops the floating-point residue of summed amounts; also turns -0.0 into 0.0, which would print as "-0,00". */
fun Double.roundToCents(): Double = (this * 100).roundToLong() / 100.0

fun formatNumber(amount: Double): String = numberFormatter().format(amount.roundToCents())

fun formatCurrency(amount: Double, symbol: String): String = "$symbol ${formatNumber(amount)}"
