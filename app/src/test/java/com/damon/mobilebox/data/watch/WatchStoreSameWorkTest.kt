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
        // 前缀关系且多出来的部分是分集/进度写法时视为同一部（源站常把集数写进标题）
        assertTrue(WatchStore.isSameWork("1", "漫长的季节 第1集", "2", "漫长的季节"))
        assertTrue(WatchStore.isSameWork("1", "繁花 更新至12集", "2", "繁花"))
        assertTrue(WatchStore.isSameWork("1", "歌手 第3期", "2", "歌手"))
    }

    @Test
    fun editionTailsStillMerge() {
        // 同片的不同版别写法（清晰度、完整版这类已被归一化剥掉，这里剩下的版别与音轨词单独认）
        assertTrue(WatchStore.isSameWork("1", "流浪地球 加长版", "2", "流浪地球"))
        assertTrue(WatchStore.isSameWork("1", "流浪地球 导演版", "2", "流浪地球"))
        assertTrue(WatchStore.isSameWork("1", "流浪地球 国语", "2", "流浪地球"))
    }

    @Test
    fun sequelIsNotMergedIntoItsOriginal() {
        // D-11：多出来的部分是续集编号，不是集数也不是版别，必须算另一部作品。
        assertFalse(WatchStore.isSameWork("1", "流浪地球", "2", "流浪地球2"))
        // 带空格的写法归一化后同样只剩数字，不能靠空格绕过去
        assertFalse(WatchStore.isSameWork("1", "流浪地球", "2", "流浪地球 2"))
    }

    @Test
    fun differentTitlesThatShareAPrefixAreNotMerged() {
        // 归一化后一个是另一个的前缀、长度差也在 6 以内，但多出来的部分是片名本身
        assertFalse(WatchStore.isSameWork("1", "雪中", "2", "雪中悍刀行"))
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
