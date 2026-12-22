package utils

import domain.entity.Transaction
import domain.entity.account.CreditCardAccount
import java.time.LocalDateTime
import java.time.YearMonth
import kotlin.math.roundToLong

/** Month in which the invoice is paid, i.e. the one after the month it closes. See [invoiceYearMonth] for display. */
fun computeBillingYearMonth(
    date: LocalDateTime,
    originalDueDate: LocalDateTime?,
    scheduleId: Long?,
    closingDay: Int,
): YearMonth {
    if (scheduleId == null && originalDueDate != null)
        return YearMonth.from(originalDueDate)
    val effectiveDate = originalDueDate ?: date
    val txYearMonth = YearMonth.from(effectiveDate)
    return if (effectiveDate.dayOfMonth < closingDay)
        txYearMonth.plusMonths(1) else txYearMonth.plusMonths(2)
}

/**
 * Month a card transaction is shown under: the one in which its invoice closes. Purchases made before the
 * closing day stay in their own month; from the closing day on they belong to the next one.
 */
fun invoiceYearMonth(transaction: Transaction, card: CreditCardAccount): YearMonth {
    val dueDate = transaction.originalDueDate
    // CSV-imported: originalDueDate is the invoice payment date, which may fall in the same month it closes.
    if (transaction.scheduleId == null && dueDate != null) {
        val dueMonth = YearMonth.from(dueDate)
        return if (dueDate.dayOfMonth > card.closingDay) dueMonth else dueMonth.minusMonths(1)
    }
    val paymentMonth = transaction.billingYearMonth?.let { YearMonth.parse(it) }
        ?: computeBillingYearMonth(transaction.date, dueDate, transaction.scheduleId, card.closingDay)
    return paymentMonth.minusMonths(1)
}

/**
 * Balance each invoice month starts with: everything charged and paid on the card in the months before it.
 * Expects all of the card's transactions, not a filtered list.
 */
fun previousBalances(transactions: List<Transaction>, card: CreditCardAccount): Map<YearMonth, Double> {
    var accumulated = 0.0
    return transactions.groupBy { invoiceYearMonth(it, card) }.toSortedMap().mapValues { (_, monthTransactions) ->
        // Rounded to cents so that a settled invoice carries 0.00, not a floating-point residue.
        val previous = (accumulated * 100).roundToLong() / 100.0
        accumulated += monthTransactions.sumOf { it.balance }
        previous
    }
}
