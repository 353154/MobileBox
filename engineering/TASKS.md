# 架构治理任务池

当前边界与状态所有权见 [ARCHITECTURE.md](ARCHITECTURE.md)，已交付批次见 [PROGRESS.md](PROGRESS.md)。优先选择能删除旧实现并验证行为的批次。下列候选不是预定必须新增的抽象。

| 编号 | 状态 | 对象与证据 | 实施或验收条件 |
| :--- | :--- | :--- | :--- |
| A-1 | 已完成（B34） | `AppNavigation` 重复拼路径和编码；`NavArgs` 读取侧二次解码；路径段不编码 | B34 用真机用例问清了框架行为：**查询值与路径段都只做 percent-decode，`+` 不还原成空格**。于是 `Routes` 只留一个 `encode`（空格编 `%20`）、删掉 `decode`，读取侧改读 Bundle 直读；路径段 `/`→`%2F` 后可正常匹配。`RoutesTest` 14 条 + `RouteDecodingInstrumentedTest` 7 条钉住（`+`/`%`/空格/`&`/`#`/emoji、含 `/` 的 id、负数续播归零） |
| A-2 | 已核对，不合并 | 两个旧分类页及 `CategoryVariant` 已删；唯一在线分类在搜索页 | B24 截图核对：搜索页海报卡＝海报＋片名＋`评分 · 状态`，直播是横向频道卡，两者语义不同，维持不合并；浅色主题观感一并看过 |
| A-3 | 已收敛（B38） | 详情、播放器、主页容器、搜索及 TMDB 仓库承载多种职责 | 已交付：`DetailEnrichment`（B28）、`DetailHeroChoreography`（B30）、`DetailPlaybackRules`（B31）、`LiveRouteGuard`（B32）、设置页搬出主页壳（B33）、搜索页拆成 11 个文件 1806→512 行（B37）、TMDB 仓库拆成 12 个文件 1737→203 行（B38）。`MovieDetailScreen` 2836 → 2595 行、`AnimatedMainScreen` 2439 → 1496 行、`MobileVideoPlayer` 拆出直播守卫。**刻意不做**：详情页里起播/退出的动画编排（是副作用，抽出来只能靠新层）；可判定的规则已全部出页面并有 JVM 用例 |
| A-4 | 已迁移，真机已验 | 多处重复的播放时钟、节目单时间和日期解析 | B24：历史行「看到 02:13 / 2:25:31 · 累计 2 分钟」与播放器进度一致；保留各页既有小时显示与解析，JVM 契约测试锁定边界 |
| A-5 | 已收敛（B39） | 海报字色（`PosterInk`）、海报底板与次要中性灰（`SemanticColors`）、浅色分组列表页底色（`LightGroupedPageBackground`）已收；`AppTheme` 内置色板与 `MotionTokens` 是定义处，不参与收敛 | B34 逐处看过用途后只并同语义的三组：设置页与观影列表的整页灰底、人物页白底圆钮上的返回图标、首页分区标题的浅/深底字色。**刻意不并**：搜索框/输入框的控件填充（数值同灰但压在内容上）、`PosterPlaceholder` 的骨架渐变（2026-11-08 定案的骨架色板，与页面底色无关）。`0xFFF2F2F7` 因此不进 R16 ——骨架色板用的是同一个数值，进规则就是误报 |
| A-6 | 已决定（B26），不改 | `Theme.Material3.DayNight.NoActionBar` 仍依赖 Material Views 基础库 | B24 冷启动逐帧实测：应用内深色 + 系统浅色时，启动窗口是系统按系统 uiMode 绘制的约 1.2 秒白屏；进程内覆盖 uiMode 经日志确认生效但录屏帧不变（系统进程绘制），改动已回退。剩下的「固定品牌深色启动底色」被否：默认设置就是跟随系统，多数人对齐，改了反而给浅色用户制造深色闪屏 |
| D-1 | 已迁移，真机已验（含清订阅） | 播放模型移出 UI；订阅仓库持有分类缓存，不直接调用搜索界面；旧分类加载器已删 | B24：换站后分类标签页立即切到新源、错误态可达、采集源 UA 已修。**B39 期间把清订阅这一路也在真机走完**：清空后设置页显示「可用影视站点列表 (0 个)」，采集源搜索页给出引导空态（「尚未配置影视数据源」+ 配置/切 TMDB 两个按钮），直播页显示「暂无电视频道直播源」+ 配置入口，TMDB 首页不受影响；数据文件先备份再原样恢复（sha256 一致），订阅、观看历史均回到清除前 |
| D-2 | 待办 | 正负匹配缓存、首页快照、分类行、EPG 与图片多套生命周期 | 先区分键、失效触发与磁盘契约。只合并已证明同义的策略或重复实作，不全量改 TTL |
| D-3 | 已迁移，真机已验（双线路除外） | 共享偏好归 `data/settings`，应用入口连接密钥生效通知，TMDB 持有查询映射与重置策略 | B24 冷启动后激活站点、深浅色模式、观看历史与搜索历史均恢复；B25 补上凭据后首页快照冷启动即为完整内容。TMDB 双线路切换要人为打挂主线路才能观测，未验 |
| D-4 | 已评估，不做（B34） | 播放、WebDAV、触觉偏好已改为单份状态。B34 全仓核过主题状态：`ThemeManager` 是唯一来源，没有任何页面另读 `THEME_KEY`/`PARALLAX_KEY`，`PlaybackSettings` 的注释也是从它的教训来的 —— **不存在重复状态** | 剩下的只是「形态」（`ThemeManager` 自带 `CoroutineScope` 而非注入单例）与其余偏好不一致。统一它要么把设置迁进 Hilt（与 D-9「Hilt 已无注入点、待定是否移除」相冲），要么把播放偏好搬出 Hilt（改一堆真机已验的注入点），两者都是为了形式一致而动的无收益迁移，不做。若将来真有第二份主题状态，再回来处理 |
| D-5 | 已评估，不做 | B21 核对了六份客户端配置：超时、DNS、重定向没有两组完全相同，三处 UA 也各为其目标而写 | 若将来出现两份配置完全相同且同一失效原因，再抽公共基础；否则不引入带覆盖参数的基础配置 |
| D-6 | 真机部分已验 | `TvBoxRepository.selectedDetail` 是全局交接槽 | B24：连续打开两个不同详情、从观看历史行进入详情都显示对应条目，冷启动后历史仍在；同 ID 不同站点这一路未单独验 |
| D-7 | 待办 | 详情初值来自路由、已选条目、片单与观影缓存；无底座时仍有测试流回退 | 先做各入口优先级契约，再统一解析入口；回退显示语义需确认 |
| D-11 | 已修正（B23），真机已验（B24/B25） | 前缀容差现在只吸收分集（`第1集`/`更新至12集`/`第3期`）与版别音轨写法（`加长版`/`导演版`/`国语`），续集编号与共享前缀的不同片名不再合并 | 真机：播放「复仇者联盟」后历史 10→11 条，与既有「复仇者联盟5 · 预告片」各自成条；再播同标题仍更新原记录不产生重复行；追剧清单同时加入这两部为「共 2 条」，待播侧也不再并条。磁盘上已合并的旧记录不会自动拆开 |
| D-10 | 待样本 | `TmdbMatcher.guessType` 的注释曾声称「副标题带集也算剧集」，实现只匹配关键词表 | 补集数判断会改变刮削类型，需真实订阅样本核对后再定；注释已按现状改写，不假装已支持 |
| D-9 | 已完成（B42） | 删除唯一注入点后，`@HiltAndroidApp` 与 `@AndroidEntryPoint` 已不注入任何成员，Hilt/KSP 是纯构建开销。全仓 `@Inject` / `@HiltViewModel` / `@Module` / `@Provides` 均为 0 处，`@HiltAndroidApp` 与 `@AndroidEntryPoint` 各 1 处、只挂注解不注入 | 已移除：两个插件（根 `build.gradle.kts` 与 `:app`）、两个依赖、两处注解与 import、`libs.versions.toml` 里的版本/库/插件条目。验证：`verifyArchitecture` 通过，127 个 JVM 用例全绿，Debug APK 24.4 → 24.3 MB。**Release 构建与真机启动未验**——本机装机被既有包的签名不匹配挡住（见下批待确认项），登记为待验证 |
| D-12 | 已定案（B29） | 设置页曾把「台剧」「日文」这类体裁/语种说法当地区显示 | 口径：显示地区、默认跟随系统。`settingsTitle` 改为地区名（跟随系统/中国大陆/欧美/英国/台湾/香港/日本/韩国/泰国），设置行与弹窗标题都改称「数据来源地区」；`label` 仍留给榜单筛选 chips（按内容分类浏览），两套文案各自面向不同界面，已写在枚举注释里 |
| D-13 | 一半已修（B50），另一半待真机 | `trending` 的缓存存的是 `take(limit)` 之后的结果，键里没有 `limit`；且请求全失败时返回空表，与 `list()` 的「失败回退上一次」口径相反 | 裁剪入缓存这半已修：B50 改成缓存全量候选、`take(limit)` 留在出口（`limit` 是公开参数，今天只有首页传 8）。剩下「失败要不要回退旧缓存」仍需真机：断网 + 冷启动两种情形要看首屏观感，而装机被既有包的签名不匹配挡着 |
| D-14 | 已完成（B46） | `rowCache` 没有淘汰，注释里的「首页四行最多四个 key」已过期 —— `discover`/`discoverFiltered` 也走 `list()`，key 随类型×年份组合无限增长 | 先把三个调用族的取值域乘开量出上界（192 + 396 + ≤144 ≈ 730 个 key），再动代码：抽出 `TmdbRowCache`，过期清理放 `put`，上限 96 行按最久未用淘汰（依据是搜索页 11 类型 × 8 年份 = 88 种组合）。`get` 过期时**不删**，否则切断 `getLastKnown` 的失败兜底。`TmdbRowCacheTest` 5 条钉住新鲜度边界、兜底、LRU 与清理 |
| D-15 | 待办（B38 发现） | `TmdbCache` 的磁盘键是 `标题|年份|类型`，不含语言 | 现在语言是常量 `zh-CN` 所以无影响；一旦语言跟随设置就会把旧语言的条目当本语言结果复用。等语言可配时一起改，并处理已有磁盘缓存 |
| D-16 | 已完成（B45） | `searchPeople` 的 role 映射缺 `"Production"` 分支，同一人在搜索页显示「影人」、在热门人物页显示「制片」 | 三份映射（`TmdbPeople` 两处 + `TmdbSearch` 一处）并成 `TmdbPersonRole.kt` 的 `tmdbDepartmentLabel(department, fallback)`；**默认值不合并**，热门人物页给「演员」、搜索页给「影人」，两处语境不同。行为变化：搜索页的 `Production` 从「影人」变「制片」（缺分支是遗漏，不是口径）。`TmdbPersonRoleTest` 5 条钉住四种身份、null/未知/空白、以及大小写敏感 |
| D-8 | 已修复（B27） | 宽松 `SimpleDateFormat` 让紧凑格式吞掉带连字符的 EPG 时间，把 `2026-01-28 16:00:00` 解析成 2025-11-30 的乱值，整张节目单错位 | B27 给每条格式配一个形状正则，先筛形状再宽松解析；仪器化 XMLTV 用例 + 5 个 JVM 用例锁定。原始三种写法都仍被接受，历史数据不误拒 |
| D-17 | 已完成（B47） | `TmdbSearchItem → TmdbMeta` 的构造抄了四份（`TmdbListFeed` 两处、`TmdbHomeRows.trending`、`TmdbSearch.searchCatalog`），加字段要改四处。与 D-16 同一形状，只是那处已经漏了 | 抽成 `toTmdbMeta(fallbackMediaType)`，主源码净 −63 行；过滤门槛（要海报 / 标题非空 / 要 backdrop）留在各调用方，不并成参数越来越多的函数。`TmdbMetaMappingTest` 7 条钉住字段复制、`media_type` 兜底、标题四级兜底、剧集日期与类型翻译 |
| D-18 | 已完成（B48/B49） | `TmdbDetailExtras` 的四个缓存（相关作品、预告片、分集资料、季表）都是裸 map + 内联 TTL 判断，key 含 tmdbId 即「看过多少部片就有多少条」，且从不清理。与 D-14 同一形状 | B46 建的缓存泛型化成 `TmdbMemoryCache<T>`，四处改用 `get`/`put`，删掉四个 Entry 类与四处时间戳判断，上限 64 条按最久未用淘汰。`TmdbMemoryCacheTest` 补「同 key 重复写入只留一条」。`TmdbPeople.personCache`（值带 60 条年表）与 `popularPeopleByRegion` 由 B49 收尾，上限分别取 32 / 16；`personNameIndex` 因值仅 20 字节、无过期语义而**明确保留**，理由写在源码注释里 |
| D-19 | 已完成（B52） | 条目唯一键 `mediaType:tmdbId` 手写 26 处（去重、LazyColumn key、转场 seed、缓存索引）。改一处格式不会带动其余，症状是命中率下降与列表滚动错位 | 收成 `TmdbMeta.key`（实例）与 `TmdbMeta.keyOf`（仅参数 / 非 TmdbMeta 类型），删除 `TmdbMetaIndex.indexKey`；来源前缀保留在调用方。R19 封住复发，`TmdbMetaKeyTest` 3 条钉住格式与索引往返 |
| D-20 | 已完成（B53） | 四处「注释承诺了、代码已经不这样做」的残留：`HapticHelper.testVibrate`、`PosterTone.prefetchPosterTone`、`AnimatedMainScreen.LIVE_FADE_HEIGHT` 与 `NavBarGlassPanel`（后者注释说「当前为 false」，而面板已改成无条件绘制）；`TvBoxRepository.rawLives` 零观察者 | 全部删除，`_rawLives` 改名 `rawLives`。**明确不删**：`TVBox` 订阅与 MacCMS 响应里 7 个零引用字段（`wallpaper`/`quickSearch`/`filterable`/`playerType`/`pagecount`/`vod_sub`/`vod_area`）——它们是外部协议映射面，不是死代码，下一轮不要重扫 |
| D-21 | 已完成（B54） | TMDB 类型 id → 中文名有三份：筛选栏 `RexGenreOptions`（12 条，**`99` 写作「纪录」**）、首页 `GENRE_BROWSE_LIST`（14 条）、`TmdbGenreNames`（27 条，与 `TmdbGenreZh.ID_MAP` 一字不差）。`filterTmdbResults` 拿筛选栏那份比对卡片上由 `ID_MAP` 翻译出的 `genres`，靠 `contains`（「纪录片」包含「纪录」）才没坏——换个词就静默筛不出东西 | 加 `TmdbGenreZh.fromId`，三处都改从它取名；`GENRE_BROWSE_LIST` 只留 14 个 id 的顺序，`TmdbGenreNames` 整个删除（唯一调用方式 `of(ids, limit = 2)` 等价于 `fromIds(ids).take(2)`）。行为变化：筛选栏 chip「纪录」→「纪录片」。`SearchFilterRulesTest` 6 条 + `TmdbGenreZhTest` 5 条。**`contains` 的宽松比对本轮不动**：收紧它等价于讨论「`genres` 该存 id 还是名字」，是另一个话题 |
| D-22 | 已完成（B55），手感待真机 | 手写的按压缩放 14 处（11 个文件）：每处都是 `MutableInteractionSource` + `collectIsPressedAsState` + `animateFloatAsState(spring(...))`，参数两档（Medium / MediumLow）、条件三种（无 / `enabled` / `onClick != null`），改一处曲线不会带动其余 | 收成 `rememberPressScale(source, enabled, soft)`，14 处全部迁移，连带删掉成片的 `animateFloatAsState` / `spring` / `Spring` / `collectIsPressedAsState` import。**与 `bouncyClickable` 不合并**：那个自己接管点击并能对瞬时轻触播完整动画，这个只读按压状态。R20 封住复发（探针验证过报得出来）。**明确不动**：`StandardDialog` / `StandardPullToRefreshBox` 的入场缩放、`bounceScale` / `iconBounceScale` 的一次性弹跳、视差与背景缩放。数值与曲线一字未改，但按压手感是最容易被手指察觉的交互，签名问题解决后应顺手过一遍 |
| D-23 | 已完成（B56），真机播放待验 | `LiveStreamPreview` 与 `MobileVideoPlayer` 各自构造 ExoPlayer 时都写了一遍 `DefaultHttpDataSource.Factory()`（移动端 UA + 跨协议重定向 + 20s/25s 超时），一字不差。一处漏改的症状是「预览能播、点进去播不了」——同一条视频在两个地方行为不同，几乎无法从现象反推 | 收成 `ui/components/PlayerDataSources.kt` 的 `mobileMediaSourceFactory(context)`，UA 与超时**原样搬过来没有重选值**。R21 封住复发（探针验证过）。**不做**：TMDB / 采集源 / WebDAV 的 OkHttp 客户端仍各自配置（D-5 已论证没有两组完全相同），R21 只管 Media3 的 HTTP 数据源 |
| T-1 | 已覆盖 | 159 个 JVM 用例 + 21 个仪器化用例 | JVM 侧新增订阅结构解析 10 条（`parseSubscriptionContent` 可测入口）、路由编解码 14 条、搜索筛选 6 条与类型表 5 条；仪器化侧新增 `resolveRelativeUrl` 6 条（JVM 里 `Uri.parse` 是抛 "not mocked" 的桩，异常还会被函数自己的 catch 吞掉，看着像通过）与路由真机契约 7 条。仍然是本地回归工具，不进 CI（runner 上没有设备） |
| T-2 | 已接入 | CI 工作流已声明架构检查、JVM 测试与 release 构建 | 已推送 `main`（2026-11-29，`6892f98..3d067e2`），工作流随推送执行；本轮结论未以 CI 为依据 |
| T-3 | 待评估 | Gradle 文本规则只能发现特定写法 | 如果规则出现误报或需约束依赖图，再考虑 AST / Lint；先不加整套格式治理工具 |
| T-4 | 已接入 | `:app` 打开 `allWarningsAsErrors`（B18），Debug、单测与 Release 三个 Kotlin 编译任务全量重编译通过；反例（未使用局部变量）立即失败 | 若依赖升级带来成片新告警，逐个修或定点 `@Suppress` 并写明原因；不要整体关掉开关 |

## 暂不实施的变更

- 改 WebDAV 同步删除语义、存储格式、凭据策略或播放回退属于产品或数据迁移决策，不作为无行为改动的重构。
- 多模块或替换播放器不预先承诺。只有包级边界稳定，且有可度量的依赖隔离/构建收益时再评估。
