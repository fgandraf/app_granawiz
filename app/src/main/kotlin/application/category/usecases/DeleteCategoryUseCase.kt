package application.category.usecases

import domain.contracts.ICategoryRepository
import domain.entity.Category

class DeleteCategoryUseCase(private val categoryRepository: ICategoryRepository) {

    fun execute(category: Category): String? {
        if (categoryRepository.hasTransactions(category))
            return "Esta categoria possui transações vinculadas e não pode ser excluída."
        categoryRepository.delete(category)
        return null
    }
}
