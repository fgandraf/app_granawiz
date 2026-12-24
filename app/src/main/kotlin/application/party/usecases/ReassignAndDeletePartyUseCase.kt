package application.party.usecases

import domain.entity.Party
import domain.entity.PartyName
import infrastructure.config.transactional
import org.hibernate.Session

class ReassignAndDeletePartyUseCase {

    fun execute(from: Party, to: Party) = transactional { session -> execute(session, from, to) }

    internal fun execute(session: Session, from: Party, to: Party) {
        // Loaded by id instead of merged: merging would write the detached (possibly stale) names back.
        val managedTo = session.find(Party::class.java, to.id)
        val managedFrom = session.find(Party::class.java, from.id)

        listOf("Transaction", "Schedule").forEach { entity ->
            session.createMutationQuery("UPDATE $entity e SET e.party = :to WHERE e.party = :from")
                .setParameter("to", managedTo)
                .setParameter("from", managedFrom)
                .executeUpdate()
        }

        keepNameOnTarget(session, managedFrom, managedTo)
        session.remove(managedFrom)
    }

    /**
     * Associates the removed party's name with the target, so future imports still resolve to it.
     * Associated names are unique across all parties: one already owned by a third party is left alone.
     */
    private fun keepNameOnTarget(session: Session, from: Party, to: Party) {
        // Must run before `from.partiesNames` is loaded, otherwise the removal would cascade to the moved name.
        session.createMutationQuery("UPDATE PartyName n SET n.party = :to WHERE n.party = :from AND n.name = :name")
            .setParameter("to", to)
            .setParameter("from", from)
            .setParameter("name", from.name)
            .executeUpdate()

        val nameExists = session.createSelectionQuery(
            "SELECT COUNT(n) FROM PartyName n WHERE n.name = :name", Long::class.javaObjectType
        ).setParameter("name", from.name).singleResult > 0

        if (!nameExists) session.persist(PartyName(name = from.name, party = to))
    }
}
