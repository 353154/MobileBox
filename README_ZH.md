<div align="center">

# MobileBox

**自研 TVBox 手机竖屏观影客户端：TMDB 负责发现，订阅源负责播放。**

![Build](https://img.shields.io/github/actions/workflow/status/353154/MobileBox/build.yml?label=build)
![Language](https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Platform](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/license-TODO-lightgrey)

<strong>简体中文</strong> | <a href="README.md">English</a>

</div>

---

## 项目简介

MobileBox 是自研的 TVBox 手机竖屏观影客户端（Kotlin + Jetpack Compose，单模块，约 29k 行代码），把 TVBox 订阅源和 TMDB 拼起来：TMDB 负责发现与展示，订阅源负责真实播放，交互按手机触摸重写。

TVBox 的订阅源能搜、能播，但界面是给电视遥控器做的；TMDB 有干净的元数据和榜单，却不能播。MobileBox 补的就是这中间一段：首页榜单与分类、影片详情与原地播放、演员页与作品年表，全部按手机竖屏重做。播放只用订阅源的真实地址；订阅里没有的片，只展示 TMDB 元数据并如实提示无可播源，不拼 URL。

<div align="center">
  <img src="screenshots/home.jpg" width="30%" alt="首页" />
  <img src="screenshots/detail.jpg" width="30%" alt="详情页" />
  <img src="screenshots/person.jpg" width="30%" alt="演员页" />
</div>

---

## 核心特性

- **发现：TMDB 首页 + 双源搜索** — 首页榜单与分类浏览；搜索同时查 TMDB 与订阅源，TMDB 有条目而订阅无源时只展示元数据并明示无可播源。
- **详情页：沉浸式 + 原地播放 + 演员页** — 海报共享元素转场，详情页内直接起播，同片多源失败自动接力，字色按海报明暗自适应；演员页带作品年表。
- **播放器：Media3 单内核** — 亮度/音量/Seek 手势、双击暂停、画中画、后台音频、播放截图、直播时移回看；引擎固定为 Media3（ExoPlayer），不做可切换的假选项。
- **直播：多线路自动切换** — 起播超时 9s、卡顿 12s、播放报错三类失败自动跳下一条线路，并记住每个频道上次播通的线路。
- **记录：断点续播 + WebDAV 备份** — 毫秒级断点续播，历史按「影片 + 集数」归并，支持 WebDAV 云端备份与并集合并。
- **干净仓库：零凭据入库** — 代码与发布产物不含任何订阅链接或 API Key；凭据只从本地 `local.properties` 注入，或由用户在应用内填写。
- **质量门禁：构建期就拦** — 13 条架构规则挂在 `preBuild`，配合 `allWarningsAsErrors`；127 个 JVM 测试、21 个真机测试，Debug 与 Release 零警告。

---

## 快速开始

### 环境要求

| 依赖 | 版本 |
| :--- | :--- |
| JDK | 17 |
| Android SDK | 34（Android 14） |
| 最低运行版本 | Android 7.0（API 24） |
| Gradle | 随仓库 Wrapper 提供，无需单独安装 |

### 构建与安装

```bash
git clone https://github.com/353154/MobileBox.git
cd MobileBox
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

首次启动是空状态引导页：到「设置」配置订阅地址（TVBox JSON / M3U）与 TMDB API Key 后，首页即可出内容。

> [!TIP]
> 不想每次手动配置，可以把订阅地址与 Key 写进 `local.properties` 编译进自用 APK，见下一节。

---

## 配置

两项都是可选的。不填时应用保持零配置引导状态，不带任何数据出厂。

### 编译期（`local.properties`）

该文件已被 `.gitignore` 忽略，不会提交。

| Key | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `sdk.dir` | String | — | Android SDK 路径，由 Android Studio 写入 |
| `DEFAULT_SUB_URL` | String | 空 | 首次启动时拉取一次的 TVBox 配置地址 |
| `TMDB_TOKEN` | String | 空 | TMDB v4 Read Access Token，编译进 `BuildConfig` |

```properties
sdk.dir=/path/to/your/android/sdk
DEFAULT_SUB_URL=https://your-domain.com/tvbox.json
TMDB_TOKEN=<your-tmdb-v4-read-access-token>
```

### 运行期（应用内「设置」）

| 设置 | 位置 | 说明 |
| :--- | :--- | :--- |
| 订阅源 | 设置 → 来源 | 支持多源切换，分类与列表即时跟随 |
| TMDB 凭据 | 设置 → 元数据 | 覆盖编译进的 Token；未设置时元数据抓取关闭 |

---

## 架构

单 Gradle 模块（`:app`）、一个 `MainActivity`，刻意不做多模块拆分，也不设通用 ViewModel 层——界面直接消费 repository 单例、自己编排请求。

```text
com.damon.mobilebox
├── core
│   ├── format      # 时间与日期解析的唯一契约
│   ├── model       # 详情 / 路由 / 剧集共享模型
│   └── text        # 标题归一化与年份提取
├── data
│   ├── settings    # 播放与 TMDB 地区偏好（唯一事实来源）
│   ├── source      # 跨包编排：TMDB 条目 → 可播路由
│   ├── tmdb        # TMDB 查询、鉴权、故障转移与缓存
│   ├── tvbox       # 订阅解析、爬虫网络层、EPG
│   └── watch       # 观看统计、收藏、WebDAV 同步
└── ui
    ├── navigation  # 路由字符串与类型化参数的唯一来源
    ├── detail      # 沉浸式详情页与原地播放
    ├── player      # Media3 层、手势、画中画、直播路由守卫
    ├── main        # 五 tab 外壳与 TMDB 首页内容
    ├── search      # 双源搜索（TMDB / 订阅源）
    └── …           # 分类 / 演员 / 我的 / 设置 / 主题 / 组件
```

依赖只朝一个方向：`ui` → `data`，绝不反向，规则 R12 在构建期强制执行。

---

## 开发

```bash
# 架构规则 + JVM 测试 + 构建，一条命令
./gradlew :app:verifyArchitecture :app:testDebugUnitTest :app:assembleDebug
```

- 当前基线：127 个 JVM 测试、21 个真机测试、13 条架构规则，Debug 与 Release 零警告。
- 改动前先读 [工程治理台账](engineering/README.md)：当前架构、依赖方向、构建约束与每批验证结果都在里面。
- 真机测试在 `app/src/androidTest`，需要接真机。

<details>
<summary>在真机上跑真机测试的四个坑</summary>

1. 屏幕必须亮着——息屏时无障碍树是空的，等待会超时。
2. 不要默认「启动就是首页」：应用会恢复上次的路由，测试先按返回回到外壳再开始。
3. 首页有常驻无限动画，不要用 `waitForIdle`，用固定短等待。
4. `gradle.properties` 里保留 `android.injected.androidTest.leaveApksInstalledAfterRun=true`——否则 AGP 跑完会卸载 APK 并清空 `/data/data`，连订阅与观影记录一起丢掉。

</details>

<details>
<summary>常见问题</summary>

**首页加载出来了，但某部片提示找不到可播源。**
正常。TMDB 有条目、订阅里没有对应流时，应用只展示元数据并如实提示，不会编一个 URL 出来。

**海报有时加载失败。**
爬虫 CDN 经常 https 握手失败，图片会自动降级为 http 并重试，日志里搜 `MB-IMG`。

**老的历史记录没有续播进度。**
`positionMs` 是后加的字段，老记录需要播一次之后才会写入进度。

**为什么只有一个播放引擎？**
引擎固定为 Media3 ExoPlayer 是有意的——不能切换的东西，就不放一个假设置项。

</details>

---

## 贡献

- 提 PR 前先跑上面那条验证命令；架构规则或警告失败会挡住合并。
- 迁移调用方后就删掉旧实现，不要新旧并存。
- 改动产品语义、持久化格式或播放 fallback 逻辑的，先开 issue 挂 pending confirmation。
- 提交信息格式为 `type(scope): summary`。

---

## 许可与声明

<!-- TODO: 选一个许可证（如 MIT）并补 LICENSE 文件；在那之前不授予任何权利 -->

本仓库目前**没有 LICENSE 文件**，因此保留所有权利。允许他人复用前请先补许可证，并同步更新本节与上方徽标。

> [!WARNING]
> 本项目仅供个人学习 Android 架构与媒体播放。所有元数据与播放地址均来自公开第三方来源或用户自己的配置；本仓库不托管、不分发任何受版权保护的媒体。
