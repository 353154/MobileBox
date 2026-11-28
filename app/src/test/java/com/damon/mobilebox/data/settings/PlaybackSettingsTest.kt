package com.damon.mobilebox.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.damon.mobilebox.data.tmdb.TmdbConfig
import com.damon.mobilebox.data.tmdb.TmdbRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class PlaybackSettingsTest {
    @Test
    fun storedKeyAndExplicitSavesResetTmdbAfterPublishingTheKey() {
        val key = stringPreferencesKey("custom_tmdb_key")
        val language = stringPreferencesKey("tmdb_source_language")
        val store = MemoryStore(preferencesOf(key to "  test-key  ", language to "TW"))
        val appliedKeys = LinkedBlockingQueue<String>()
        TmdbConfig.markInvalid()
        PlaybackSettings.init(store) {
            TmdbRepository.onApiKeyChanged()
            appliedKeys.add(PlaybackSettings.prefs.customTmdbKey)
        }

        assertEquals("test-key", appliedKeys.poll(5, TimeUnit.SECONDS))
        assertEquals(TmdbRegionFilter.TW, PlaybackSettings.prefs.tmdbLanguage)
        assertEquals("test-key", TmdbConfig.ACCESS_TOKEN)
        assertFalse(TmdbConfig.tokenInvalid)

        TmdbConfig.markInvalid()
        PlaybackSettings.setCustomTmdbKey(" test-key ")
        assertFalse(TmdbConfig.tokenInvalid)
        assertEquals("test-key", appliedKeys.poll())
        runBlocking { withTimeout(5_000) { store.data.first { it[key] == "test-key" } } }

        TmdbConfig.markInvalid()
        PlaybackSettings.setCustomTmdbKey("   ")
        assertFalse(TmdbConfig.tokenInvalid)
        assertEquals("", appliedKeys.poll())
        assertTrue(TmdbConfig.ACCESS_TOKEN == TmdbConfig.DEFAULT_TOKEN)
        runBlocking { withTimeout(5_000) { store.data.first { it[key] == "" } } }

        // 同一份状态里的开关互不覆盖：两次写入后读到的仍是两份新值。
        val pip = booleanPreferencesKey("pip_enabled")
        val background = booleanPreferencesKey("background_play_enabled")
        PlaybackSettings.setPipEnabled(false)
        PlaybackSettings.setBackgroundPlayEnabled(true)
        assertEquals(false, PlaybackSettings.prefs.pipEnabled)
        assertEquals(true, PlaybackSettings.prefs.backgroundPlayEnabled)
        assertEquals("", PlaybackSettings.prefs.customTmdbKey)
        runBlocking {
            withTimeout(5_000) {
                store.data.first { it[pip] == false && it[background] == true }
            }
        }
    }

    private class MemoryStore(initial: Preferences) : DataStore<Preferences> {
        private val mutex = Mutex()
        override val data = MutableStateFlow(initial)

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            mutex.withLock { transform(data.value).also { data.value = it } }
    }
}
