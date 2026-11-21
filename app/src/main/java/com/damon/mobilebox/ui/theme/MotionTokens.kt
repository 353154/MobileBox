package com.damon.mobilebox.ui.theme

/**
 * 全站动效基准值。
 *
 * 按压缩放此前散落在十几个页面里，取值从 0.82f 到 0.98f 不等，点不同控件「下沉」
 * 的深浅不一致。统一收敛到这里的 PressScale（0.96f）；确有需要的控件可显式传入
 * 其它值覆盖，但不要在各页面里再手写魔数。
 */
object MotionTokens {
    const val PressScale = 0.96f
}
