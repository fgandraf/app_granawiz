package application.category.usecases

import domain.entity.Category
import infrastructure.config.transactional
import org.hibernate.Session

class ReassignAndDeleteCategoryUseCase {

    fun execute(from: Category, to: Category) = transactional { session -> execute(session, from, to) }

    internal fun execute(session: Session, from: Category, to: Category) {
        require(from.id != to.id) { "A categoria de destino deve ser diferente da removida." }
        require(from.type == to.type) { "A categoria de destino deve ser do mesmo tipo da removida." }

        val managedTo = session.find(Category::class.java, to.id)
        val managedFrom = session.find(Category::class.java, from.id)

        // Subcategories are removed along with their category, so the moved records lose it.
        listOf("Transaction", "Schedule").forEach { entity ->
            session.createMutationQuery(
                "UPDATE $entity e SET e.category = :to, e.subcategory = null WHERE e.category = :from"
            ).setParameter("to", managedTo)
                .setParameter("from", managedFrom)
                .executeUpdate()
        }

        session.remove(managedFrom)
    }
}
