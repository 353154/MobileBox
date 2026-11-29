# MobileBox 当前架构

本文记录代码实际如何工作。仓库外的私有交接与路线文档只用于查历史，不是当前实现的目录索引。

## 应用与依赖

- Android 手机端单模块 `:app`，Kotlin / Jetpack Compose；`MainActivity` 是唯一 Activity 和启动入口，`MobileBoxApp` 初始化进程级服务与 Coil。Media3 ExoPlayer 是实际播放内核。**全仓不使用依赖注入框架**：进程级服务都是 `object` + 显式 `init(context)`，由 `MobileBoxApp.onCreate` 按固定顺序初始化，没有注解处理器参与（B42 移除了已无注入点的 Hilt/KSP）。
- `MainActivity` → `AppNavigation` → 首页容器、详情、搜索、TMDB 分区和人物页、观影列表。首页容器内有主页、搜索、直播、我的、设置五页。订阅站点分类只由搜索页的 `SourceCategoryScreen` 渲染。直播和详情共用 `MobileVideoPlayer`，分别负责选台与集数/线路编排。
- `ui/navigation` 负责路由和转场，`ui/components` / `ui/theme` 负责共享 Compose 组件、动效和主题。`ui/detail`、`ui/main`、`ui/search` 等目前既渲染，也消费仓库单例并编排请求；没有通用 ViewModel 层。
- `data/tvbox` 解析订阅、MacCMS、直播列表和 EPG；站点能否用于检索由 `TvBoxSite.canSearch` 一处判定。`data/tmdb` 只负责 TMDB 查询、鉴权、故障切换与缓存，不认识采集源；`data/source` 的 `TmdbSourceFinder` 同时依赖两者，把 TMDB 条目映射成订阅源里能播的线路。`data/watch` 持有观看统计、收藏与 WebDAV，`data/settings` 持有播放和 TMDB 偏好，`data/search` 管理最近搜索。
- `core/device` 读取设备信息；`core/format` 收敛时间规则；`core/text` 收敛片名归一与年份提取；`core/model` 定义数据层和播放器共用的影片详情、线路与分集。模型保留 Compose 的 `@Immutable` 性能提示和原有 JSON 字段；线路展示文案和样片回退仍由 UI 持有。只为减少已确认的耦合建立边界，不以新增 Gradle 模块或统一框架作为目标。

清除订阅时，仓库清理数据状态，发起操作的页面负责重置搜索结果。R12 检查数据包对应用 UI 包的直接引用。共享模型和部分偏好仍引用 Compose Runtime。

当前包级依赖（按 import 统计，无环）：

| 包 | 依赖 |
| :--- | :--- |
| `data/tmdb` | `core/text`、`data/settings` |
| `data/tvbox` | `core/format`、`core/model` |
| `data/watch` | `core/model`、`core/text` |
| `data/source` | `core/model`、`core/text`、`data/tmdb`、`data/tvbox` |
| `ui` | 上述数据包与 `core/format`、`core/model` |
| `MobileBoxApp` | `data/search`、`data/settings`、`data/tmdb`、`data/watch` |

TMDB 和播放器从 `data/settings` 读取地区、密钥和播放开关。`MobileBoxApp` 将密钥生效通知接到仓库，由仓库重置鉴权及线路状态。观影数据仍使用 `TmdbMatcher` 做标题匹配。

导航和详情仍通过 `TvBoxRepository.selectedDetail` 全局槽传递已解析线路，并按 ID 查其他候选。关联的首帧和恢复验证见 D-6、D-7。

## 状态所有权与存储契约

| 概念 | 权威写入点 | 数据、寿命与调用方 |
| :--- | :--- | :--- |
| TVBox 订阅、仓库、站点与直播配置 | `TvBoxRepository` | `tvbox_subscription_prefs` + 只读 StateFlow；设置、直播、搜索消费。首启订阅可由本地构建配置提供，用户清空标记会抑制自动恢复 |
| TVBox 片单与订阅 EPG | `TvBoxRepository` / `TvBoxParser` | 仓库缓存按站点/分类；频道 EPG 按日期与频道去重，源站失败按既有兜底流程处理 |
| 分类行快照 | `TvBoxRepository.categoryRows` | 进程级、按站点及分类、30 分钟；分类页同步读首帧并写入请求结果，刷新只清站点桶，清订阅全清；旧分类片单 flow 已删除 |
| 全局节目单 | `EpgGlobalSource` | 独立 XMLTV 来源、按天磁盘缓存与进程内缓存；`EpgPrograms` 负责匹配频道和查当前/下一档 |
| TMDB 目录、人物与片目资料 | `TmdbRepository`（门面）/ `TmdbCache` | 各 API 域进程缓存，匹配正/负缓存落本地文件。首页完整快照由 `TmdbHomeContent` 经 `HomeCache` 持久化；两者命中与失效语义不同。包内按职责分工（B38）：`TmdbTransport` 发请求与熔断、`TmdbRegionParams` 做设置↔参数换算、`TmdbMetaIndex` 持唯一一份 LRU、`TmdbMetaMapping` 是列表项→卡片模型的唯一构造点、`TmdbMemoryCache` 管有 TTL 缓存的过期与上限（ADR 0008）、`TmdbListFeed` 解析列表、`TmdbHomeRows`/`TmdbBrowse`/`TmdbSearch`/`TmdbPeople`/`TmdbDetailMeta`/`TmdbDetailExtras`/`TmdbLogos` 各自负责一类业务动作；门面只做委托，调用方不感知拆分 |
| 收藏、历史、续播与详情快照 | `WatchStore` | `watch_prefs`；详情与播放器写入播放事实，我的/观影列表读取，WebDAV 通过 Store 导入。JSON 键与字段是升级兼容契约 |
| WebDAV 设置与同步结果 | `WebDavConfig` / `WebDavSync` | `webdav_prefs`、手动 GET/PUT/MKCOL、`backup.json`；保留现有合并与删除语义，不把配置混入备份 |
| 最近搜索与会话恢复 | `SearchHistoryStore` / `SearchMemory` | 最近关键词落 `search_prefs`；搜索态和结果留进程内，搜索页各自持有组合期间的局部状态 |
| 前后台、PiP / 后台播放与 TMDB 设置 | `MainActivity`、`PlaybackSettings`、`PipController` | 偏好存 `playback_prefs`，生命周期和画中画状态不落盘。一份 `PlaybackPrefs` 同时供 UI 观察和生命周期回调同步读取 |
| 播放器高级设置 | `PlayerAdvancedSettings` | `player_advanced_prefs`（SharedPreferences）；保持已有键、默认值和读取时机 |
| 主题和触觉 | `ThemeManager` / `HapticHelper` | 分别为 `settings` / `haptic_prefs`；主题影响 Compose 根，触觉为全局偏好。触觉同为单份状态，不再另存同步副本 |
| 图片、壁纸、配色 | `MobileBoxApp`（Coil）、`BingWallpaperStore` 与海报组件 | Coil 内存/磁盘缓存、壁纸文件、配色与海报回退内存缓存，各自对应不同的数据和失败兜底 |

网络入口按用途分开：TMDB 元数据 DTO 和 HTTP 行为由 `TmdbClient`/`TmdbTransport` 协作，图片走 Coil，媒体走 Media3；TVBox、全局 EPG、WebDAV、Bing 壁纸各有独立 HTTP 配置。不能因为都用 OkHttp 就抹掉下载体量、重试、DNS、鉴权和超时的差异。`tools/tmdb-proxy` 是可选 Worker，不要求部署才可构建或启动应用。

凭据与环境：构建可从未入库的 `local.properties` 读取 `TMDB_TOKEN`、`DEFAULT_SUB_URL`，发布验证用空值；用户可在应用设置覆盖 TMDB 凭据。WebDAV 账号配置与同步文件分离。不得把具体凭据、订阅链接、个人数据或本地目录写进治理台账。日志、失败降级与重试目前归各接入方管理；发布构建移除指定的低等级日志，未统一全局错误模型。

## 验证与演进

- CI 使用 JDK 17，校验架构模式、跑 JVM 单测、构建 release APK。`verifyArchitecture` 的检查范围与局限见 [RULES.md](RULES.md)；本地运行 `./gradlew :app:verifyArchitecture :app:testDebugUnitTest :app:assembleDebug`。
- 构建通过不能证明 Compose 转场、系统 PiP、真实网络或升级后首帧等行为。那些路径按批次在 [PROGRESS.md](PROGRESS.md) 明记验证状态。
- 现有技术与绕行不因形式不同而强行合并。代码、持久化契约和现场证据是判断依据；候选项见 [TASKS.md](TASKS.md)。
