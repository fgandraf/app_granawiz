package viewModel

import application.account.AccountHandler
import application.account.usecases.UpdateAccountBalanceUseCase
import application.schedule.ScheduleHandler
import application.transaction.TransactionHandler
import domain.contracts.IAccountRepository
import domain.contracts.ITransactionRepository
import domain.entity.*
import domain.entity.account.BankAccount
import domain.enums.*
import io.mockk.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class TransactionFormViewModelTest {

    private val accountRepository = mockk<IAccountRepository>(relaxed = true)
    private val transactionRepository = mockk<ITransactionRepository>(relaxed = true)
    private val transactionHandler = mockk<TransactionHandler>(relaxed = true)
    private val scheduleHandler = mockk<ScheduleHandler>(relaxed = true)
    private val accountHandler = AccountHandler(
        accountRepository = accountRepository,
        transactionRepository = transactionRepository,
        scheduleRepository = mockk(relaxed = true),
        moveAccountPosition = mockk(relaxed = true),
        updateAccountBalance = UpdateAccountBalanceUseCase(accountRepository),
        saveAccount = mockk(relaxed = true),
    )
    private val viewModel = TransactionFormViewModel(scheduleHandler, transactionHandler, accountHandler)

    private val account = BankAccount(
        id = 2L, type = AccountType.CHECKING, name = "Conta", icon = "", balance = 0.0, position = 0, group = Group()
    )

    private fun transaction(id: Long, balance: Double) = Transaction(
        id = id, party = Party(id = 1L, name = "P", type = PartyType.RECEIVER), account = account,
        category = mockk(relaxed = true) { every { this@mockk.id } returns 1L }, subcategory = null,
        date = LocalDateTime.now(), description = "", balance = balance, type = TransactionType.EXPENSE,
    )

    private fun stubAccount() {
        every { accountRepository.getAccountById(2L) } returns account
        every { transactionRepository.getAllByAccount(account) } returns
            listOf(transaction(1L, -30.0), transaction(2L, -20.0))
    }

    @Test
    fun `editing a transaction recalculates its own account after saving`() {
        stubAccount()
        viewModel.loadFromTransaction(transaction(1L, -10.0))
        viewModel.updateBalance("30,00")

        viewModel.save()

        assertEquals(-50.0, account.balance)
        verifyOrder {
            transactionHandler.saveTransaction(match { it.id == 1L && it.balance == -30.0 })
            transactionRepository.getAllByAccount(account)
            accountRepository.update(account)
        }
    }

    @Test
    fun `new entry also recalculates the account`() {
        stubAccount()
        viewModel.loadFromTransaction(transaction(1L, -10.0))
        viewModel.transactionId = 0L

        viewModel.save()

        verify { scheduleHandler.saveSchedule(any()) }
        assertEquals(-50.0, account.balance)
    }

    @Test
    fun `editing keeps the flag and the transfer mark`() {
        stubAccount()
        viewModel.loadFromTransaction(transaction(1L, -10.0).copy(isTransfer = true, isFlagged = true))
        viewModel.save()

        viewModel.loadFromTransaction(transaction(2L, -20.0))
        viewModel.save()

        verify { transactionHandler.saveTransaction(match { it.id == 1L && it.isTransfer && it.isFlagged }) }
        verify { transactionHandler.saveTransaction(match { it.id == 2L && !it.isTransfer && !it.isFlagged }) }
        verify(exactly = 0) { transactionHandler.saveTransfer(any(), any(), any(), any(), any()) }
    }
}
