package application.party.usecases

import domain.entity.*
import domain.entity.account.*
import domain.enums.PartyType
import org.flywaydb.core.Flyway
import org.hibernate.Session
import org.hibernate.SessionFactory
import org.hibernate.cfg.Configuration
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/** Runs against a temporary SQLite database with the real migrations; never touches the user's database. */
class ReassignAndDeletePartyUseCaseTest {

    @TempDir
    lateinit var tmp: Path

    private lateinit var factory: SessionFactory
    private val useCase = ReassignAndDeletePartyUseCase()

    @BeforeEach
    fun setUp() {
        val url = "jdbc:sqlite:${tmp.resolve("test.db")}"
        Flyway.configure().dataSource(url, null, null).load().migrate()
        factory = Configuration().apply {
            listOf(
                Group::class, Tag::class, Party::class, PartyName::class, Transaction::class, Schedule::class,
                Category::class, Subcategory::class, BankAccount::class, CheckingAccount::class,
                CreditCardAccount::class, SavingsAccount::class, UserPreference::class,
            ).forEach { addAnnotatedClass(it.java) }
            setProperty("hibernate.connection.driver_class", "org.sqlite.JDBC")
            setProperty("hibernate.connection.url", "$url?foreign_keys=on")
            setProperty("hibernate.dialect", "org.hibernate.community.dialect.SQLiteDialect")
        }.buildSessionFactory()
    }

    @AfterEach
    fun tearDown() = factory.close()

    private fun <T> tx(block: (Session) -> T): T = factory.openSession().use { session ->
        val tx = session.beginTransaction()
        block(session).also { tx.commit() }
    }

    private fun party(name: String, vararg names: String): Party = tx { session ->
        Party(name = name, type = PartyType.RECEIVER).also { party ->
            names.forEach { party.partiesNames.add(PartyName(name = it, party = party)) }
            session.persist(party)
        }
    }

    private fun namesOf(party: Party): List<String> = tx { session ->
        session.find(Party::class.java, party.id).partiesNames.map { it.name }.sorted()
    }

    private fun exists(party: Party): Boolean = tx { it.find(Party::class.java, party.id) != null }

    private fun reassign(from: Party, to: Party) = tx { useCase.execute(it, from, to) }

    @Test
    fun `creates the removed party name on the target`() {
        val from = party("NETFLIX.COM")
        val to = party("Netflix", "NETFLIX*ASSINATURA")

        reassign(from, to)

        assertFalse(exists(from))
        assertEquals(listOf("NETFLIX*ASSINATURA", "NETFLIX.COM"), namesOf(to))
    }

    @Test
    fun `does not duplicate a name the target already has`() {
        val from = party("NETFLIX.COM")
        val to = party("Netflix", "NETFLIX.COM")

        reassign(from, to)

        assertFalse(exists(from))
        assertEquals(listOf("NETFLIX.COM"), namesOf(to))
    }

    @Test
    fun `moves the name when the removed party had it as an associated name`() {
        val from = party("NETFLIX.COM", "NETFLIX.COM", "OUTRO")
        val to = party("Netflix")

        reassign(from, to)

        assertFalse(exists(from))
        assertEquals(listOf("NETFLIX.COM"), namesOf(to))
    }

    @Test
    fun `leaves a name owned by a third party untouched`() {
        val from = party("NETFLIX.COM")
        val to = party("Netflix")
        val third = party("Streaming", "NETFLIX.COM")

        reassign(from, to)

        assertFalse(exists(from))
        assertEquals(emptyList<String>(), namesOf(to))
        assertEquals(listOf("NETFLIX.COM"), namesOf(third))
    }

    @Test
    fun `schedules follow to the target`() {
        val from = party("NETFLIX.COM")
        val to = party("Netflix")
        tx { session ->
            session.createNativeMutationQuery(
                "INSERT INTO tbl_schedules (party_id, start_date, description, balance, type, frequency) " +
                    "VALUES (${from.id}, '2026-01-01 00:00:00', 'x', 10, 'EXPENSE', 'MONTHLY')"
            ).executeUpdate()
        }

        reassign(from, to)

        assertFalse(exists(from))
        val owner = tx {
            it.createNativeQuery("SELECT party_id FROM tbl_schedules", Long::class.javaObjectType).singleResult
        }
        assertEquals(to.id, owner)
    }

    @Test
    fun `transactions follow to the target`() {
        val from = party("NETFLIX.COM")
        val to = party("Netflix")
        tx { session ->
            session.createNativeMutationQuery(
                "INSERT INTO tbl_transactions (party_id, date, description, balance, type) " +
                    "VALUES (${from.id}, '2026-01-01 00:00:00', 'x', 10, 'EXPENSE')"
            ).executeUpdate()
        }

        reassign(from, to)

        val owner = tx {
            it.createNativeQuery("SELECT party_id FROM tbl_transactions", Long::class.javaObjectType).singleResult
        }
        assertEquals(to.id, owner)
    }
}
