package com.damon.mobilebox.ui.player

/**
 * 直播多线路的排序与守护判定（A-3 / B32）。
 *
 * `live.txt` 里同一个频道通常配 3 条以上线路，起播超时、播放中卡死、或者直接报错都要自动跳下一条。
 * 这套策略原来以「一个 while(true) + delay(400) 的 LaunchedEffect」形态长在 `MobileVideoPlayer` 里，
 * 判定条件与阈值只靠真机等超时才看得到。现在把**判定**抽成纯函数，循环与副作用留在页面：
 *
 * - [orderedSources]：备用源顺序（上次播通的排最前）；
 * - [nextIndex]：切到下一条还是已经全部试完；
 * - [decide]：这一拍该继续等、该换线、还是该停。
 *
 * 阈值不在这里，由调用方按 [GuardConfig] 传入 —— 它们是可调参数，不是规则的一部分。
 */
internal object LiveRouteGuard {

    /**
     * 备用源顺序：当前源在最前，其余去重后跟在后面。
     *
     * 上次播通的线路（[remembered]）如果仍在这份列表里，提到第一位：免费源里同一频道的几条线路
     * 质量差异很大，记住可用的那条能省掉每次进台的超时等待。不在这份列表里（换台 / 订阅变了）
     * 就忽略这条记忆，它已经不属于这个频道。
     */
    fun orderedSources(streamUrl: String, extras: List<String>, remembered: String?): List<String> {
        val raw = (listOf(streamUrl) + extras)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (remembered == null || remembered !in raw) return raw
        return listOf(remembered) + raw.filter { it != remembered }
    }

    /** 下一条线路的下标；已经到末尾返回 null，表示所有线路都试过了。 */
    fun nextIndex(current: Int, total: Int): Int? {
        val next = current + 1
        return if (next < total) next else null
    }

    /** 守护循环每一拍的结论。 */
    sealed interface Decision {
        /** 还在正常范围，等下一拍。 */
        data object Keep : Decision

        /** 换下一条线路，[reason] 会显示在切换提示里。 */
        data class Switch(val reason: String) : Decision

        /** 结束守护（已出画面后正常播完，或已经弹过错误面板）。 */
        data object Stop : Decision
    }

    /** 守护参数：起播超时与卡顿超时，单位毫秒。 */
    data class GuardConfig(
        val firstFrameTimeoutMs: Long,
        val stallTimeoutMs: Long
    )

    /**
     * 判定这一拍要不要换线。
     *
     * @param playbackState 播放器状态（`Player.STATE_*`）；只要不是 READY / ENDED 就当作「没有画面」。
     * @param everReady 本次进入该线路后是否出过画面
     * @param enteredAt 进入这条线路的时刻（单调时钟）
     * @param bufferingSince 本次连续停在没有画面的起始时刻，0 表示尚未开始计
     * @param now 当前时刻
     * @param hasError 页面是否已经弹过错误面板
     */
    fun decide(
        playbackState: Int,
        everReady: Boolean,
        enteredAt: Long,
        bufferingSince: Long,
        now: Long,
        hasError: Boolean,
        config: GuardConfig
    ): Decision {
        // 已经把所有线路试完并弹了错误面板，别再重复切
        if (hasError) return Decision.Stop
        return when (playbackState) {
            PLAYER_STATE_READY -> Decision.Keep
            PLAYER_STATE_ENDED -> Decision.Stop
            else -> {
                if (!everReady) {
                    if (now - enteredAt >= config.firstFrameTimeoutMs) Decision.Switch("起播超时") else Decision.Keep
                } else {
                    // 已经出过画面：只有连续停满 stall 时长才算卡死；bufferingSince 由调用方维护
                    if (bufferingSince <= 0L) Decision.Keep
                    else if (now - bufferingSince >= config.stallTimeoutMs) Decision.Switch("卡顿超时") else Decision.Keep
                }
            }
        }
    }

    // 与 androidx.media3 Player.STATE_* 的取值一致；写死数字是为了让判定函数不依赖 media3 运行时。
    private const val PLAYER_STATE_READY = 3
    private const val PLAYER_STATE_ENDED = 4
}
