package viewModel

import domain.entity.Category
import domain.entity.Subcategory
import domain.enums.CategoryType
import application.category.CategoryHandler
import infrastructure.di.ApplicationContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import viewModel.shared.AppEvents
import viewModel.shared.UiEvent

class CategoryViewModel(private val categoryHandler: CategoryHandler = ApplicationContainer.categoryHandler) {

    private val _categories = MutableStateFlow(emptyList<Category>())
    val categories: StateFlow<List<Category>> = _categories.asStateFlow()
    fun getCategories(type: CategoryType) {
        runCatching {
            _categories.value = categoryHandler.fetchCategories(type)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    private val _subcategories = MutableStateFlow(emptyList<Subcategory>())
    val subcategories: StateFlow<List<Subcategory>> = _subcategories.asStateFlow()
    fun getSubcategories(category: Category) {
        runCatching {
            _subcategories.value = categoryHandler.fetchSubcategories(category)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    private val _selectedCategory = MutableStateFlow(Category())
    val selectedCategory: StateFlow<Category> = _selectedCategory.asStateFlow()
    fun selectCategory(category: Category) { _selectedCategory.value = category }

    private val _selectedSubcategory = MutableStateFlow<Subcategory?>(null)
    val selectedSubcategory: StateFlow<Subcategory?> = _selectedSubcategory.asStateFlow()
    fun selectSubcategory(subcategory: Subcategory?) { _selectedSubcategory.value = subcategory }

    private val _selectedType = MutableStateFlow(CategoryType.INCOME)
    val selectedType: StateFlow<CategoryType> = _selectedType.asStateFlow()
    fun selectType(type: CategoryType) {
        if (_selectedType.value != type) clearSelection()
        _selectedType.value = type
    }

    private fun clearSelection() {
        _selectedCategory.value = Category()
        _subcategories.value = emptyList()
    }

    fun deleteCategory(category: Category) {
        runCatching {
            val error = categoryHandler.deleteCategory(category)
            if (error != null) AppEvents.emit(UiEvent.Error(error))
            else onCategoryRemoved(category)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun hasTransactions(category: Category): Boolean? {
        return runCatching { categoryHandler.hasTransactions(category) }
            .onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
            .getOrNull()
    }

    fun reassignAndDelete(from: Category, to: Category) {
        runCatching {
            categoryHandler.reassignAndDelete(from, to)
            onCategoryRemoved(from)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    private fun onCategoryRemoved(category: Category) {
        getCategories(category.type)
        if (_selectedCategory.value.id == category.id) clearSelection()
    }

    fun deleteSubcategory(subcategory: Subcategory): Boolean {
        return runCatching {
            categoryHandler.deleteSubcategory(subcategory)
            getCategories(subcategory.category.type)
            getSubcategories(subcategory.category)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }.isSuccess
    }

    fun addCategory(category: Category) {
        runCatching {
            categoryHandler.addCategory(category)
            getCategories(category.type)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun addSubcategory(subcategory: Subcategory) {
        runCatching {
            categoryHandler.addSubcategory(subcategory)
            getCategories(subcategory.category.type)
            getSubcategories(subcategory.category)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun updateCategory(category: Category, name: String? = null, icon: String? = null) {
        runCatching {
            categoryHandler.updateCategory(category, name, icon)
            getCategories(category.type)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }

    fun updateSubcategory(subcategory: Subcategory, name: String) {
        runCatching {
            categoryHandler.updateSubcategory(subcategory, name)
            getSubcategories(subcategory.category)
        }.onFailure { AppEvents.emit(UiEvent.Error(it.localizedMessage ?: "Erro desconhecido")) }
    }
}
