package com.damon.mobilebox.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 直播线路排序与守护判定的契约（A-3 / B32）。
 *
 * 这些条件原来只有「在真机上等 9 秒 / 12 秒」才能看到，现在逐条钉住。
 */
class LiveRouteGuardTest {

    private val config = LiveRouteGuard.GuardConfig(
        firstFrameTimeoutMs = 9_000L,
        stallTimeoutMs = 12_000L
    )

    // ---- 备用源顺序 ----

    @Test
    fun currentSourceComesFirstAndDuplicatesCollapse() {
        val ordered = LiveRouteGuard.orderedSources(
            streamUrl = "http://a/1.m3u8",
            extras = listOf("http://a/1.m3u8", " http://a/2.m3u8 ", "", "http://a/2.m3u8"),
            remembered = null
        )
        assertEquals(listOf("http://a/1.m3u8", "http://a/2.m3u8"), ordered)
    }

    @Test
    fun rememberedSourceJumpsToFrontWhenStillPresent() {
        val ordered = LiveRouteGuard.orderedSources(
            streamUrl = "http://a/1.m3u8",
            extras = listOf("http://a/2.m3u8", "http://a/3.m3u8"),
            remembered = "http://a/3.m3u8"
        )
        assertEquals(listOf("http://a/3.m3u8", "http://a/1.m3u8", "http://a/2.m3u8"), ordered)
    }

    @Test
    fun rememberedSourceOfAnotherChannelIsIgnored() {
        // 换台后记忆里还是上一个频道的线路，不属于这份列表就不能插进来
        val ordered = LiveRouteGuard.orderedSources(
            streamUrl = "http://b/1.m3u8",
            extras = emptyList(),
            remembered = "http://a/3.m3u8"
        )
        assertEquals(listOf("http://b/1.m3u8"), ordered)
    }

    // ---- 切线下标 ----

    @Test
    fun nextIndexWalksForwardAndStopsAtTheEnd() {
        assertEquals(1, LiveRouteGuard.nextIndex(current = 0, total = 3))
        assertEquals(2, LiveRouteGuard.nextIndex(current = 1, total = 3))
        assertNull("最后一条之后不该再回绕，应该报「所有线路均不可用」", LiveRouteGuard.nextIndex(2, 3))
        assertNull(LiveRouteGuard.nextIndex(0, 1))
    }

    // ---- 守护判定 ----

    @Test
    fun firstFrameTimeoutSwitchesWhenNeverReady() {
        val decision = LiveRouteGuard.decide(
            playbackState = STATE_BUFFERING,
            everReady = false,
            enteredAt = 0L,
            bufferingSince = 0L,
            now = 9_000L,
            hasError = false,
            config = config
        )
        assertEquals(LiveRouteGuard.Decision.Switch("起播超时"), decision)
    }

    @Test
    fun justBeforeFirstFrameTimeoutKeepsWaiting() {
        val decision = LiveRouteGuard.decide(
            playbackState = STATE_BUFFERING,
            everReady = false,
            enteredAt = 0L,
            bufferingSince = 0L,
            now = 8_999L,
            hasError = false,
            config = config
        )
        assertEquals(LiveRouteGuard.Decision.Keep, decision)
    }

    @Test
    fun readyResetsTheClockAndNeverSwitches() {
        assertEquals(
            LiveRouteGuard.Decision.Keep,
            LiveRouteGuard.decide(STATE_READY, true, 0L, 0L, 60_000L, false, config)
        )
        // 出过画面之后再看「起播超时」已经不成立：这个分支根本不参与判定
        assertEquals(
            LiveRouteGuard.Decision.Keep,
            LiveRouteGuard.decide(STATE_READY, false, 0L, 0L, 60_000L, false, config)
        )
    }

    @Test
    fun stallSwitchesOnlyAfterContinuousBufferingPastTheTimeout() {
        // 刚进入 buffering 的那一拍 bufferingSince 还是 0，不判定
        assertEquals(
            LiveRouteGuard.Decision.Keep,
            LiveRouteGuard.decide(STATE_BUFFERING, true, 0L, 0L, 5_000L, false, config)
        )
        assertEquals(
            LiveRouteGuard.Decision.Keep,
            LiveRouteGuard.decide(STATE_BUFFERING, true, 0L, 1_000L, 12_999L, false, config)
        )
        assertEquals(
            LiveRouteGuard.Decision.Switch("卡顿超时"),
            LiveRouteGuard.decide(STATE_BUFFERING, true, 0L, 1_000L, 13_000L, false, config)
        )
    }

    @Test
    fun endedStopsTheGuard() {
        assertEquals(
            LiveRouteGuard.Decision.Stop,
            LiveRouteGuard.decide(STATE_ENDED, true, 0L, 0L, 1L, false, config)
        )
    }

    @Test
    fun existingErrorPanelStopsFurtherSwitching() {
        // 所有线路都试完并弹了「所有线路均不可用」，守护必须停下，不能再无限切
        assertEquals(
            LiveRouteGuard.Decision.Stop,
            LiveRouteGuard.decide(STATE_BUFFERING, false, 0L, 0L, 999_999L, true, config)
        )
    }

    @Test
    fun idleStateCountsAsNoPictureToo() {
        val decision = LiveRouteGuard.decide(STATE_IDLE, false, 0L, 0L, 9_000L, false, config)
        assertTrue(decision is LiveRouteGuard.Decision.Switch)
    }

    private companion object {
        // androidx.media3 Player.STATE_* 的取值
        const val STATE_IDLE = 1
        const val STATE_BUFFERING = 2
        const val STATE_READY = 3
        const val STATE_ENDED = 4
    }
}
