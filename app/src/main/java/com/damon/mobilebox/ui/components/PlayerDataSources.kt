package com.damon.mobilebox.ui.components

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

/**
 * 播放器的 UA：伪装成移动端 Chrome。
 *
 * 采集源的 CDN 常按 UA 分流，桌面 UA 会被回 403 或降码率；写死一个稳定值比跟随
 * `WebSettings.getDefaultUserAgent` 更容易得到一致结果（后者每个机型的 WebView 版本都不同）。
 * 版本号是固定的伪装值，**不代表设备真实系统版本**，不要去「修正」它。
 */
private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; MobileBox) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

private const val CONNECT_TIMEOUT_MS = 20_000
private const val READ_TIMEOUT_MS = 25_000

/**
 * 全 app 唯一的播放器数据源：移动端 UA、允许跨协议重定向（http → https 的线路很常见）、
 * 20s 连接 / 25s 读取超时。
 *
 * 原先这份配置在 [LiveStreamPreview] 与 `MobileVideoPlayer` 里各写了一遍，一字不差。
 * 两处都可能因为源站改了 UA 判断而失效，而**只要有一处漏改，用户看到的就是「预览能播、
 * 点进去播不了」**——这种「同一路视频在两个地方行为不同」的现象极难归因（B56）。
 *
 * 超时与 UA 的取值是从两处原实现原样搬过来的，**没有重新选值**。要调整请在真机弱网下实测后
 * 改这里一处；R21 会拦住任何在别处新建 `DefaultHttpDataSource.Factory()` 的写法。
 */
@UnstableApi
fun mobileMediaSourceFactory(context: Context): DefaultMediaSourceFactory {
    val httpFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(MOBILE_UA)
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(CONNECT_TIMEOUT_MS)
        .setReadTimeoutMs(READ_TIMEOUT_MS)
    return DefaultMediaSourceFactory(DefaultDataSource.Factory(context, httpFactory))
}
