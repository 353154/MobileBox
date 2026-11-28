package com.damon.mobilebox.data.tmdb

import com.damon.mobilebox.BuildConfig
import com.damon.mobilebox.data.settings.PlaybackSettings

/**
 * TMDB 访问凭据（个人自用版）。
 *
 * **公开仓库里看到的这一版**：[PLACEHOLDER_TOKEN] 只是一串待填写字符，不是真实凭据。
 * 请不要把真实 token 写进本文件 —— 仓库是 public 的，写进来就会被推到 GitHub。
 *
 * **本地自用构建**：把真实 v4 Read Access Token 填到 `local.properties` 的 `TMDB_TOKEN=`
 * （该文件已被 `.gitignore` 忽略）。`app/build.gradle.kts` 会在编译期把它注入
 * `BuildConfig.TMDB_TOKEN`，也就是把值**直接硬编码进 APK**（编译期常量，自用可接受）。
 * 结论：GitHub 上永远是占位符，本地 APK 里是真实 key，两条路径互不污染。
 *
 * **优先级策略**：
 * - 优先使用用户在「设置 -> 影视数据源 -> TMDB API 密钥」里填入的自定义 Key / Token；
 * - 用户未填写（为空）时，自动回退到编译期配置的默认 Key（[DEFAULT_TOKEN]）。
 */
internal object TmdbConfig {

    /**
     * ⚠️ 待填写占位符：提交到 GitHub 的就是这一串，**禁止替换成真实 token**。
     * 真实值只放在本地 `local.properties`，由构建脚本编译期注入 [BuildConfig.TMDB_TOKEN]。
     */
    const val PLACEHOLDER_TOKEN = "YOUR_TMDB_V4_READ_ACCESS_TOKEN_HERE"

    /** 编译期注入的内置默认 Key；未配置时回落占位符。 */
    val DEFAULT_TOKEN: String = BuildConfig.TMDB_TOKEN.trim().ifBlank { PLACEHOLDER_TOKEN }

    /** 是否存在有效的编译期内置默认 Key。 */
    val hasDefaultToken: Boolean
        get() = DEFAULT_TOKEN.isNotBlank() && DEFAULT_TOKEN != PLACEHOLDER_TOKEN

    /** 优先使用用户在设置里填入的 Key，未填时再回退到编译期配置的默认 Key。 */
    val ACCESS_TOKEN: String
        get() {
            val custom = PlaybackSettings.prefs.customTmdbKey.trim()
            return if (custom.isNotEmpty()) custom else DEFAULT_TOKEN
        }

    /** 占位符等同于「没配置」，避免拿一串假 token 去打 TMDB 拿到 401。 */
    val isConfigured: Boolean
        get() = ACCESS_TOKEN.isNotBlank() && ACCESS_TOKEN != PLACEHOLDER_TOKEN

    /**
     * 运行时失效标记，不落盘：401 说明 token 被 TMDB 撤销或轮换，
     * 本次进程内不再重试，避免每部片子都白等一次 7 秒。
     */
    @Volatile
    var tokenInvalid: Boolean = false
        private set

    fun markInvalid() {
        tokenInvalid = true
    }

    fun clearInvalid() {
        tokenInvalid = false
    }
}
