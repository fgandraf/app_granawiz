package application.importStatement.usecases

import domain.contracts.IScheduleRepository
import domain.entity.Category
import domain.entity.Party
import domain.entity.Schedule
import domain.entity.Transaction
import domain.entity.account.BankAccount
import domain.entity.account.CreditCardAccount
import domain.enums.PartyType
import domain.enums.ScheduleFrequency
import domain.enums.TransactionType
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class ScheduleRemainingInstallmentsUseCaseTest {

    private val repository = mockk<IScheduleRepository>(relaxed = true)
    private val useCase = ScheduleRemainingInstallmentsUseCase(repository)

    private val party = Party(id = 1L, name = "Shop", type = PartyType.RECEIVER)
    private val bank = mockk<BankAccount>(relaxed = true)
    private val card = mockk<CreditCardAccount>(relaxed = true) { every { closingDay } returns 20 }

    init {
        every { repository.insert(any()) } answers { firstArg() }
        every { repository.getAllByAccount(any()) } returns emptyList()
    }

    private fun date(month: Int, day: Int) = LocalDateTime.of(2026, month, day, 0, 0)

    private fun parcel(
        installment: String,
        date: LocalDateTime,
        account: BankAccount = bank,
        balance: Double = -100.0,
        description: String = "TV",
    ) = Transaction(
        party = party, account = account, category = Category(), subcategory = null,
        date = date, description = description, balance = balance,
        type = TransactionType.EXPENSE, installment = installment,
    )

    private fun existing(first: Int, remaining: Int, start: LocalDateTime) = Schedule(
        id = 7, party = party, account = bank, category = Category(), subcategory = null,
        startDate = start, description = "TV", balance = -100.0, type = TransactionType.EXPENSE,
        frequency = ScheduleFrequency.MONTHLY, dayOfMonth = start.dayOfMonth,
        installments = remaining, firstInstallment = first,
    )

    @Test
    fun `schedules the installments after the latest imported one`() {
        val imported = (1..4).map { parcel("$it/12", date(it, 10)) }

        val schedule = useCase.execute(imported, bank).single()

        assertEquals(date(5, 10), schedule.startDate)
        assertEquals(8, schedule.installments)
        assertEquals("5/12", schedule.installmentLabel(0))
        assertEquals("12/12", schedule.installmentLabel(7))
    }

    @Test
    fun `schedules nothing for single payments or finished purchases`() {
        val imported = listOf(parcel("1/1", date(1, 10)), parcel("3/3", date(3, 10), description = "Sofa"))

        assertTrue(useCase.execute(imported, bank).isEmpty())
        verify(exactly = 0) { repository.insert(any()) }
    }

    @Test
    fun `installment marker in the description does not split the purchase`() {
        val imported = listOf(
            parcel("1/3", date(1, 10), balance = -33.34, description = "TV - Parcela 1/3"),
            parcel("2/3", date(2, 10), balance = -33.33, description = "TV - Parcela 2/3"),
        )

        val schedule = useCase.execute(imported, bank).single()

        assertEquals("TV", schedule.description)
        assertEquals(1, schedule.installments)
    }

    @Test
    fun `identical purchases get one schedule each`() {
        val imported = listOf(parcel("1/3", date(1, 10)), parcel("1/3", date(1, 10)))

        assertEquals(2, useCase.execute(imported, bank).size)
    }

    @Test
    fun `repeated purchase date counts from the first installment`() {
        val imported = (1..3).map { parcel("$it/6", date(1, 10)) }

        assertEquals(date(4, 10), useCase.execute(imported, bank).single().startDate)
    }

    @Test
    fun `card charge after the closing day stays in the next invoice`() {
        val imported = listOf(parcel("2/5", date(1, 25), account = card))

        assertEquals(date(2, 25), useCase.execute(imported, card).single().startDate)
    }

    @Test
    fun `later statement moves the existing schedule forward`() {
        every { repository.getAllByAccount(bank) } returns listOf(existing(5, 8, date(5, 10)))
        val updated = slot<Schedule>()
        every { repository.update(capture(updated)) } just Runs

        useCase.execute(listOf(parcel("5/12", date(5, 10))), bank)

        assertEquals(date(6, 10), updated.captured.startDate)
        assertEquals(6, updated.captured.firstInstallment)
        assertEquals(7, updated.captured.installments)
        verify(exactly = 0) { repository.insert(any()) }
    }

    @Test
    fun `last installment removes the existing schedule`() {
        every { repository.getAllByAccount(bank) } returns listOf(existing(12, 1, date(12, 10)))

        useCase.execute(listOf(parcel("12/12", date(12, 10))), bank)

        verify { repository.delete(any()) }
    }

    @Test
    fun `importing the same statement again does not duplicate the schedule`() {
        every { repository.getAllByAccount(bank) } returns listOf(existing(5, 8, date(5, 10)))

        useCase.execute((1..4).map { parcel("$it/12", date(it, 10)) }, bank)

        verify(exactly = 0) { repository.insert(any()) }
        verify(exactly = 0) { repository.update(any()) }
    }
}
