package utils

import domain.entity.*
import domain.entity.account.CreditCardAccount
import domain.enums.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class CreditCardUtilsTest {

    private fun card(closingDay: Int, dueDay: Int) = CreditCardAccount(
        id = 1L, name = "Cartão", description = "", icon = "", balance = 0.0, position = 0, group = Group(),
        creditLimit = 1000.0, closingDay = closingDay, dueDay = dueDay,
    )

    private val card = card(closingDay = 28, dueDay = 5)

    private fun at(date: String) = LocalDateTime.parse("${date}T10:00:00")

    /** Fills billingYearMonth the way the app stores it. */
    private fun tx(date: String, due: String? = null, scheduleId: Long? = null, stored: Boolean = true) = Transaction(
        party = Party(name = "P", type = PartyType.RECEIVER), account = card, category = Category(),
        subcategory = null, date = at(date), description = "", balance = -10.0, type = TransactionType.EXPENSE,
        scheduleId = scheduleId, originalDueDate = due?.let(::at),
        billingYearMonth = if (stored)
            computeBillingYearMonth(at(date), due?.let(::at), scheduleId, card.closingDay).toString() else null,
    )

    private fun month(tx: Transaction, card: CreditCardAccount = this.card) = invoiceYearMonth(tx, card).toString()

    @Test
    fun `purchase before the closing day stays in its own month`() {
        assertEquals("2026-12", month(tx("2026-12-01")))
        assertEquals("2026-12", month(tx("2026-12-27")))
    }

    @Test
    fun `purchase from the closing day on goes to the next month`() {
        assertEquals("2026-12", month(tx("2026-11-28")))
        assertEquals("2027-01", month(tx("2026-12-28")))
    }

    @Test
    fun `month is computed when it was not stored`() {
        assertEquals("2026-12", month(tx("2026-12-10", stored = false)))
    }

    @Test
    fun `scheduled purchase follows the same rule`() {
        assertEquals("2026-12", month(tx("2026-12-10", due = "2026-12-10", scheduleId = 7L)))
        assertEquals("2027-01", month(tx("2026-12-29", due = "2026-12-29", scheduleId = 7L)))
    }

    @Test
    fun `imported purchase uses the month its invoice closed`() {
        assertEquals("2026-12", month(tx("2026-12-10", due = "2027-01-05")))
    }

    @Test
    fun `imported installments are spread over their invoices`() {
        assertEquals(
            listOf("2026-10", "2026-11", "2026-12"),
            listOf("2026-11-05", "2026-12-05", "2027-01-05").map { month(tx("2026-10-10", due = it)) },
        )
    }

    @Test
    fun `imported invoice due in the same month it closes stays in that month`() {
        assertEquals("2026-12", month(tx("2026-12-02", due = "2026-12-15"), card(closingDay = 5, dueDay = 15)))
    }

    @Test
    fun `unpaid part of an invoice is carried to the following months`() {
        val transactions = listOf(
            tx("2026-12-10").copy(balance = -100.0),
            tx("2026-10-10").copy(balance = -2000.0),
            tx("2026-11-03").copy(balance = 1500.0),
        )

        val balances = previousBalances(transactions, card).mapKeys { it.key.toString() }

        assertEquals(mapOf("2026-10" to 0.0, "2026-11" to -2000.0, "2026-12" to -500.0), balances)
    }

    @Test
    fun `settled invoice carries exactly zero`() {
        val transactions = listOf(
            tx("2026-10-10").copy(balance = -0.1), tx("2026-10-11").copy(balance = -0.2),
            tx("2026-11-03").copy(balance = 0.3), tx("2026-12-03"),
        )

        assertEquals("0.0", previousBalances(transactions, card).values.last().toString())
    }
}
