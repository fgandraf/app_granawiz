package application.importStatement.usecases

import domain.contracts.IScheduleRepository
import domain.entity.Schedule
import domain.entity.Transaction
import domain.entity.account.BankAccount
import domain.entity.account.CreditCardAccount
import domain.enums.ScheduleFrequency
import utils.Installment
import utils.invoiceYearMonth
import utils.parseInstallment
import utils.removeInstallmentMarker
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Schedules the installments that are still to come for the installment purchases found in an import. */
class ScheduleRemainingInstallmentsUseCase(
    private val scheduleRepository: IScheduleRepository,
) {
    private data class Parcel(val transaction: Transaction, val installment: Installment)

    private data class PurchaseKey(val partyId: Long, val description: String, val total: Int, val isExpense: Boolean)

    /** Returns the schedules that were created or moved forward. */
    fun execute(imported: List<Transaction>, account: BankAccount): List<Schedule> {
        val purchases = imported
            .mapNotNull { txn -> parseInstallment(txn.installment)?.takeIf { it.total > 1 }?.let { Parcel(txn, it) } }
            .groupBy {
                PurchaseKey(it.transaction.party.id, normalize(it.transaction.description), it.installment.total, it.transaction.balance < 0)
            }
            .values
            .flatMap(::splitByPurchase)
        if (purchases.isEmpty()) return emptyList()

        val existing = scheduleRepository.getAllByAccount(account).toMutableList()
        return purchases.mapNotNull { parcels ->
            val latest = parcels.maxBy { it.installment.number }
            val nextNumber = latest.installment.number + 1
            val nextDate = nextDate(parcels, latest, account)

            val match = existing.firstOrNull { isSamePurchase(it, latest, nextDate) }
            if (match != null) {
                existing.remove(match)
                advance(match, nextNumber)
            } else if (nextNumber <= latest.installment.total) {
                create(latest, nextDate)
            } else {
                null
            }
        }
    }

    // Installments of one purchase may differ by a few cents; a repeated number means another identical purchase.
    private fun splitByPurchase(parcels: List<Parcel>): List<List<Parcel>> {
        val byAmount = mutableListOf<MutableList<Parcel>>()
        parcels.sortedBy { it.transaction.balance }.forEach { parcel ->
            val current = byAmount.lastOrNull()
            if (current != null && sameAmount(current.last().transaction.balance, parcel.transaction.balance)) current.add(parcel)
            else byAmount.add(mutableListOf(parcel))
        }
        return byAmount.flatMap { group ->
            val byNumber = group.groupBy { it.installment.number }.values
            List(byNumber.maxOf { it.size }) { copy -> byNumber.mapNotNull { it.getOrNull(copy) } }
        }
    }

    private fun nextDate(parcels: List<Parcel>, latest: Parcel, account: BankAccount): LocalDateTime {
        val card = account as? CreditCardAccount
        fun monthOf(txn: Transaction) =
            if (card != null) invoiceYearMonth(txn, card) else YearMonth.from(txn.originalDueDate ?: txn.date)

        // Some statements repeat the purchase date on every installment, so all of them land on the first month.
        val repeatsPurchaseDate = parcels.size > 1 && parcels.map { monthOf(it.transaction) }.distinct().size == 1
        val monthsAhead = if (repeatsPurchaseDate) latest.installment.number.toLong() else 1L

        val base = if (card != null) latest.transaction.date else latest.transaction.originalDueDate ?: latest.transaction.date
        var month = monthOf(latest.transaction).plusMonths(monthsAhead)
        // A charge made from the closing day on belongs to the following invoice.
        if (card != null && base.dayOfMonth >= card.closingDay) month = month.minusMonths(1)
        return atDay(month, base.dayOfMonth, base)
    }

    private fun isSamePurchase(schedule: Schedule, latest: Parcel, nextDate: LocalDateTime): Boolean {
        val txn = latest.transaction
        if (schedule.frequency != ScheduleFrequency.MONTHLY || schedule.interval != 1) return false
        if (schedule.totalInstallments != latest.installment.total) return false
        if (schedule.party.id != txn.party.id || !sameAmount(schedule.balance, txn.balance)) return false
        if (normalize(schedule.description) != normalize(txn.description)) return false

        // Tells a re-imported statement apart from a new purchase with the same store and amount.
        val monthsFromStart = (latest.installment.number + 1 - schedule.firstInstallment).toLong()
        val expected = YearMonth.from(schedule.startDate).plusMonths(monthsFromStart)
        return abs(ChronoUnit.MONTHS.between(expected, YearMonth.from(nextDate))) <= 1
    }

    private fun advance(schedule: Schedule, nextNumber: Int): Schedule? {
        val covered = nextNumber - schedule.firstInstallment
        val remaining = (schedule.installments ?: return null) - covered
        if (covered <= 0) return null
        if (remaining <= 0) {
            scheduleRepository.delete(schedule)
            return null
        }
        val month = YearMonth.from(schedule.startDate).plusMonths(covered.toLong())
        val advanced = schedule.copy(
            startDate = atDay(month, schedule.dayOfMonth ?: schedule.startDate.dayOfMonth, schedule.startDate),
            installments = remaining,
            firstInstallment = nextNumber,
        )
        scheduleRepository.update(advanced)
        return advanced
    }

    private fun create(latest: Parcel, nextDate: LocalDateTime): Schedule {
        val txn = latest.transaction
        val base = if (txn.account is CreditCardAccount) txn.date else txn.originalDueDate ?: txn.date
        return scheduleRepository.insert(
            Schedule(
                party = txn.party,
                account = txn.account,
                category = txn.category,
                subcategory = txn.subcategory,
                tags = txn.tags?.toMutableList(),
                startDate = nextDate,
                description = removeInstallmentMarker(txn.description),
                balance = txn.balance,
                type = txn.type,
                frequency = ScheduleFrequency.MONTHLY,
                dayOfMonth = base.dayOfMonth,
                installments = latest.installment.total - latest.installment.number,
                firstInstallment = latest.installment.number + 1,
            )
        )
    }

    private fun atDay(month: YearMonth, day: Int, time: LocalDateTime): LocalDateTime =
        month.atDay(day.coerceAtMost(month.lengthOfMonth())).atTime(time.toLocalTime())

    private fun normalize(description: String) = removeInstallmentMarker(description).lowercase()

    private fun sameAmount(a: Double, b: Double) = abs(a - b) <= 1.0
}
