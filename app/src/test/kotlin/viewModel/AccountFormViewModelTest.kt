package viewModel

import application.account.AccountHandler
import domain.entity.Group
import domain.entity.account.BankAccount
import domain.entity.account.CheckingAccount
import domain.entity.account.CreditCardAccount
import domain.entity.account.SavingsAccount
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class AccountFormViewModelTest {

    private val saved = slot<BankAccount>()
    private val handler = mockk<AccountHandler> { every { saveAccount(capture(saved)) } returns Unit }
    private val viewModel = AccountFormViewModel(handler)
    private val newGroup = Group(id = 2, name = "Novo")

    private val checking = CheckingAccount(
        id = 1, name = "Conta", position = 1, icon = "_default.svg",
        balance = 250.0, group = Group(id = 1), openBalance = 100.0,
    )

    private fun moveToNewGroup(account: BankAccount) {
        viewModel.initializeFromAccount(account)
        viewModel.group = newGroup
        viewModel.saveAccount()
    }

    @Test
    fun `moving a credit card to another group keeps its balance`() {
        moveToNewGroup(
            CreditCardAccount(
                id = 1, name = "Cartao", description = "", position = 1, icon = "_default.svg",
                balance = -80.0, group = Group(id = 1), creditLimit = 1000.0, closingDay = 1, dueDay = 10,
            )
        )

        assertEquals(-80.0, saved.captured.balance)
        assertEquals(newGroup, saved.captured.group)
    }

    @Test
    fun `moving a checking account keeps current and opening balances`() {
        moveToNewGroup(checking)

        val account = saved.captured as CheckingAccount
        assertEquals(250.0, account.balance)
        assertEquals(100.0, account.openBalance)
    }

    @Test
    fun `moving a savings account keeps current and opening balances`() {
        moveToNewGroup(
            SavingsAccount(
                id = 1, name = "Poupanca", description = "", position = 1, icon = "_default.svg",
                balance = 250.0, group = Group(id = 1), openBalance = 100.0,
            )
        )

        val account = saved.captured as SavingsAccount
        assertEquals(250.0, account.balance)
        assertEquals(100.0, account.openBalance)
    }

    @Test
    fun `changing the opening balance shifts the current balance by the difference`() {
        viewModel.initializeFromAccount(checking)
        viewModel.balance = 150.0
        viewModel.saveAccount()

        assertEquals(300.0, saved.captured.balance)
        assertEquals(150.0, (saved.captured as CheckingAccount).openBalance)
    }
}
