package viewModel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import domain.entity.Group
import domain.entity.account.BankAccount
import domain.entity.account.CheckingAccount
import domain.entity.account.CreditCardAccount
import domain.entity.account.SavingsAccount
import domain.enums.AccountType
import application.account.AccountHandler
import infrastructure.di.ApplicationContainer

class AccountFormViewModel(private val accountHandler: AccountHandler = ApplicationContainer.accountHandler) {

    var id by mutableStateOf(0L)
    var type by mutableStateOf(AccountType.CHECKING)
    var name by mutableStateOf("")
    var icon by mutableStateOf("_default.svg")
    var iconSvg by mutableStateOf<String?>(null)
    var balance by mutableStateOf(0.0)
    var limit by mutableStateOf(0.0)
    var group by mutableStateOf(Group())
    var description by mutableStateOf("")
    var position by mutableStateOf(0)
    var closingDay by mutableStateOf(0)
    var dueDay by mutableStateOf(0)

    // Stored values of the account being edited; both stay zero for a new account.
    private var storedBalance = 0.0
    private var storedOpenBalance = 0.0


    fun initializeFromAccount(account: BankAccount) {
        account.let {
            id = it.id
            type = it.type
            icon = it.icon
            iconSvg = it.iconSvg
            name = it.name
            group = it.group
            description = it.description
            position = it.position
            storedBalance = it.balance
        }
        when (account.type) {
            AccountType.CHECKING -> {
                (account as CheckingAccount).let {
                    balance = it.openBalance
                    storedOpenBalance = it.openBalance
                    limit = it.overdraftLimit
                }
            }

            AccountType.SAVINGS -> {
                (account as SavingsAccount).let {
                    balance = it.openBalance
                    storedOpenBalance = it.openBalance
                }
            }

            AccountType.CREDIT_CARD -> {
                (account as CreditCardAccount).let {
                    limit = it.creditLimit
                    closingDay = it.closingDay
                    dueDay = it.dueDay
                }
            }
        }
    }

    fun saveAccount() {
        // The form's balance is the opening balance: only its change affects the current balance.
        val currentBalance = storedBalance + (balance - storedOpenBalance)
        val account: BankAccount = when (type) {
            AccountType.CHECKING -> CheckingAccount(
                id = id, name = name, description = description,
                position = position, icon = icon, iconSvg = iconSvg,
                balance = currentBalance, group = group, openBalance = balance, overdraftLimit = limit,
            )
            AccountType.SAVINGS -> SavingsAccount(
                id = id, name = name, description = description,
                position = position, icon = icon, iconSvg = iconSvg,
                balance = currentBalance, group = group, openBalance = balance,
            )
            AccountType.CREDIT_CARD -> CreditCardAccount(
                id = id, name = name, description = description,
                position = position, icon = icon, iconSvg = iconSvg,
                balance = storedBalance, group = group, creditLimit = limit,
                closingDay = closingDay, dueDay = dueDay,
            )
        }
        accountHandler.saveAccount(account)
    }
}