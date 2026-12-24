package application.userPreference

import application.userPreference.usecases.ChangeDatabaseLocationUseCase
import application.userPreference.usecases.FakeAppSettingsRepository
import domain.contracts.IUserPreferenceRepository
import domain.entity.UserPreference
import kotlin.test.Test
import kotlin.test.assertEquals

class UserPreferenceHandlerCollapsedGroupsTest {

    private val repository = object : IUserPreferenceRepository {
        var stored = UserPreference()
        override fun get() = stored
        override fun update(userPreference: UserPreference) { stored = userPreference }
    }

    private val appSettings = FakeAppSettingsRepository("granawiz.db")
    private val handler = UserPreferenceHandler(repository, appSettings, ChangeDatabaseLocationUseCase(appSettings))

    @Test
    fun `no group is collapsed by default`() {
        assertEquals(emptySet(), handler.fetchCollapsedGroups())
    }

    @Test
    fun `collapsing and expanding updates the stored groups`() {
        handler.setGroupCollapsed(1, true)
        handler.setGroupCollapsed(2, true)
        handler.setGroupCollapsed(2, true)
        assertEquals(setOf(1L, 2L), handler.fetchCollapsedGroups())

        handler.setGroupCollapsed(1, false)
        assertEquals(setOf(2L), handler.fetchCollapsedGroups())

        handler.setGroupCollapsed(2, false)
        assertEquals("", repository.stored.collapsedGroups)
    }
}
