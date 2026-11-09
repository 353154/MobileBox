package com.damon.mobilebox

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.damon.mobilebox.data.search.SearchHistoryStore
import com.damon.mobilebox.data.tmdb.TmdbDns
import com.damon.mobilebox.data.tmdb.TmdbRepository
import com.damon.mobilebox.data.watch.PlaybackSettings
import com.damon.mobilebox.data.watch.WatchStore
import com.damon.mobilebox.data.watch.WebDavConfig
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * MobileBox 全局 Application
 * 作为 Hilt 依赖注入容器的顶层根入口与全局 Coil ImageLoader 工厂
 */
@HiltAndroidApp
class MobileBoxApp : Application(), ImageLoaderFactory {
    companion object {
        const val TAG = "MobileBox"
    }

    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .dns(TmdbDns)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(128L * 1024 * 1024) // 128MB 磁盘缓存
                    .build()
            }
            .crossfade(true)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        // 追剧收藏 / 播放历史：全应用共享一份 StateFlow，必须在任何页面组合前起好，
        // 否则「我的」页与详情页会各自从空列表起手渲染一帧。
        WatchStore.init(this)
        // 触觉微反馈偏好（默认关闭）：全应用统一响应
        com.damon.mobilebox.ui.components.HapticHelper.init(this)
        // 画中画 / 后台播放开关：必须在任何页面组合、任何 onUserLeaveHint 之前起好
        PlaybackSettings.init(this)
        // WebDAV 同步配置：设置页与网络层都要读，同样在页面组合前起好
        WebDavConfig.init(this)
        // 最近搜索：同样要在页面组合前起好，避免搜索页先渲染一帧空历史
        SearchHistoryStore.init(this)
        // TMDB 刮削：本地缓存要在详情页首次请求前就绪（凭据由 local.properties 注入 BuildConfig）
        TmdbRepository.init(this)
        // TVBox 数据源：在 Application 级提前启动 IO 异步恢复，保证首屏组合前数据已在内存就绪
        CoroutineScope(Dispatchers.IO).launch {
            com.damon.mobilebox.data.tvbox.TvBoxRepository.initFromCache(this@MobileBoxApp)
        }
        Log.i(TAG, "MobileBoxApp 初始化成功，Hilt 依赖注入容器已就绪")
    }
}
