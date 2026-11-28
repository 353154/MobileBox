package com.damon.mobilebox.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleNormalizerTest {
    @Test
    fun normalizeStripsQualityTagsBracketsSeasonsAndPunctuation() {
        assertEquals("流浪地球2", TitleNormalizer.normalize("流浪地球2 国语版 1080p"))
        assertEquals("三体", TitleNormalizer.normalize("三体 (2023)"))
        assertEquals("庆余年", TitleNormalizer.normalize("庆余年第二季"))
        assertEquals("spidermannowayhome", TitleNormalizer.normalize("Spider-Man: No Way Home"))
        assertEquals("", TitleNormalizer.normalize("  "))
    }

    @Test
    fun stripTrailingYearOnlyRemovesFourDigitTailOnLongerTitles() {
        assertEquals("我们的宿舍", TitleNormalizer.stripTrailingYear("我们的宿舍2025"))
        assertEquals("abc", TitleNormalizer.stripTrailingYear("abc2025"))
        // 标题本身就只有年份时不剥离，避免归一为空串。
        assertEquals("1999", TitleNormalizer.stripTrailingYear("1999"))
        // 单字标题加年份恰好 5 位，不满足长度条件，保持原样（现行行为）。
        assertEquals("短2025", TitleNormalizer.stripTrailingYear("短2025"))
    }

    @Test
    fun extractYearTakesFirstFourDigitsWithinRange() {
        assertEquals(2023, TitleNormalizer.extractYear("2023-05-01"))
        assertEquals(2024, TitleNormalizer.extractYear("2024"))
        assertNull(TitleNormalizer.extractYear("S01E01"))
        assertNull(TitleNormalizer.extractYear(""))
    }
}
