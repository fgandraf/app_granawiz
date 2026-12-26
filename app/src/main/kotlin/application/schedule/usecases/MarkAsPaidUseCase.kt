package application.schedule.usecases

import domain.contracts.ITransactionRepository
import domain.entity.Schedule
import domain.entity.Transaction
import domain.entity.account.CreditCardAccount
import utils.computeBillingYearMonth
import java.time.LocalDateTime

class MarkAsPaidUseCase(private val transactionRepository: ITransactionRepository) {

    fun execute(schedule: Schedule, dueDate: LocalDateTime, occurrenceIndex: Int? = null) {
        val installment = schedule.installmentLabel(
            occurrenceIndex ?: transactionRepository.findByScheduleId(schedule.id).size
        )

        val creditCard = schedule.account as? CreditCardAccount
        val billingYearMonth = creditCard?.let {
            computeBillingYearMonth(dueDate, dueDate, schedule.id, it.closingDay).toString()
        }
        val transaction = Transaction(
            id = 0,
            party = schedule.party,
            account = schedule.account,
            category = schedule.category,
            subcategory = schedule.subcategory,
            tags = schedule.tags,
            date = dueDate,
            description = schedule.description,
            balance = schedule.balance,
            type = schedule.type,
            scheduleId = schedule.id,
            originalDueDate = dueDate,
            installment = installment,
            billingYearMonth = billingYearMonth,
        )
        transactionRepository.insert(transaction)
    }

}
