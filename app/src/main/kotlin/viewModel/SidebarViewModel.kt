package viewModel

import domain.entity.Group
import domain.entity.account.BankAccount
import application.account.AccountHandler
import infrastructure.di.ApplicationContainer
import application.group.GroupHandler
import application.userPreference.UserPreferenceHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import viewModel.shared.AppEvents
import viewModel.shared.UiEvent

class SidebarViewModel(
    private val groupHandler: GroupHandler = ApplicationContainer.groupHandler,
    private val accountHandler: AccountHandler = ApplicationContainer.accountHandler,
    private val userPreferenceHandler: UserPreferenceHandler = ApplicationContainer.userPreferenceHandler,
) {

    private val _total = MutableStateFlow(0.0)
    val total: StateFlow<Double> = _total.asStateFlow()
    fun getTotal() {
        runCatching {
            _total.value = groupHandler.fetchTotalBalance()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    private val _groups = MutableStateFlow(emptyList<Group>())
    val groups: StateFlow<List<Group>> = _groups.asStateFlow()
    fun getGroups() {
        runCatching {
            _groups.value = groupHandler.fetchGroups()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    private val _collapsedGroups = MutableStateFlow(emptySet<Long>())
    val collapsedGroups: StateFlow<Set<Long>> = _collapsedGroups.asStateFlow()
    private fun getCollapsedGroups() {
        runCatching {
            _collapsedGroups.value = userPreferenceHandler.fetchCollapsedGroups()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun toggleGroup(group: Group) {
        val collapsed = group.id !in _collapsedGroups.value
        _collapsedGroups.value = if (collapsed) _collapsedGroups.value + group.id else _collapsedGroups.value - group.id
        runCatching {
            userPreferenceHandler.setGroupCollapsed(group.id, collapsed)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun fetchGroupBalance(group: Group): Double {
        return runCatching { groupHandler.fetchGroupBalance(group) }
            .onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
            .getOrDefault(0.0)
    }

    fun renameGroup(group: Group, name: String) {
        runCatching {
            groupHandler.renameGroup(group, name); getGroups()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun moveGroupPosition(group: Group, direction: Int) {
        runCatching {
            groupHandler.moveGroupPosition(_groups.value, group, direction); getGroups()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun moveAccountPosition(account: BankAccount, direction: Int) {
        runCatching {
            accountHandler.moveAccountPosition(_groups.value, account, direction); getGroups()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun deleteGroup(group: Group) {
        runCatching {
            groupHandler.deleteGroup(group); getGroups()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun addNewGroup(name: String) {
        runCatching {
            groupHandler.addNewGroup(name); getGroups()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun deleteAccount(account: BankAccount) {
        runCatching {
            accountHandler.deleteAccount(account); reload()
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun reload() {
        getGroups(); getTotal()
    }

    init {
        getCollapsedGroups()
        reload()
    }
}
