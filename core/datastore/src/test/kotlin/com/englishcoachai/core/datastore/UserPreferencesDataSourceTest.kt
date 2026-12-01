package com.englishcoachai.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.englishcoachai.core.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UserPreferencesDataSourceTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun defaultsAndUpdates() = runTest(UnconfinedTestDispatcher()) {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val ds = UserPreferencesDataSource(PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { tmp.newFile("p.preferences_pb") })
        val defaults = ds.preferences.first()
        assertEquals(30, defaults.sessionMinutes)
        assertFalse("Aucun consentement par défaut", defaults.voiceRecordingConsent || defaults.cloudAiConsent || defaults.modelTrainingConsent)

        ds.setThemeMode(ThemeMode.DARK)
        ds.setSessionMinutes(45)
        ds.setReminder(true, 25, 70)
        val p = ds.preferences.first()
        assertEquals(ThemeMode.DARK, p.themeMode)
        assertEquals(45, p.sessionMinutes)
        assertEquals(23, p.reminderHour)
        assertEquals(59, p.reminderMinute)
    }
}
