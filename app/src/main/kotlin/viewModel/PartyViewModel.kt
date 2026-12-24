package viewModel

import androidx.compose.runtime.derivedStateOf
import application.party.usecases.ImportPartiesFromCsvUseCase
import domain.entity.Party
import domain.entity.PartyName
import domain.enums.PartyType
import application.party.PartyHandler
import infrastructure.di.ApplicationContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.slf4j.LoggerFactory
import viewModel.shared.AppEvents
import viewModel.shared.UiEvent
import java.io.File

class PartyViewModel(type: PartyType, private val partyHandler: PartyHandler = ApplicationContainer.partyHandler) {

    var errorMessage = derivedStateOf { partyHandler.errorMessage }
    fun clearError() {
        partyHandler.clearError()
    }

    private val logger = LoggerFactory.getLogger(PartyViewModel::class.java)

    private fun reportFailure(error: Throwable) {
        logger.error("Falha em operação de pagador/recebedor", error)
        AppEvents.emit(UiEvent.Error(error.localizedMessage ?: "Erro desconhecido"))
    }

    private val _selectedParty = MutableStateFlow<Party?>(null)
    val selectedParty: StateFlow<Party?> = _selectedParty.asStateFlow()
    fun selectParty(party: Party?) { _selectedParty.value = party }

    private val _selectedName = MutableStateFlow<PartyName?>(null)
    val selectedName: StateFlow<PartyName?> = _selectedName.asStateFlow()
    fun selectName(name: PartyName?) { _selectedName.value = name }

    private val _selectedType = MutableStateFlow(type)
    val selectedType: StateFlow<PartyType> = _selectedType.asStateFlow()

    private val _parties = MutableStateFlow(emptyList<Party>())
    val parties: StateFlow<List<Party>> = _parties.asStateFlow()
    fun getParties() {
        runCatching {
            _parties.value = partyHandler.fetchParties(_selectedType.value)
        }.onFailure(::reportFailure)
    }

    private val _partyNames = MutableStateFlow(emptyList<PartyName>())
    val partyNames: StateFlow<List<PartyName>> = _partyNames.asStateFlow()
    fun getNames() {
        runCatching {
            _partyNames.value = partyHandler.fetchNames(_selectedParty.value)
        }.onFailure(::reportFailure)
    }

    fun deleteParty(party: Party): Boolean {
        clearError()
        return runCatching {
            val success = partyHandler.deleteParty(party)
            if (success) getParties()
            success
        }.onFailure(::reportFailure)
         .getOrDefault(false)
    }

    fun hasTransactions(party: Party): Boolean {
        return runCatching { partyHandler.hasTransactions(party) }
            .onFailure(::reportFailure)
            .getOrDefault(false)
    }

    fun reassignAndDelete(from: Party, to: Party) {
        runCatching {
            partyHandler.reassignAndDelete(from, to)
            getParties()
            if (_selectedParty.value?.id == from.id) _selectedParty.value = null
            getNames()
        }.onFailure(::reportFailure)
    }

    fun deleteName(partyName: PartyName) {
        runCatching {
            partyHandler.deleteName(partyName)
            getNames()
        }.onFailure(::reportFailure)
    }

    fun addParty(name: String): Boolean {
        clearError()
        return runCatching {
            val newParty = partyHandler.addParty(name, _selectedType.value) ?: return@runCatching false
            getParties()
            _selectedParty.value = newParty
            true
        }.onFailure(::reportFailure)
         .getOrDefault(false)
    }

    fun updateParty(party: Party, name: String): Boolean {
        clearError()
        return runCatching {
            val updatedParty = partyHandler.updateParty(party, name) ?: return@runCatching false
            getParties()
            _selectedParty.value = updatedParty
            true
        }.onFailure(::reportFailure)
         .getOrDefault(false)
    }

    fun addName(name: String): Boolean {
        clearError()
        return runCatching {
            val newPartyName = partyHandler.addName(name, _selectedParty.value!!) ?: return@runCatching false
            getParties(); getNames()
            _selectedName.value = newPartyName
            true
        }.onFailure(::reportFailure)
         .getOrDefault(false)
    }

    fun updateName(partyName: PartyName, name: String): Boolean {
        clearError()
        return runCatching {
            val updatedPartyName = partyHandler.updateName(partyName, name) ?: return@runCatching false
            getParties(); getNames()
            _selectedName.value = updatedPartyName
            true
        }.onFailure(::reportFailure)
         .getOrDefault(false)
    }

    fun exportToCsv(parties: List<Party>, file: File) {
        runCatching {
            partyHandler.exportToCsv(parties, file)
        }.onFailure(::reportFailure)
    }

    fun importFromCsv(file: File): ImportPartiesFromCsvUseCase.Report? {
        return runCatching {
            val report = partyHandler.importFromCsv(file, _selectedType.value)
            getParties()
            report
        }.onFailure(::reportFailure)
         .getOrNull()
    }
}
