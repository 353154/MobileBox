package com.damon.mobilebox.data.tmdb

import org.junit.Assert.assertEquals
import org.junit.Test

class TmdbPersonRoleTest {

    @Test
    fun knownDepartmentsMapToChineseLabels() {
        assertEquals("演员", tmdbDepartmentLabel("Acting", "影人"))
        assertEquals("导演", tmdbDepartmentLabel("Directing", "影人"))
        assertEquals("编剧", tmdbDepartmentLabel("Writing", "影人"))
        assertEquals("制片", tmdbDepartmentLabel("Production", "影人"))
    }

    /** D-16 的回归点：搜索页曾漏掉 Production，同一个人在热门人物页是「制片」、
     *  在搜索页却落到默认值。现在两处共用这张表，只有 fallback 不同。 */
    @Test
    fun productionIsLabeledEvenWhereFallbackDiffers() {
        assertEquals("制片", tmdbDepartmentLabel("Production", "演员"))
        assertEquals("制片", tmdbDepartmentLabel("Production", "影人"))
    }

    @Test
    fun unknownAndMissingDepartmentsUseCallerFallback() {
        assertEquals("影人", tmdbDepartmentLabel(null, "影人"))
        assertEquals("演员", tmdbDepartmentLabel(null, "演员"))
        assertEquals("影人", tmdbDepartmentLabel("Camera", "影人"))
        assertEquals("演员", tmdbDepartmentLabel("", "演员"))
        assertEquals("演员", tmdbDepartmentLabel("   ", "演员"))
    }

    @Test
    fun surroundingWhitespaceIsIgnored() {
        assertEquals("导演", tmdbDepartmentLabel("  Directing ", "影人"))
    }

    /** TMDB 返回的是首字母大写的英文枚举；不同写法按未知值处理，不要悄悄归一，
     *  否则将来 TMDB 新增枚举时会把它们全归成上一次匹配到的标签。 */
    @Test
    fun matchingIsCaseSensitive() {
        assertEquals("影人", tmdbDepartmentLabel("directing", "影人"))
        assertEquals("影人", tmdbDepartmentLabel("PRODUCTION", "影人"))
    }
}
