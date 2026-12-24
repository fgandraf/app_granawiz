package application.category.usecases

import domain.entity.*
import domain.entity.account.*
import domain.enums.CategoryType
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
class ReassignAndDeleteCategoryUseCaseTest {

    @TempDir
    lateinit var tmp: Path

    private lateinit var factory: SessionFactory
    private val useCase = ReassignAndDeleteCategoryUseCase()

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

    private fun category(name: String, type: CategoryType = CategoryType.EXPENSE, vararg subs: String): Category =
        tx { session ->
            Category(type = type, name = name).also { category ->
                subs.forEach { category.subcategories.add(Subcategory(name = it, category = category)) }
                session.persist(category)
            }
        }

    private fun insertRecords(category: Category) = tx { session ->
        val subId = category.subcategories.first().id
        session.createNativeMutationQuery(
            "INSERT INTO tbl_transactions (category_id, subcategory_id, date, description, balance, type) " +
                "VALUES (${category.id}, $subId, '2026-01-01 00:00:00', 'x', 10, 'EXPENSE')"
        ).executeUpdate()
        session.createNativeMutationQuery(
            "INSERT INTO tbl_schedules (category_id, subcategory_id, start_date, description, balance, type, frequency) " +
                "VALUES (${category.id}, $subId, '2026-01-01 00:00:00', 'x', 10, 'EXPENSE', 'MONTHLY')"
        ).executeUpdate()
    }

    private fun references(table: String): Pair<Long, Long?> = tx { session ->
        val row = session.createNativeQuery("SELECT category_id, subcategory_id FROM $table", Array<Any?>::class.java)
            .singleResult
        (row[0] as Number).toLong() to (row[1] as Number?)?.toLong()
    }

    private fun exists(category: Category): Boolean = tx { it.find(Category::class.java, category.id) != null }

    private fun reassign(from: Category, to: Category) = tx { useCase.execute(it, from, to) }

    @Test
    fun `moves transactions and schedules to the target and removes the category`() {
        val from = category("Lazer", subs = arrayOf("Cinema"))
        val to = category("Outros")
        insertRecords(from)

        reassign(from, to)

        assertFalse(exists(from))
        assertEquals(to.id to null, references("tbl_transactions"))
        assertEquals(to.id to null, references("tbl_schedules"))
    }

    @Test
    fun `rejects a target of another type`() {
        val from = category("Lazer")
        val to = category("Salário", CategoryType.INCOME)

        assertThrows(IllegalArgumentException::class.java) { reassign(from, to) }
        assertTrue(exists(from))
    }

    @Test
    fun `rejects the removed category as target`() {
        val from = category("Lazer")

        assertThrows(IllegalArgumentException::class.java) { reassign(from, from) }
        assertTrue(exists(from))
    }
}
