package com.damon.mobilebox.ui.player

import android.content.Context

/**
 * 播放器进阶设置的四个数值。全部是「真实生效」的开关：
 * 片头 / 片尾跳过会真的 seek 或换集，长按倍速真的改 PlaybackParameters，
 * 双击快进退真的 seek。默认 0 秒 = 不显示跳过按钮，避免没有资料时冒出假入口。
 */
data class PlayerAdvancedValues(
    val introSkipSec: Int = 0,
    val outroSkipSec: Int = 0,
    val longPressSpeed: Float = 2f,
    val doubleTapSeekSec: Int = 10
)

/**
 * 独立 `player_advanced_prefs`，不碰 `watch_prefs` / `search_prefs` / 播放行为开关。
 * 用 SharedPreferences 而不是 DataStore：四个标量、写一次就落盘，没必要为此拉一条 Flow。
 */
object PlayerAdvancedSettings {
    private const val PREFS = "player_advanced_prefs"
    private const val KEY_INTRO = "intro_skip_sec"
    private const val KEY_OUTRO = "outro_skip_sec"
    private const val KEY_LONG_SPEED = "long_press_speed"
    private const val KEY_SEEK_SEC = "double_tap_seek_sec"

    fun load(context: Context): PlayerAdvancedValues {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PlayerAdvancedValues(
            introSkipSec = p.getInt(KEY_INTRO, 0),
            outroSkipSec = p.getInt(KEY_OUTRO, 0),
            longPressSpeed = p.getFloat(KEY_LONG_SPEED, 2f),
            doubleTapSeekSec = p.getInt(KEY_SEEK_SEC, 10)
        )
    }

    fun save(context: Context, values: PlayerAdvancedValues) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_INTRO, values.introSkipSec)
            .putInt(KEY_OUTRO, values.outroSkipSec)
            .putFloat(KEY_LONG_SPEED, values.longPressSpeed)
            .putInt(KEY_SEEK_SEC, values.doubleTapSeekSec)
            .apply()
    }
}
