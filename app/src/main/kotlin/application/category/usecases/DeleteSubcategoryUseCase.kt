package application.category.usecases

import domain.entity.Subcategory
import infrastructure.config.transactional
import org.hibernate.Session

class DeleteSubcategoryUseCase {

    fun execute(subcategory: Subcategory) = transactional { session -> execute(session, subcategory) }

    internal fun execute(session: Session, subcategory: Subcategory) {
        val managed = session.find(Subcategory::class.java, subcategory.id)

        listOf("Transaction", "Schedule").forEach { entity ->
            session.createMutationQuery(
                "UPDATE $entity e SET e.category = :category, e.subcategory = null WHERE e.subcategory = :subcategory"
            ).setParameter("category", managed.category)
                .setParameter("subcategory", managed)
                .executeUpdate()
        }

        session.remove(managed)
    }
}
