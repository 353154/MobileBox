package com.damon.mobilebox.data.watch

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「是不是同一部作品」的判定：追剧清单、观看历史和详情缓存都靠它对齐。
 * 这里的用例描述的是现行规则，改规则前先改这里并说明原因。
 */
class WatchStoreSameWorkTest {
    @Test
    fun sameIdWinsEvenWhenTitlesDiffer() {
        assertTrue(WatchStore.isSameWork("123", "流浪地球", "123", "流浪地球2"))
    }

    @Test
    fun sameRawTitleMatchesWithoutNormalization() {
        assertTrue(WatchStore.isSameWork("tmdb:movie:1", "繁花", "456", "繁花"))
    }

    @Test
    fun qualityAndSeasonNoiseAreIgnored() {
        // 源站常把画质、季数写进标题，归一后应视为同一部
        assertTrue(WatchStore.isSameWork("1", "庆余年 第二季 1080p", "2", "庆余年"))
    }

    @Test
    fun trailingYearIsIgnored() {
        assertTrue(WatchStore.isSameWork("1", "我们的宿舍2025", "2", "我们的宿舍"))
    }

    @Test
    fun shortPrefixDifferenceIsToleratedWithinSixChars() {
        // 现行规则：前缀关系且长度差 ≤ 6 视为同一部（用于「剧名+副标题」这类源站变体）
        assertTrue(WatchStore.isSameWork("1", "漫长的季节 第1集", "2", "漫长的季节"))
    }

    @Test
    fun sequelIsCurrentlyMergedIntoItsOriginal() {
        // 现行「前缀 + 长度差 ≤ 6」规则会把续集并进正传。这是已知副作用，
        // 改动会影响历史与追剧的合并结果，需要单独决定（D-11），本批只把现状钉住。
        assertTrue(WatchStore.isSameWork("1", "流浪地球", "2", "流浪地球2"))
    }

    @Test
    fun differentWorksAreRejected() {
        assertFalse(WatchStore.isSameWork("1", "繁花", "2", "狂飙"))
        assertFalse(WatchStore.isSameWork("", "", "", ""))
    }

    @Test
    fun emptyTitleDoesNotMatchUnrelatedRecord() {
        // 空标题归一后为空串，不能因为都是空就判成同一部
        assertFalse(WatchStore.isSameWork("", "", "9", "繁花"))
    }
}
