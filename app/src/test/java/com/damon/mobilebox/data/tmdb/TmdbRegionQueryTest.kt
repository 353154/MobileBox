package com.damon.mobilebox.data.tmdb

import com.damon.mobilebox.data.settings.TmdbRegionFilter
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class TmdbRegionQueryTest {
    @Test
    fun discoverUsesExplicitRegionThenGlobalSettingThenSystemLocale() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.UK)
            assertEquals(mapOf("with_origin_country" to "GB"), TmdbRegionFilter.FOLLOW.queryParams())
            assertEquals(
                mapOf("with_original_language" to "ja"),
                TmdbRegionFilter.FOLLOW.queryParams(TmdbRegionFilter.JA)
            )
            assertEquals(
                mapOf("with_origin_country" to "TW"),
                TmdbRegionFilter.TW.queryParams(TmdbRegionFilter.KO)
            )
        } finally {
            Locale.setDefault(original)
        }
    }
}
