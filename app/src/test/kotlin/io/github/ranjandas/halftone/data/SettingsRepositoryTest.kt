package io.github.ranjandas.halftone.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.ranjandas.halftone.core.HalftoneStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `persists only non-default diffs and resets cleanly`() = runTest {
        val ds = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("test_settings.preferences_pb") },
        )
        val repo = SettingsRepository(ds)
        val defaultOrder = listOf("YouTube", "Netflix")

        val initialStore = repo.storeFlow.first()
        assertEquals(HalftoneStore(), initialStore)

        repo.updateCurrentProfileSettings(defaultOrder, emptyList()) { s ->
            s.copy(theme = "moss", unit = "F", h24 = true)
        }

        val afterUpdate = repo.storeFlow.first()
        val effective = SettingsRepository.effectiveSettings(afterUpdate, defaultOrder, emptyList())
        assertEquals("moss", effective.theme)
        assertEquals("F", effective.unit)
        assertTrue(effective.h24)
        // Diff should leave untouched fields null in patch
        val patch = afterUpdate.data["you"]
        assertEquals("moss", patch?.theme)
        assertEquals(null, patch?.pattern)

        repo.resetCurrentProfile()
        val afterReset = repo.storeFlow.first()
        val resetEffective = SettingsRepository.effectiveSettings(afterReset, defaultOrder, emptyList())
        assertEquals("auto", resetEffective.theme)
        assertEquals("C", resetEffective.unit)
        assertFalse(resetEffective.h24)
    }
}
