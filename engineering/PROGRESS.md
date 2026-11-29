# 架构治理批次记录

基线 `6892f98`，在隔离分支 `worktree-arch-governance` 上完成，**2026-11-29 快进合入 `main` 并推送 origin**。构建通过、线上 CI、真机验收分开记录。

| 批次 | 变更 | 验证和边界 |
| :--- | :--- | :--- |
| B1 · `6edefec` | 删除无调用方的 Fragment、XML 导航/布局与相关资源，移除直接依赖，架构规则接入 `preBuild` | Debug 构建通过；Material Views 仍为启动主题提供资源，不在本批替换 |
| B2 · `9a7e30e` | 路由模板、路径构造和类型化参数收敛到 `ui/navigation`，迁移全部跳转调用方 | Debug 构建通过；无 NavHost/真机端到端验收，见 A-1 |
| B3 · `f684e02` | 删除两个实际无入口的分类页、失效开关和未使用图标；保留源站分类 | 引用检查及 Debug 构建通过；未装机 |

## B4 · 时间契约和测试基线

合并播放器、观影页、直播节目单、两个 XMLTV 解析入口的时间规则；保留小时位、截图文件名、EPG 日键及旧解析顺序。新增 JVM 契约测试与 CI 测试步骤。独立复审发现导航退场缓动误改和时区被格式器初始化时机固化，恢复旧缓动并让 EPG 无后缀时间使用当前本地时区；完善检查范围以覆盖资源目录、生产变体与命名路由参数。未扩展到任意 Kotlin AST 路径推断。

验证：本地架构检查、17 个 JVM 测试、Debug 与 Release 构建均通过。未验收真机、真实订阅或远端 CI。协议遗留见 [任务池](TASKS.md) D-8，路由符号解码见 A-1。

## B5 · 分类缓存与数据层方向

旧分类加载器没有生产调用方，删去它、私有缓存和三个恒为空的候选。保留源站分类的 30 分钟行缓存，转由 TVBox 仓库持有；清订阅后仍清搜索结果，但由发起该动作的 UI 调用。采集、观影和播放统一引用 `core/model`，不改缓存 JSON 的字段或播放回退。R12 拦住数据层直接引用 UI。

本地 9 条架构检查、20 个 JVM 测试、Debug 与 Release 构建均通过。独立复审核对了详情回退、分类缓存、JSON 兼容和订阅清理，未发现新增问题。临时在 Debug 源集中加入数据层到 UI 的导入以及 `layout-land` XML，R12 和 R3 均在构建前报告了对应文件和行号，移除反例后检查通过。

待真机验收：分类返回首帧、下拉及换站刷新、清订阅后搜索结果，以及升级后从旧历史续播。尚未装机、使用真实订阅或运行远程 CI。

## B6 · 共享设置与 TMDB 依赖方向

`data/settings` 持有播放与 TMDB 偏好，应用入口负责接线，仓库持有鉴权及线路重置策略。沿用 `playback_prefs` 的键、值与空值回落。TMDB 查询端统一映射地区选项为 Discover 参数。R13 拦截共享设置对 TMDB 或观影包的直接引用。

本地 10 条架构检查、22 个 JVM 测试、Debug 和 Release 构建通过。临时引入反向导入时，R13 报告了文件和行号。独立复审确认首次恢复、同值重存、清空回落与地区参数保持原行为。旧有的首页同值重存行为仍待真机核对：仓库复位后，当前首页可能需要手动刷新。未运行真实网络、真机或远程 CI。

## B7 · 偏好只保留一份进程内状态

播放、WebDAV、触觉偏好原本各维护一个 StateFlow 加一组 volatile 字段，写入要同步两处。现统一为一份状态：UI 继续观察 `prefsFlow`，非 Compose 读取改取同一份值，写改用原子更新。触觉类中无人调用的公开字段一并删除。DataStore 名称、键、默认值和落盘时机不变。

验证：架构检查通过，23 个 JVM 测试通过（含同一状态两次不同开关写入不互相覆盖）。按本轮要求未重新打包 APK，Release 冷启动与触觉手感未验。剩余同类清理见 D-4。

## B8 · 站点可搜索判据归一

「订阅未禁用搜索且 api 是 HTTP(S) 地址」原先在仓库的两处过滤、TMDB 找源和搜索页站点计数里各写一遍，任一处调整都要改四份。现由 `TvBoxSite.canSearch` 一处判定，四个调用方改为读取该属性；条件表达式与空值处理保持原样（未写 `searchable` 视为可搜索）。

验证：架构检查与 23 个 JVM 测试通过，新增用例覆盖 HTTP、显式禁用、`clan://` 与空地址。未装机，跨站搜索与追剧反查的真实站点行为未复验。

## B9 · 片名归一移出 TMDB 包

刮削比较和历史判定共用同一套片名规则，但规则写在 `data/tmdb`，导致观影数据反向依赖 TMDB。现移到 `core/text/TitleNormalizer`：`TmdbMatcher` 只保留刮削打分与类型推断，TMDB 各处和 `WatchStore` 直接引用新位置，规则本身未改。

验证：11 条架构检查、26 个 JVM 测试通过。新增用例锁定括号/季数/画质/标点剥离、末尾年份剥离与年份提取的现行行为（含单字标题加年份不剥离这一现状）。临时引入 `data/watch` 到 `data/tmdb` 的导入时 R14 报出文件名与行号。未装机；历史匹配与刮削的真实片名未复验。

## B10 · 删除无人调用的设备信息与反向查询

`DeviceProfileProvider` 及其在 `MainActivity` 的注入字段没有任何读取方，`TmdbCache.getById` 也没有调用方，一并删除。Hilt 注解与依赖保持不变：是否移除已无注入点的 Hilt 是技术栈决定，登记为 D-9，不在本批顺手改构建配置。

验证：11 条架构检查与 26 个 JVM 测试通过（Debug 源码可编译）。未构建 APK，未装机。

## B11 · 找源编排移出 TMDB 包

`TmdbSourceFinder` 同时用到 TMDB 条目、采集源检索和片名比对，却放在 `data/tmdb`，使元数据层反向依赖采集源。现移到 `data/source`，只改包名与两处界面导入；查找顺序、并发兜底、评分阈值和单站点超时未变。R15 锁住方向。

验证：12 条架构检查、26 个 JVM 测试通过。临时在 `data/tmdb` 引入采集源导入时 R15 报出文件名与行号。未装机；TMDB 首页详情与观影列表反查链路未复验。

## B12 · 刮削接受规则的 JVM 基线

给 `TmdbMatcher` 补纯逻辑用例：完全相同、仅包含、完全无关、续集包含原名、年份近远、空标题与类型推断，把「包含关系 30 分，须靠年份或热度补到 45」这条硬底线固定下来。写用例时发现 `guessType` 的注释声称「副标题带集也算剧集」，实现里并没有这项判断；本批只把注释改成现状，是否补集数判断登记为 D-10，需真实样本。同时在架构文档记录按 import 统计的包级依赖（当前无环）。

验证：12 条架构检查、33 个 JVM 测试通过。未装机。

## B13 · 删除无人读取的订阅规则模型

`TvBoxConfig` 声明了 `parses` 与 `rules`，对应两个 DTO 只被这份声明引用，仓库和解析器都不读取。Gson 会忽略未声明字段，删掉后订阅结构解析行为不变。

验证：12 条架构检查、33 个 JVM 测试通过（Debug 编译通过）。未用真实订阅复验解析，未装机。

## B14 · 海报字色与动态字色类型归一

详情页与首页轮播各自定义了一组同值字色（`BTextPrimary` 与 `InkPrimary` 等，浅深各两档），又各自声明了一个只有 `primary/secondary` 的 data class。现合并为 `ui/theme/PosterInk` 与 `PosterTextColors`，数值与 CompositionLocal 默认值逐一保持。页面各自的遮罩与底色（`HeroScrim`、`HomeBaseColor`、`HomeScrim`）数值和用途不同，没有并入。

验证：12 条架构检查、33 个 JVM 测试通过。未装机，浅深两套观感未用截图复核。

## B15 · 「同一部作品」判定的 JVM 基线

追剧清单、观看历史与详情缓存全靠 `WatchStore.isSameWork` 对齐，此前没有任何用例。补上 id 相同、标题相同、画质与季数噪声、末尾年份、前缀容差、无关标题与空标题几类断言。写用例时确认现行前缀规则会把续集并进正传（「流浪地球2」判为「流浪地球」），本批只钉住现状，是否修正登记为 D-11。

验证：12 条架构检查、41 个 JVM 测试通过。未装机，真实历史数据的合并结果未复验。

## B16 · 编译器告警清零

每次全量编译都在重复报告同一批信号：没有读取的参数、算完没人用的局部量、多余的类型转换，以及 `Icons.Default` 里的废弃图标。逐项删到调用方，不做等价改写：`ItemAnimationCompat` 里没有任何调用方的 `animateItem` 扩展删除（文件只剩 `bouncyClickable`，随之改名）；`HeroBlurBackdrop` 这个弃用空壳删除；`HeroPosterPager` 的 `height` 正文从未读取；`StandardPosterCard` 的五个死局部量；`AnimatedMainScreen.onNavigateToSearch` 与导航栏的 `homeScrollState`/`heroHeightPx`（导航材质早已固定，不再按滚动深度切换）；`SourceCategoryScreen.onSearchClick`、`ProfileScreen.onOpenSettings`、`applySingleConfig` 的 `sourceUrl`；Gson 反序列化处多余的 `as? List<...>` 与 `@Suppress`；播放器里无用的 elvis 与多余安全调用；搜索页重名与死变量。图标换 `AutoMirrored`、`Divider` 换 `HorizontalDivider`，都是编译器指定的改名替换。

风险最高的是去掉 `as?` 的位置（站点缓存、详情缓存、收藏、历史、EPG 地址）：Gson 返回 null 时，`?.filterNot` / `.orEmpty()` 仍给出空列表，与旧写法一致。

验证：`compileDebugKotlin --rerun-tasks` 全量重编译零告警，架构检查 12 条通过，41 个 JVM 测试通过。未构建 APK/Release，未装机——本批不改行为，证据是编译输出与退出码，观感需真机复核。是否把告警升级成构建失败见 [任务池](TASKS.md) T-4。

## B17 · 采集源详情转线路的 JVM 基线

`vod_play_from` / `vod_play_url` 是全应用唯一的线路来源：播放器、追剧清单和观看历史都读这份解析结果，此前没有一条用例。补 13 条锁定现行规则——多线路顺序与线路名大写、没有分隔符的整段地址按「正片」收下、空线路被丢弃后线路 ID 保留原下标、多余的地址块被忽略、空分集段让集号跳号、一条线路都没有时回落到内置示例流、缺字段时的占位值、标签顺序、描述里只剥标签不解码 HTML 实体、绝对地址原样返回。

写用例时确认了两处现状，本批只钉住不改：`vod_play_from` 为空串时不走示例流回退，而是产出一条名字为空的线路；流地址里出现 `#` 会被切成两条分集。

验证：12 条架构检查、54 个 JVM 测试通过（新增 `TvBoxVodParseTest` 13 条）。`resolveRelativeUrl` 的相对路径分支依赖 `android.net.Uri`，JVM 单测跑不了，未覆盖；订阅结构、直播 txt/m3u 与 EPG 解析仍未覆盖。未装机，真实订阅未复验。

## B18 · 告警即失败

B16 把告警清零过一次，但 Gradle 默认不会因为新告警失败，同一批噪声会重新长回来。给 `:app` 打开 `kotlinOptions.allWarningsAsErrors`，把「零告警」从一次人工清理变成编译期闸门。顺带删掉主题管理器里无人读取的兼容属性 `themePreferenceFlow`——同一类「留着给人看」的死接口。

验证：Debug、单测和 Release 三个 Kotlin 编译任务全量重编译（`--rerun-tasks`）通过；随后在 `src/debug` 临时加入一个含未使用局部变量的文件，构建立即以 `e: warnings found and -Werror specified` 失败并报出 `WarningNegativeProbe.kt:8`，删除后恢复通过。架构检查 12 条、54 个 JVM 测试通过。未构建 APK，未装机。

## B19 · 直播源解析的 JVM 基线

直播是仅次于点播的入口，而 txt（`频道名,url` + `#genre#`）与 m3u（`#EXTINF`）两条解析路径此前没有用例。补 15 条：分组切分与顺序、地址里再出现逗号、注释/空行/无地址行被跳过、`#genre#` 前没有频道时不产生空分组、m3u 的 group-title/tvg-id/tvg-logo/频道名提取、缺名字时的占位名、分组按首次出现排序、`extractEpgUrls` 的多地址拆分会去重。

写用例时确认三条影响真实源的限制，本批只钉住不改：m3u 里只有 http(s) 地址会被收下（rtmp/rtsp 直接丢）；条目缺 `group-title` 时沿用上一条的分组而不是回到默认分组；EPG 地址只接受 http(s)，同目录相对路径被过滤。

验证：架构检查 12 条、69 个 JVM 测试通过（新增 `LiveChannelParseTest` 15 条）。解析路径里的相对地址仍依赖 `Uri`，JVM 单测覆盖不到；订阅结构、XMLTV 节目单与 gzip 分支仍未覆盖。未装机，真实直播源未复验。

## B20 · 海报底板与次要中性灰各收一处

`0xFF1B2028` 既是首页轮播的占位/失败画刷，也是首页各海报行压在图片下面的底色（7 处、2 个文件）；`0xFF8E8E93` 既是观影清单的统计与元信息灰，也是搜索页的提示文字与未选中胶囊灰（7 处、2 个文件）。两处都属于「同一语义、同一数值」，收进 `ui/theme/SemanticColors` 的 `PosterFallbackColor` 与 `MutedInkColor`，引用位置不变。页面各自的遮罩、玻璃叠层与品牌色数值虽接近但用途不同，仍未并入，也不按数值去重。

验证：`-Werror` 下的全量 Debug 编译零告警；`rg '0xFF1B2028|0xFF8E8E93'` 只剩令牌定义本身；架构检查 12 条、69 个 JVM 测试通过。未构建 APK，未装机，浅深两套观感未用截图复核。

## B21 · 评估 D-5：六个 HTTP 客户端不合并

逐个核对六份 `OkHttpClient` 配置后，结论是**不合并**，本批没有代码改动：

| 调用方 | DNS | 连接 / 读取 | 其它 |
| :--- | :--- | :--- | :--- |
| `TmdbClient` | 私有 `TmdbDns` | 3s / 4s，call 7s | 双线路冷却 |
| Coil 图片加载 | 私有 `TmdbDns` | 8s / 10s，call 15s | 磁盘 + 内存缓存 |
| `BingWallpaper` | 系统 | 10s / 15s | — |
| `WebDavSync` | 系统 | 10s / 25s，写 25s | 鉴权头 |
| `TvBoxParser` | 系统 | 15s / 20s | 显式写了两个默认值 |
| `EpgGlobalSource` | 系统 | 15s / 40s | 12 小时 TTL |

超时、DNS 与重定向没有任何两组完全相同；三处 `User-Agent` 字符串也不是同一份（EPG 端点、嗅探真实页面、Bing 图片接口各有取舍）。抽一个「带五种覆盖的基础配置」只会把六份配置换成六份覆盖，不减少任何要维护的知识，还多一层间接。按任务池的约定，候选不等于必须新增的抽象，故关闭。

验证：仅阅读配置与调用点，未改代码；架构检查与 69 个 JVM 测试保持通过（本批无改动，未重跑构建）。真实网络行为仍只有真机可验。

## B22 · 令牌不许再被写字面量绕过

B14 和 B20 把海报字色、海报底板与次要中性灰收成了令牌，但没有任何东西阻止下一个页面再把同样的十六进制写回去。新增 R16：`ui/theme` 之外出现这六个已收敛的字面量即构建失败。规则只盯成为令牌的取值，页面自有配色不受影响，不做全量「禁止色字面量」——那会逼出只为过检查的假令牌。

验证：`verifyArchitecture` 13 条规则通过；在 `src/debug` 临时写入 `Color(0xFF8E8E93)` 后，检查以 `ColorNegativeProbe.kt:6 …（R16）0xFF8E8E93` 失败，删除后恢复通过。69 个 JVM 测试保持通过。未构建 APK，未装机。

## B23 · 续集不再并进正传（D-11 决定）

`isSameWork` 原先只要「归一化后一个是另一个的前缀、长度差 ≤ 6」就判同一部，于是「流浪地球2」被并进「流浪地球」，观看历史、追剧清单和详情缓存跟着合并。现把前缀容差限定为**只吸收分集与版别写法**：多出来的部分必须是集数/进度（`第1集`、`更新至12集`、`第3期`）或版别音轨词（`加长版`、`导演版`、`国语` 等），纯数字结尾（续集编号）和其它片名一律算另一部作品。`雪中` 与 `雪中悍刀行` 这类误合并也一并修掉。

这是数据语义变更，已按确认执行：**磁盘上已经被合并的旧记录不会自动拆开**，只有后续比较与写入按新规则走；老用户的历史条数在升级后可能不变，但再次播放续集时会各自新增/更新自己的记录。

验证：`WatchStoreSameWorkTest` 从 8 条扩到 10 条，覆盖分集/进度/版别仍合并、`流浪地球2` 与带空格的 `流浪地球 2` 不合并、共享前缀的不同片名不合并；架构检查 13 条、71 个 JVM 测试通过。未装机，真实历史数据升级后的显示未复验。

## B24 · 真机验收与采集源 User-Agent

真机（OnePlus 13s / CPH2723，Android 17 / API 37，1216×2640）装上 Debug 构建逐项验收。安装一律 `adb install -r`，用户已有的订阅、观看历史、搜索历史均在，冷启动后仍在。（原文写的是 Android 14，那是从 UA 字符串抄的；`ro.build.version.sdk` 实测为 37，B27 订正。）

**代码改动只有一处：`TvBoxParser.DEFAULT_UA`。** 验收换站时发现「光速影视」的分类标签页稳定报「分类加载失败」，重试无效。命令行复现：同一个 `?ac=list` 地址，带应用原来的 `okhttp/3.15 (… MobileBox)` 返回 `HTTP 403` + `cf-mitigated: challenge`（Cloudflare 机器人挑战），带普通浏览器 UA 返回 44 个分类的完整 JSON。改成移动浏览器 UA 后重新装机：

| 检查点 | 结果 |
| :--- | :--- |
| 光速影视分类与片单 | 正常：电影/记录片等分类行带真实海报 |
| 切回暴风影视（用户原激活源） | 分类与片单不变，仍是电影片/连续剧等行 |
| 跨站搜索「蜘蛛侠」 | 有结果的站点从 3 个增至 6 个（新增光速影视、非凡影视） |
| 直播页 | 仍是 4 组 19 / 17 / 12 / 12 |

订阅拉取共用同一个 UA，切换前后订阅本身没有被重新拉取，未出现回归。

**A-6 冷启动实测（结论：不改代码，记录为待确认）。** 用 `screenrecord` 逐帧（10 fps）比对冷启动，应用内选深色、系统为浅色时，启动窗口是系统按**系统** uiMode 渲染的近 1.2 秒白屏，之后才是深色界面。试过在 `attachBaseContext` 里读主题偏好并用 `applyOverrideConfiguration` 覆盖 uiMode：日志确认覆盖生效（`night=32` / `sysNight=16`），但录屏帧与修复前完全一致 —— 启动窗口由系统进程按设备配置绘制，进程内的资源覆盖管不到它，因此该改动**已回退**，不留一次主线程同步读 DataStore 的开销。要把这 1.2 秒白屏换成品牌深色，只能改主题里的固定启动底色，代价是浅色用户会看到深色闪屏，属观感决定，记入任务池 A-6。

**其余验收项**

| 项 | 真机结果 |
| :--- | :--- |
| A-1 导航 | 搜索→详情、观看历史行→详情（续播入口）、观看历史列表、直播→点播均走通；人物页依赖 TMDB，本构建无 Key，未验 |
| A-2 海报卡语义 | 浅色主题截图核对：搜索页海报卡＝海报＋片名＋`评分 · 状态` 一行；直播是横向频道卡。两者语义不同，不合并不变量 |
| A-4 时间显示 | 历史行「看到 02:13 / 2:25:31 · 累计 2 分钟」，播放器内进度同值 |
| A-5 浅色观感 | 设置页、我的、搜索页逐页看过：浅底深字、次要灰可读，海报遮罩与动态字色未出现黑底黑字 |
| D-1 分类刷新 | 换站后分类标签页立即切到新源（不是旧源残留缓存），并真实渲染过「分类加载失败 + 重试」错误态；**清订阅未执行**，会删掉真机上的真实订阅且无法恢复 |
| D-3 偏好恢复 | 冷启动后激活站点、深浅色模式、观看历史、搜索历史均恢复 |
| D-6 详情交接槽 | 连续打开两个不同详情、从历史行进入详情，均显示对应条目，没有串数据 |
| D-11 续集拆分 | 播放「复仇者联盟」后观看历史 10→11 条，新记录与既有「复仇者联盟5 · 预告片」各自成条；再播同标题仍更新原记录（01:44→02:13），未产生重复行 |

验证：架构检查 13 条、71 个 JVM 测试、Debug 构建通过。本批**没有验证**任何 TMDB 路径——当时的构建没有 TMDB Key，`local.properties` 里只有 SDK 路径，页面显示「未配置 TMDB API 密钥」；这部分在补上凭据后由 B25 补齐。Release 构建与远程 CI 仍未跑。

## B25 · TMDB 数据源真机验收

工作区的 `local.properties` 补上 TMDB 凭据后重新构建装机，把 B24 里因为「未配置 TMDB API 密钥」而空着的路径全部走过一遍。凭据只存在于被 gitignore 的 `local.properties`，不落进任何提交。

| 路径 | 真机结果 |
| :--- | :--- |
| 首页 | 英雄轮播（海报、`电影 · 2026 · ★ 7.0`、简介、分页点）＋「正在热映」行带真实海报，不再显示「未配置 TMDB API 密钥」 |
| TMDB 详情 | 打开「海豹小子」：`2026 · 喜剧片 · 更新至HD · 7.4`＋简介＋演职人员（导演、演员及其角色名），找源得到两条线路：暴风影视·BFZYM3U8、光速影视·GSYUN。光速这条正是 B24 修掉 UA 拦截后才能出来的 |
| 人物页 | 「克里斯·帕拉特」：60 部作品、X/IG 账号、按年份分组的作品时间线（2027 纪录片 / 2026 海豹小子），每条带「饰演 …」与「制作人」 |
| 人物页→详情 | 点时间线里的「海豹小子」跳回该片详情，数据与首次进入一致 |
| TMDB 搜索 | 落地页有类型/分类/年份筛选、人物行、`电影 (14)` / `电视剧 (14)`；搜「星际穿越」得到 `电影 (5)`，首项 `★ 8.5 · 2014` |
| 搜索→详情→播放 | 进入「星际穿越」详情（2014·剧情片·完结·8.5）后点「立即播放 · HD国语」，视频正常起播；观看历史新增「星际穿越 · 正片　看到 00:46 / 2:51:00 · 累计 46 秒」 |
| 首页快照 | `force-stop` 后冷启动，首页直接是完整内容（英雄区＋正在热映行），没有空骨架或多行 placeholder 的中间态 |
| D-11 待播侧 | 追剧清单同时加入「复仇者联盟」与「复仇者联盟5」后为「共 2 条」，两条各自成条；核完即删除，清单回到 0 条 |

一处未定性的观察：从人物页跳到详情页后，连按返回没有反应，先滑动一次页面再按返回才退出。只出现一次，没有单独复现，先记下来不当作缺陷处理。

验证：架构检查 13 条、71 个 JVM 测试、Debug 构建通过。仍**没有**单独观测 TMDB 双线路切换（需要人为把主线路打挂）；Release 构建与远程 CI 仍未跑。

## B26 · A-6 决定：启动底色保持跟随系统

B24 的逐帧实测把 A-6 收敛到只剩一个选择：要不要把启动窗口底色固定成品牌深色，用「浅色用户看到深色闪屏」换掉「深色用户看到白屏」。决定是**不改**，理由是默认设置就是「跟随系统」——应用内深浅色与系统对齐是常态，只有显式选了相反主题的用户才会遇到这 1.2 秒；为此给常态中的浅色用户制造闪屏不划算。

本批没有代码改动：`Theme.MobileBox` 继续用 `Theme.Material3.DayNight.NoActionBar`，启动窗口按系统 uiMode 解析；`values-night` 与 Material3 默认值保持原样。前一批试过的 `applyOverrideConfiguration` 覆盖已在 B24 回退，仓库里没有残留。

若将来启动耗时降下来（当前冷启动约 1.9s、启动窗口约 1.2s），这一项会随之变轻；到那时再评估是否值得动主题。

验证：仅决策与文档，未改代码；架构检查 13 条与 71 个 JVM 测试保持通过（本批无改动，未重跑构建）。

## B27 · 仪器化测试网（真机回归）与 D-8 修复

B26 之后，每一项「需要验收才能动」的待办都卡在同一个缺口：没有真机测试网。这一批把它补上，第一轮就收回利息——抓到一个 JVM 单测看不见的数据 bug。

**新增测试层**（`app/src/androidTest`，8 个用例，本地 54 秒跑完）：

- `EpgXmltvInstrumentedTest`（4 个）：XMLTV 解析的顺序、重复时段去重、坏数据丢弃与 `display-name` 别名命中；带连字符与紧凑两种时间写法；`.gz` 解压分支；HTTP 503 走失败而不是返回空表。用 `MockWebServer` 喂内容，不碰外网。这些分支 JVM 永远测不到，解析入口是 `android.util.Xml`。
- `ShellSmokeTest`（4 个）：四个底部 Tab 各自的地标文字、快速来回切换后外壳仍在、设置页主题弹窗能开能取消、我的页三个区块在。断言的是「结构还在」，不是「数据对不对」。

工具选择踩了一次坑：先按惯例用 Espresso + Compose ui-test，四个界面用例全崩在 `Espresso.onIdle` 反射 `InputManager.getInstance()`——本机 API 37 已移除该方法。换成 UiAutomator（无障碍树 + 真实触摸注入）后全绿，单测依赖改为 `androidx.test.ext.junit` / `runner` / `uiautomator`。第二个坑：设置页是 `LazyColumn`，主题行排在所有订阅条目之后，没滚到就不在合成树里，`findObject` 直接拿到 null；补了 `revealSettingRow`，先滚再断言。

**由此抓到的真 bug（D-8）**：`SimpleDateFormat` 默认宽松，紧凑格式 `yyyyMMddHHmmss` 能把 `2026-01-28 16:00:00`「成功」解析成 2025-11-30 22:08，整张节目单因此错位。修法是给每条格式配一个形状正则，先筛形状再交给宽松解析：原有三种写法仍全部接受（不误拒历史数据），紧凑写法照旧按本地时区。锁定靠仪器化用例 2 个 + JVM 用例 5 个（`DateParseEpgTimeTest`），JVM 单测总数 71 → 76。

**数据安全**：第一次跑 `connectedAndroidTest` 时，AGP 按默认行为把 app 与 test 两个 APK 一起卸载，真机 `/data/data` 连观看历史一起被删（历史 12 → 2 条，订阅由 `BuildConfig.DEFAULT_SUB_URL` 自动恢复）。已在 `gradle.properties` 加 `android.injected.androidTest.leaveApksInstalledAfterRun=true`，之后每次跑完都回真机核对数据仍在。这条写进了 RULES 的仪器化硬要求。

**另一处环境坑**：手机同时开着 USB 与无线调试，`adb devices` 出现两条同序列号 transport，AGP 会把 8 个用例拖成十几分钟，USB 一抖动还整体失败（`DeviceException: No connected devices!`）。只留一条通道后 54 秒跑完；USB 掉线时改用无线通道同样能跑。

顺带订正一处事实：B24 头行把本机写成 Android 14，那是从 UA 串抄来的；`ro.build.version.sdk` 是 37（Android 17），Espresso 崩溃正是这个版本差异造成的。

验证：`./gradlew :app:connectedDebugAndroidTest` 8/8 通过（BUILD SUCCESSFUL，54s，真机 CPH2723 / API 37）；`:app:testDebugUnitTest` 76 个用例通过；`verifyArchitecture` 13 条通过。

## B28 · A-3 第一步：详情页的合并口径搬出 Composable

A-3 要做的是「按状态/副作用的所有权拆」。第一批挑的是详情页里**属于数据口径、却被界面持有**的那部分：`MovieDetailScreen` 在 `remember` 块里算三件事——TMDB 条目没找到源时的底座、找到源后的文案覆盖、站内进入后的异步增强，外加首屏海报的三层优先级。这些不是排版，是产品规则；住在 1400 行 Composable 里既没法测，也拦不住回归。

搬去 `data/source/DetailEnrichment`（与找源编排同一层，因为它同时认识 TMDB 条目和订阅源）：

| 场景 | 入口 | 线路 / 集数 / 演职员 | 文案与图 |
| :--- | :--- | :--- | :--- |
| 站内进入，刮削成功 | `overlayTmdb` | 源站 | TMDB 覆盖；标签去重后 TMDB 优先、源站标签补位、上限 6 |
| TMDB 入口，回源找到可播条目 | `withTmdbCopy` | 源站 | TMDB 覆盖；标签整份换成 TMDB 类型 |
| TMDB 入口，没找到源 | `tmdbOnlyDetail` | 无（绝不造测试流） | 全 TMDB |
| 首屏海报 | `heroPoster` | — | TMDB 高清 → 合并后 → 进入时带的那张 |

**三条路径没有合并**：结果不同（尤其标签策略），合成一条会改掉线上观感。搬的是位置，不是语义。顺带把「评分要够 10 票才采信」从三处抄写收成一个 `MIN_VOTES`。

新增 `DetailEnrichmentTest`（14 个 JVM 用例）：票数门槛（9 票不采信、10 票采信）、评分格式、类型互相包含去重、标签上限 6、占位分类「影视」视为无分类、真分类不被类型覆盖、海报三层优先级、TMDB 入口不带线路、空 meta 原样返回、线路与集数恒由源站提供。JVM 单测 76 → 90。

真机验收（CPH2723 / API 37）：历史行 → 详情页，海报、简介、演职人员、分类（冒险/惊悚）、播放源两条线路都在，与改动前一致；首页「正在热映」→ 详情页，片名/年份/评分 7.7/简介/「立即播放」正常。`verifyArchitecture` 13 条通过，Debug 构建通过。

没做的：`tmdbOnlyDetail` 的真机路径没单独验（要构造「TMDB 有、订阅源查不到」的片名）；详情页还剩播放编排（线路/剧集选择、起播、失败接力）与视觉编排（入场、海报采样、预组合）两块在 Composable 里，属于后续批次。

## B29 · D-12 定案：TMDB 数据来源按地区显示

B27 真机核对时发现设置页写着「TMDB 数据来源语言 / 当前: 台剧」，而同一个枚举里「中文 / 日文 / 韩文」是语种、「欧美 / 英剧 / 台剧 / 港剧」是地区。定下的口径是：**显示地区，默认跟随系统**。

- `TmdbRegionFilter.settingsTitle` 不再是 `label` 的默认别名，两套文案各自写全：`跟随系统 / 中国大陆 / 欧美 / 英国 / 台湾 / 香港 / 日本 / 韩国 / 泰国`；
- 设置行标题改成「TMDB 数据来源地区」；副标题在跟随系统时是「跟随系统 (当前: 中国大陆)」，否则「当前: 台湾」；
- 选项弹窗标题同步改成「TMDB 数据来源地区」，跟随项写「跟随系统 (当前: 中国大陆)」。

没有改的是 `label`：榜单筛选的 chips 仍写「中文 / 欧美 / 英剧 / 台剧…」，那是按内容分类浏览的入口而不是设置项，用户在那里的心智是「看什么剧」而不是「哪个地区」。一个枚举、两套文案，各自面向不同界面，这个差别写在枚举注释里。

验证：Debug 构建通过，90 个 JVM 单测通过；真机（CPH2723 / API 37）看到「TMDB 数据来源地区 / 当前: 台湾」，点开弹窗九个选项都是地区名，跟随项显示「跟随系统 (当前: 中国大陆)」。

## B30 · A-3 第二步：详情页首屏表现编排搬出 Composable

B28 搬走的是「数据口径」，这一批搬「绘制编排」。详情页首屏有一整块东西互相牵制：滚动派生的遮罩与缩放进度、顶部下拉阻尼回弹、海报明暗采样与起手字色、交错入场时钟、屏外 4 个区块的预组合、状态栏图标明暗。它们共享同一批输入（滚动位置、首屏高度、海报地址、是否进入播放态），改一个阈值要翻五个地方核对。

整块搬进 `ui/detail/DetailHeroChoreography.kt`：

- `rememberDetailHeroChoreography(...)` 持有全部状态与 effect，返回一个 `@Stable` 的 `DetailHeroChoreography`；入场常量（`EntranceGroupCount`、起始延迟 200ms、单组 320ms、间隔 40ms、总长 600ms）与 `groupProgress` / `entranceMotion` 一并搬过去，仍是同一份数值；
- `MovieDetailScreen` 只剩一行调用加十三个别名，取值供下方绘制代码使用。

**两条绘制纪律原样保留**（写在新文件头部）：连续浮点在 `graphicsLayer` / `drawBehind` 的绘制阶段读，不在组合阶段读；派生布尔阈值用 `derivedStateOf` 只翻一次。搬的过程中「播放中不做下拉拉伸」的条件由 `playTarget == null` 改成构造参数 `playing`，语义不变，但让这个模块不再认识播放状态对象。

`MovieDetailScreen` 2830 → 2593 行（本批 −186 / +21）。

验证：Debug 构建通过（`allWarningsAsErrors` 绿）、90 个 JVM 单测通过、`verifyArchitecture` 13 条通过；真机（CPH2723 / API 37）从首页轮播进详情页，首屏海报/片名/元信息/简介/播放按钮排版与改动前一致，上滑后遮罩渐变、海报缩放、状态栏图标保持原样。没有逐帧比对入场动画，只核对了静止帧与滚动后的静止帧。

## B31 · A-3 第三步：播放接力的决策出 Composable，顺带修掉一个偏好竞态

详情页的播放编排留在页面里的是副作用（起播、动画、写历史），里面有两件事其实是**可判定的规则**，却只能靠真机点播去碰：

- 当前源失败后挑哪条线路接力：从 `anchor + 已试次数` 环形轮转，每条线路按 episodeId → 集名 → 第一集兜底；
- 从历史续播时定位到哪一集：多条线路都有这一集时取第一条，找不到就退回第一集（绝不把 A 集位置套到 B 集）。

搬进 `ui/detail/DetailPlaybackRules`，页面改调 `nextOnFailure` / `resumeTarget`；新增 10 个 JVM 用例覆盖编号一致、编号不同靠集名、兜底第一集、环形回绕、全部试完返回 null、空线路、续播命中首条/后置线路/已不存在。

**顺手抓到的竞态**：加完用例后全量跑，`PlaybackSettingsTest` 偶发失败（`assertEquals(true, prefs.backgroundPlayEnabled)` 读到 false）。原因真实存在：setter 先改进程内状态、再异步落盘，而 `init` 里的收集协程可能正把一份**写入前**的快照回填进来，把刚翻好的开关翻回去（设置页表现就是「点了又弹回来」）。修法是给每次本地写入记一个序号，收集协程在采集窗口内若发现序号变了就丢弃这次过期快照——落盘后必然还有一次带新值的快照，丢过期的不丢状态。

验证：Debug 构建通过，99 个 JVM 单测通过（90 → 99），`verifyArchitecture` 13 条通过；真机（CPH2723 / API 37）：点「立即播放」进原地播放，源失败后自动接力到下一条线路（界面提示「正在尝试 🚀 光速影视·GSYUN 直连」由 GSM3U8 切过来），全部试完显示终态「播放失败，请更换播放源。」，按返回退出播放态回到浏览态且页面不重载。

未做：这一部片子的两条线路都指向预告片且都失败，没有验到「接力成功继续播放」的正例；接力成功路径由 10 个纯逻辑用例覆盖。

## B32 · A-3 第四步：直播切线与守护判定出 Composable

`MobileVideoPlayer` 里那个 `while (true) + delay(400)` 的守护循环把三件事混在一起：备用源怎么排、
切到哪一条、这一拍要不要切。三件都是纯判定，却只能靠真机等 9 秒 / 12 秒才看得到。

搬进 `ui/player/LiveRouteGuard.kt`：`orderedSources`（当前源在前、去重、上次播通的线路若仍属于
本频道则提第一位）、`nextIndex`（到末尾返回 null，不回绕）、`decide`（Keep / Switch(原因) / Stop）。
阈值不在规则里，由调用方按 `GuardConfig` 传入 —— 它们是可调参数，不是规则本身。

`LiveRouteGuardTest` 10 条用例钉住边界（8_999/9_000、12_999/13_000、换台后记忆失效、末尾不回绕、
错误面板已弹后不再重复切），这些条件之前一条都没被覆盖。

验证：120 个 JVM 用例通过，`verifyArchitecture` 13 条通过，Debug 构建通过。未单独在真机等满
起播超时与卡顿超时去观测切台（两部片的线路都指向预告片且都失败）。

## B33 · A-3 第五步：设置整页搬出主页壳

`AnimatedMainScreen` 2409 行装两类东西：主页壳（底部导航、页面切换、共享转场宿主）和一整页设置
界面（920 行、7 个 composable）。设置页的改动与壳的改动互不相关，却共用同一个文件。

新增 `ui/settings/SettingsScreen.kt`（985 行），原样搬入 `ModernSettingsScreen`、
`SettingLeadingIcon`、`SettingSectionHeader`、`SettingRowItem`、`AboutAppDialog`。两个 TMDB 凭据
弹窗留在 `ui/main`：主页与搜索页也在用，跟着搬会让 `ui/settings` 反过来被主页依赖。

`AnimatedMainScreen` 2409 → 1497 行。行为无变化，纯搬迁。

验证：Debug 构建通过、120 个 JVM 用例通过、`verifyArchitecture` 通过；真机（CPH2723 / API 37）
设置页七行全部渲染，「TMDB 数据来源地区 当前: 台湾」、主题/播放设置分组与底部导航都在。

## B34 · A-1 收尾：路由查询值被二次解码、路径段不编码

两条都是「点进去参数被改掉」。修之前先弄清框架到底怎么解，结论推翻了流传的写法：

- 反编译 `navigation-common-2.7.7` 看到 `getMatchingPathArguments` 对正则捕获组调用 `Uri.decode`，
  匹配用的是原始串 `uri.toString()`；
- 再写 7 条真机用例把行为钉死，实测**查询值与路径段都只做 percent-decode，`+` 不会被还原成空格**。

于是两个缺陷的修法都变了：

1. **查询值被解了两次**：`NavArgs.decodedArg` 又调了一次 `URLDecoder`，「流浪地球+番外」变成
   「流浪地球 番外」。含空格的标题没事（空格→空格幂等），所以一直没暴露 —— `RoutesTest` 里
   `decode(encode(x))` 只验证了应用层自洽，恰好绕开框架那次。
2. **路径段根本没编码**：id 带 `/` 时整条 route 匹配不上，带 `#` 时把后面 title/poster 整段吃掉。

但只删多余解码会把空格变成 `+`（因为 `URLEncoder` 表单编码用 `+` 表示空格，而框架不认）。
所以 `Routes` 只留一个 `encode`，空格编成 `%20`，查询值与路径段共用；`decode` 整个删掉。
`NavArgs` 的四个 `from(entry)` 改成 `fromArguments(Bundle?)`，读取逻辑少了 entry 这层包装，
真机用例可以直接喂 `matchingArgs`；`resume`/`ep` 负数归零。

真机实测还发现 `NavDestination.matchDeepLink(NavDeepLinkRequest)` 对 scheme-less 路由返回 null，
必须用 String 重载（`NavController.navigate(route: String)` 用的正是它）。

验证：127 个 JVM 用例通过（`RoutesTest` 14 条），21 个真机用例通过（新增 7 条：`+`/`%`/空格/`&`/`#`/
emoji 标题、含 `/` 的 movieId 仍能匹配、`resume`/`ep` 类型与负数归零、直接核对框架填进 Bundle 的值），
`verifyArchitecture` 通过。

## B35 · B25：编排动画窗口内按 BACK 被静默丢弃

`exitPlayback()` 第一行 `if (morphBusy || playTarget == null) return`，而 `BackHandler` 是
「播放中先退出播放，否则退页面」。起播窗口约 740ms、退出窗口约 660ms，这期间按 BACK 会走
`exitPlayback()` 然后立刻 return —— 按键被吃掉、界面毫无反应。同一函数还被播放器控制条的返回
按钮复用。改成记下意图（`backPending`），在 `morphBusy` 落回 false 的那一帧补执行。

这同时补上了 `exitPlayback` 注释里写下却从未被保证的不变量：动画期间不许 pop，
否则共享转场起止 bounds 对不上。

**范围说明**：这是唯一能证实的吞键路径。B25 原始的「人物页 → 详情页 → BACK 无反应」仍无法归因
（代码里不存在第二处能吞 BACK 的注册者，NavController 回调恒 enabled），不假装已复现。

## B36 · 外壳冒烟的两条环境假设

B27 那版冒烟隐含「屏幕是亮的」与「启动即外壳」。真机跑起来两条都不成立：屏幕熄灭时无障碍树整棵
为空，`Until.hasObject` 永远等不到；应用会恢复上次所在的页面，停在直播播放页时同样报「外壳没出现」。

`@Before` 改成先 `wakeUp()`，再给外壳一点时间，没出来就一路 BACK 退回外壳，退不回去才算失败。
唤醒后用固定短等待而不是 `waitForIdle`（首页常驻无限动画）。

## B37 · A-3 第六步：搜索页拆成 11 个文件

`SearchScreen.kt` 1806 → 512 行，只留页面本体（十几个状态、三处 `LaunchedEffect`、
`executeSearch`/`switchMode`、`when` 分支、Key 弹窗）。其余拆成 `SearchInputBar`、
`SearchSourceSelector`、`SearchFilterBar`、`SearchFilterRules`、`SearchSessionState`、
`SearchPlaceholderStates`、`SearchSkeletonGrid`、`RecentSearches`、`TmdbSearchResults`、
`SourceSearchResults`。

刻意没做：状态与副作用全留页面（搬走要引入 ViewModel 层）；三个「居中提示」不合并（字号、底色、
按钮数量都不同）；TMDB 结果卡与采集源结果卡不合并（A-2 已有定案）。

顺带清掉拆分后才暴露的死代码：三个没用的 import、失效的 `TmdbPerson` import、不再使用的
`isLight`，以及早已没有调用点的 `ServiceWarningBanner`。

## B38 · A-3 第七步：TMDB 仓库拆成 12 个文件

`TmdbRepository.kt` 1737 → 203 行，只剩门面（init / hasBuiltInKey / isServiceAvailable /
onApiKeyChanged + 26 个委托 + 嵌套结果类型），9 个 UI 文件 35 处调用点一行未改。拆出
`TmdbTransport`、`TmdbRegionParams`、`TmdbMetaIndex`、`TmdbListFeed`、`TmdbHomeRows`、
`TmdbBrowse`、`TmdbSearch`、`TmdbPeople`、`TmdbDetailMeta`、`TmdbDetailExtras`、`TmdbLogos`。

刻意没做：不新建 interface/DI/事件总线；四份 `TmdbSearchItem → TmdbMeta` 映射不合并
（必需字段各不相同，合并会改行为）。

拆分中发现、只记录未修的五个问题进了任务池（`trending` 缓存不含 `limit`、全失败时丢旧缓存、
`rowCache` 无淘汰、`searchPeople` 缺 `"Production"` 分支、`TmdbCache` 磁盘键不含语言）。

## B39 · A-5：浅色分组页底色与浅底字色收敛

A-5 剩下的 `0xFFF2F2F7` / `0xFF1F2328` 逐处看过用途后只并同语义的三组：新增
`LightGroupedPageBackground`（设置页与观影列表的整页灰底）、人物页白底圆钮的图标改用
`PosterInk.Primary`、首页三处分区标题改用 `PosterInk.Primary`/`PrimaryDark`。

刻意不并：搜索框的控件填充（同数值但压在内容上）、`PosterPlaceholder` 的骨架渐变顶色
（2026-11-08 定案的骨架色板）。因此 `0xFFF2F2F7` 不进 R16 —— 骨架色板用的就是同一数值，进规则
只会误报。

## 本轮收敛状态（B16–B39）

A-3 的四处拆分（详情页、播放器、主页容器、搜索页、TMDB 仓库）全部落地：详情页 2836 → 2595 行、
播放器拆出直播守卫、主页壳 2439 → 1496 行、搜索页 1806 → 512 行、TMDB 仓库 1737 → 203 行。
每一处都把「可判定的规则」抽成纯函数并配 JVM 用例（`DetailEnrichment` 14 条、
`DetailPlaybackRules` 9 条、`LiveRouteGuard` 11 条、`TmdbSubscriptionParse` 10 条），
剩下没抽的都是副作用或产品口径，抽出来只会变成新层。

测试网从 8 个仪器化用例扩到 21 个、JVM 用例从 76 条扩到 127 条；这张网当场挣回了自己：
`RouteDecodingInstrumentedTest` 推翻了「查询值里 `+` 会被还原成空格」这个错误前提（B34/B39），
外壳冒烟暴露了 `ServiceWarningBanner` 这类死代码与三条环境假设（B36）。

再往下每一项都需要工程之外的信息或验收：

| 剩余项 | 卡在哪 |
| :--- | :--- |
| TMDB 双线路切换 | 需要人为把主线路打挂才能观测冷却与切换，本轮未做 |
| A-3 余项 | 详情页里起播/退出的动画编排仍留在页面（是副作用不是规则，抽出来要新层）；本轮到此为止 |
| D-2 | 缓存生命周期合并：要先证明各套键与失效条件同义，否则会改坏离线首帧。B38 又发现 `rowCache` 无淘汰与 `TmdbCache` 磁盘键不含语言 |
| D-6 | 同 ID 不同站点这一路仍未单独验 |
| D-7 / D-10 | 需要真实订阅样本或产品口径（示例流回退、集数推断） |
| D-9 | 是否移除已无注入点的 Hilt/KSP，属于技术栈决定 |
| T-2 | CI 工作流已声明，本轮不推送，远程尚未运行 |
| T-3 | Gradle 文本规则只能发现特定写法；出现误报或要约束依赖图时再上 AST / Lint |
| B38 新发现 | `trending` 缓存不含 `limit`、全失败时丢旧缓存、`rowCache` 无淘汰、`searchPeople` 角色映射不一致、`TmdbCache` 磁盘键不含语言 —— 都只记录未改，见 TASKS.md |

已在本轮关闭：A-1（B34）、A-5（B39）、D-1 清订阅路径（真机走完并原样恢复）、D-4（评估后不做）、
D-8（B27）、D-12（B29）、T-1（B27 + B34 + B36）。

## 提交索引（B1–B40，时间正序）

41 个提交都在 `worktree-arch-governance` 上，基于 `6892f98`；相对基线的 `git diff --stat` 为
134 个文件、+9759 / −6735。**已快进合入 `main` 并推送到 origin（`6892f98..3d067e2`）。**

| 批次 | 提交 | 内容 |
| :--- | :--- | :--- |
| B1 | `6edefec` | 删遗留 View 体系（4 Fragment + 5 layout + `nav_graph.xml` + 底栏 menu/selector/4 个 `ic_nav_*`），架构规则接入 `preBuild` |
| B2 | `9a7e30e` | 路由模板、路径构造与类型化参数收敛到 `ui/navigation` |
| B3 | `f684e02` | 删两个零调用方的分类页与失效的 `CategoryVariant` 开关 |
| B4 | `9329c7a` | 统一时间契约（`core/format`）并建立 JVM 回归基线 |
| B5 | `03587f5` | 解除数据层对界面的反向依赖（R12） |
| B6 | `05d1119` | 解开共享设置与 TMDB 仓库的循环依赖 |
| B7 | `d80940a` | 偏好状态收敛为单一来源 |
| B8 | `962b04d` | 站点可搜索判据收敛到 `TvBoxSite.canSearch` |
| B9 | `2f45812` | 片名归一移出 TMDB 包 → `core/text/TitleNormalizer` |
| B10 | `6f5c4a5` | 删 `DeviceProfileProvider` 与缓存反向查询 |
| B11 | `201bce6` | 找源编排移出 TMDB 元数据包 → `data/source` |
| B12 | `d357035` | 固定刮削接受阈值与类型推断行为 |
| B13 | `10f4a9b` | 删无人读取的订阅解析规则模型 |
| B14 | `1321942` | 海报字色与动态字色类型归一（`PosterInk`） |
| B15 | `4fcc78e` | 固定「同一作品」判定的合并规则 |
| B16 | `b1f35f9` | 清零编译器告警，删无读取的参数与死代码 |
| B17 | `d2010be` | 锁定采集源详情转播放线路的现行规则 |
| B18 | `8d56e54` | 打开 `allWarningsAsErrors` |
| B19 | `7c0125d` | 锁定直播源 txt / m3u 解析的现行规则 |
| B20 | `8ede078` | 海报底板与次要中性灰各收一个语义令牌（`SemanticColors`） |
| B21 | `d2017c9` | 新增 R16：已收敛的色值不许在别处重写 |
| B22 | `f23f749` | 记录本轮收敛状态与剩余项的卡点 |
| B23 | `3614db5` | D-11：续集不再并进正传 |
| B24 | `d5dd05e` | 采集源改用浏览器 UA |
| B25 | `74f41d7` | 补上 TMDB 凭据后的真机验收 |
| B26 | `250d9ae` | A-6 定案：启动主题保持跟随系统 |
| B27 | `a9c355d` | 真机仪器化测试网落地；修 D-8 的宽松 `SimpleDateFormat` |
| B28 | `3c98ac1` | 详情页合并口径搬到 `data/source/DetailEnrichment`，补 14 条单测 |
| B29 | `93fa514` | D-12：TMDB 数据来源按地区显示，默认跟随系统 |
| B30 | `48e03c5` | 详情页首屏表现编排搬进 `DetailHeroChoreography` |
| B31 | `423b87c` | 播放接力与续播定位出 Composable，修偏好写回竞态 |
| B32 | `bd2d6ae` | 直播切线与守护判定出 Composable（`LiveRouteGuard`） |
| B33 | `b6126c9` | 设置整页搬出主页壳 → `ui/settings/SettingsScreen.kt` |
| T-1 | `15d43fd` | 订阅解析抽成可测入口 `parseSubscriptionContent`，补 10 + 6 条用例 |
| B34 | `178d904` | A-1：路由查询值被二次解码、路径段不编码 |
| B35 | `92157ce` | B25 可证明路径：编排动画窗口内按 BACK 被静默丢弃 |
| B36 | `ca52af4` | 外壳冒烟先唤醒屏幕、退回到外壳再断言 |
| B37 | `0f90108` | A-3 第六步：搜索页拆成 11 个文件（1806 → 512 行） |
| B38 | `687dce4` | A-3 第七步：TMDB 仓库拆成 12 个文件（1737 → 203 行） |
| B39 | `1a36bf4` | A-5：浅色分组页底色与浅底字色收敛成令牌 |
| B40 | `2dec668` | 补齐 B32–B39 记账，A-1 / A-3 / A-5 / D-1 / T-1 结项 |
| B41 | `1572252` | 偏好初值只读一次，消除 B31 遗留的回填竞态（127 例由 1 红转全绿） |
| B42 | `53f3cf9` | 移除已无注入点的 Hilt/KSP；D-9 结项 |
| B43 | `e6d9406` | 删除零调用的 `StandardPosterCard`（净 −275 行） |
| B44 | `b92df99` | 新增 R17：禁止重新引入依赖注入框架，含正反例验证 |
| B45 | `2f6bfdc` | TMDB 人物身份映射三份并一份，补回搜索页漏掉的「制片」（D-16） |
| B46 | `f233ee0` | 行缓存补上过期清理与 96 行上限，注释与实现对齐（D-14） |
| B47 | `1fd4d7d` | 列表项 → 卡片模型的映射收成一份（原抄四份），补 7 条用例 |
| B48 | `bddc36c` | 详情页四个缓存并入有界内存缓存，泛型化后消掉四份过期判断（D-18） |
| B49 | `66ebe30` | 人物年表与热门人物两份缓存并入有界实现；姓名索引保留并写明理由（D-18 收尾） |
| B50 | `c34983f` | 类型表与轮播缓存并入同一实现（轮播三分支合并），顺带修 D-13 的裁剪入缓存；新增 R18 闸门 |
| B51 | `5326616` | ADR 0008：有过期语义的内存缓存走统一实现，同步架构文档的包内分工 |
| B52 | `a438931` | 条目唯一键 `mediaType:tmdbId` 收成 `TmdbMeta.key`，26 处内联全部替换，新增 R19 |
| B53 | `f2d665a` | 删除四段「注释承诺了、代码已经不这样做」的残留（净 −28 行） |
| B54 | `2f2d5f8` | TMDB 类型中文名三份映射并一份，删除 `TmdbGenreNames`；修掉「纪录 / 纪录片」的静默失配（D-21） |
| B55 | `a14c296` | 手写的按压缩放 14 处收成 `rememberPressScale`，新增 R20 闸门（净 −37 行） |
| B56 | `fce069d` | 播放器数据源两份完全相同的配置收成一份，新增 R21 |
| B57 | `343dae8` | 设置类分组卡的外观收成 `SectionCard`（7 处 → 1 处定义） |
| B58 | `fed6ec1` | TMDB Key 弹窗三处装配收成 `TmdbKeyDialogs`，删掉纯转发的 `hasBuiltInKey`；新增 R22 |
| B59 | `4149367` | 17sp Bold 的标题 11 处收成 `AppTypography.title()`，新增 R23；D-13 的第二半核完定为「不改」 |
| B60 | `222b44a` | toast 浮层的 9 个动画参数两份逐字相同，收成 `ToastHost`；观影列表那份手感不同，记为 D-27 |
| B61 | `fdab54b` | 设置页与观影列表的沉浸式顶栏逐字相同，收成 `GlassTopBar`，连带收掉页面底色与状态栏留白两段判断 |
| B62 | `8f87813` | 把 B61 建好的 `statusBarTopPadding()` 剩下的 3 处手写迁移完，兑现「建抽象必须迁完调用方」 |

### 记账订正

- A-3 行曾写「`MovieDetailScreen` 2830 → 1497 行」，把 `AnimatedMainScreen` 的数字抄了过去：
  实际 **2836 → 2595 行**，主页壳 **2439 → 1496 行**。
- A-5 的完成批次应为 **B39**，不是 B34。
- `res/drawable-nodpi/poster_placeholder_a.webp` / `_b.webp` 在 B1 被删，但 8.25 记着用户
  明确要求保留。影响为零（`PosterPlaceholder` 用渐变骨架，从不引用这两张图）。这是本轮
  唯一一处与既有用户指示不一致的删除，已在交接文档 13.7 记录；**用户 2026-11-29 指示忽略，
  不再追问、不再排期**。

---

## B41 · 偏好回填竞态

B31 引入 `writeSeq` 想解决「setter 改了内存、收集协程把旧快照回填」的竞态，但序号在
`collect` 体内读取：若 DataStore 的收集被推迟到两次本地写入之后才执行，取到的已是最新号，
`writeSeq.get() != seqAtEmit` 恒为 false，判定失效，旧快照照常回填。全量跑单测时可稳定复现
——基线实测 127 例中 1 例失败（`PlaybackSettingsTest:60` 期望 `true` 读到 `false`），
此前一直被当作「偶发」。

`PlaybackSettings` 是 `playback_prefs` 的唯一写入方，运行期不会有第二方改动磁盘，所以初值
只读一次就够：`ds.data.first()` 加一个 `@Volatile Boolean` 判断「读取期间是否已有本地写入」。
`AtomicLong` 与四处 `incrementAndGet` 一并删除。持久化的键、默认值、落盘时机未改动。

验证：`verifyArchitecture` 通过；127 个 JVM 用例全绿（修复前 1 例失败）。未装机。

## B42 · 移除无注入点的 Hilt/KSP

删除唯一的注入点之后，`@HiltAndroidApp`（1 处）与 `@AndroidEntryPoint`（1 处）不再注入任何
成员，而 `@Inject` / `@HiltViewModel` / `@Module` / `@Provides` 全仓为 0 —— Hilt 与 KSP 只剩
构建开销（D-9）。

删除面：根 `build.gradle.kts` 与 `:app` 的两个插件条目、`hilt-android` / `hilt-compiler` 两个
依赖、`libs.versions.toml` 的版本与插件定义、`MobileBoxApp` 与 `MainActivity` 的注解和 import、
`proguard-rules.pro` 注释里的 Hilt。进程级服务本来就是 `object` + 显式 `init`，没有容器需要替换。

验证：`verifyArchitecture` 通过；127 个 JVM 用例全绿；`:app:assembleDebug` 通过，APK
24.4 → 24.3 MB，任务列表里已无 `kspDebugKotlin` / `hiltJavaCompileDebug`。
**Release 构建与真机启动未验**。

## 待确认

- **真机装机被签名阻塞**：手机上既有的 `com.damon.mobilebox` 由原机器的 debug keystore 签名，
  本机新生成的 keystore 与之不匹配（`INSTALL_FAILED_UPDATE_INCOMPATIBLE`）。卸载重装会丢掉
  订阅 / 观看历史 / 追剧数据，未擅自执行。在此之前所有 UI 类改动只能到「构建闸门」为止。
- **海报卡存在 7 套平行实现**：`ui/components/StandardPosterCard.kt` 的 `StandardPosterCard`
  全仓零调用（文档仍称其为「全局唯一海报卡片」），首页、分类、两个搜索页、人物页各自持有
  私有实现；`SourceCategoryScreen.kt` 的注释明写「尺寸 / 圆角 / 标题字号与首页 `PosterTile`
  逐项对齐」——手工同步。归一属于转场敏感改动，需真机验证后才能动。

## B43 · 删除零调用的 StandardPosterCard

`ui/components/StandardPosterCard.kt` 里的 `StandardPosterCard`（带完整 3D 视差、共享元素
转场收敛、评分角标与流光的海报卡）**全仓零调用**：首页用 `TmdbHomeContent.PosterTile`、
分类页用 `SourceCategoryScreen.SourcePoster`、两个搜索页各有 `SearchPosterTile` /
`TmdbSearchPosterTile`、人物页用 `PosterCollage`。各页的私有实现已经把它的 3D 逻辑复制走，
原版成为孤儿，而交接文档仍称它是「全局唯一海报卡片」。

删除 230 行函数体与随之失效的 20 余行 import。同文件的 `SharedPosterTransition`——共享元素
key 的持有者、`AppNavigation` 在 detail 路由写入它——保留，文件改名为
`SharedPosterTransition.kt` 与内容一致。整套 3D/转场约定（HANDOVER 5.2）不受影响：它描述
的是各页实际卡片与 `SharedPosterTransition` 的配合，与这张无人调用的卡片无关。

验证：`verifyArchitecture` 通过；127 个 JVM 用例全绿；`:app:assembleDebug` 通过。
未装机——本批不动 UI 行为（删的是零调用函数）。

## B44 · R17：依赖注入回归闸门

B42 删掉了 Hilt/KSP，但删除本身不留痕迹：任何人想「顺手加个 `@Inject`」，只要同时把依赖
加回构建脚本就能通过编译，已有的 12 条规则一条也不会响。把已消除的混乱变成机器可执行的
约束，是这一轮治理区别于一次性清理的地方。

R17 匹配 Kotlin 中的 `import dagger.*`，以及 `@HiltAndroidApp` / `@AndroidEntryPoint` /
`@HiltViewModel` / `@Module` / `@Provides` 五个注解。

按 RULES.md 对新增规则的硬要求做三步验证：

1. 现状通过——13 条规则全绿，没有现存违规；
2. 埋入反例 `TempInjectProbe.kt`（`import dagger.hilt.android.HiltAndroidApp` 加
   `@HiltAndroidApp`）→ 在 `:3` 与 `:5` 两处报 R17，构建在 `preBuild` 阶段中断（exit 1）；
3. 移除反例 → 恢复绿。

## B45 · TMDB 人物身份映射收成一份

`known_for_department` → 中文标签的 `when` 全仓抄了三份：`TmdbPeople.popularPeople` 一处、
`TmdbPeople.fetchPeoplePage` 一处、`TmdbSearch.searchPeople` 一处。三份的前四个分支字面一致，
差别只在 `else`：热门人物页给「演员」、搜索页给「影人」。

三份里**有一份是错的**：`searchPeople` 漏了 `"Production"` 分支。同一个制片人在热门人物页显示
「制片」，在搜索页却落到「影人」。这不是文案口径不一致，是抄写时漏了一行——B38 把它记成
D-16，备注里写着「要先确认文案口径」，其实唯一需要决定的是默认值，缺分支本身无需确认。

做法是抽出 `TmdbPersonRole.kt` 里的 `tmdbDepartmentLabel(department, fallback)`，三个调用点各
变成一行。**默认值不合并进函数**：两处语境不同（热门人物榜的结果绝大多数是演员；搜索结果是
任意身份，用中性的「影人」更合适），强行统一成一份默认值属于「为形式一致而合并语义不同的
概念」，正是本轮治理明令禁止的。

净变化：新增 1 个文件 20 行（含注释）、3 处 `when` 换成 3 行、1 个 import 删除。行为变化只有
一处：搜索页的 `Production` 从「影人」变「制片」。

`TmdbPersonRoleTest` 5 条：四种身份各归各位；`Production` 在两个 fallback 下都返回「制片」
（D-16 的回归点）；null／未知值／空串／纯空白走 fallback；前后空白被裁掉；**大小写敏感**
——TMDB 返回的是首字母大写的枚举，故意不做归一，否则将来新增枚举会把未知值悄悄归到某个旧
标签上。

验证：`verifyArchitecture` 14 条规则通过；132 个 JVM 用例全绿（B44 的 127 + 本批 5）。
未装机——纯映射逻辑，JVM 可覆盖，且本机装机仍被既有包的签名不匹配挡着（见待确认项）。

## B46 · 行缓存补上过期清理与上限

`TmdbListFeed.rowCache` 是个裸 `ConcurrentHashMap<String, RowEntry>`，类注释写着「首页四行
最多四个 key，不需要淘汰策略」。前半句早早作废了：`discover`／`discoverFiltered` 也走 `list()`，
而 key 是「路径 + limit + 排序后的全部 query」。把三个调用族的取值域乘开：

| 调用族 | 取值域 | key 上界 |
| :--- | :--- | ---: |
| `discoverFiltered`（搜索页筛选） | 2 类型 × 12 个类型选项 × 8 个年份选项 | 192 |
| `discover`（分类页） | 2 类型 × 11 个类型 × 2 档票数门槛 × 9 个地区 | 396 |
| 首页各行（含放宽门槛的二次请求） | 16 个调用点 × 9 个地区 | ≤ 144 |

合计七百多个 key，每个值是一行 14~18 张海报卡、每张带中文简介，量级十几 MB。真正的问题是
**TTL 只管「不返回」，不管清理**：全文件没有一处 `remove`，条目只会在新请求撞上同一个 key 时
被覆盖，所以这些内存一直留到进程结束，且随用户翻过多少种筛选单调增长。

做法：把缓存抽成 `TmdbRowCache`（一个使用点，但边界语义独立：新鲜度、上限、失败兜底口径），
清理挪到 `put`（那里本来就要为新值取一次时间），上限用 `accessOrder` 的 `LinkedHashMap`
按最久未用淘汰。

上限 96 的依据不是手感：搜索页筛选是 11 个类型 × 8 个年份 = 88 种组合，加首页四行与常用分类行，
一次会话里会被来回切换的不会超过这个数。再大只是让内存跟着涨；再小就会让用户来回切筛选时
反复走网络，而前者正是缓存要解决的问题。

时钟是构造参数而不是直接调 `SystemClock`：后者在 JVM 单测里是抛 "not mocked" 的桩，不注入就
没法给过期与淘汰写用例（B27 在时间解析上踩过同一个坑）。

**一处反直觉的实现细节**：`get()` 判到过期时**不删**。第一版写成「过期即 remove」，
`TmdbRowCacheTest.lastKnownSurvivesExpiry` 立刻红了——调用方的顺序是「`get` 判新鲜 → 走网络
→ 失败 → `getLastKnown` 兜底」，`get` 顺手删掉就切断了兜底，「失败时返回上一次的缓存」这条
既有承诺随之失效。测试比注释先发现这个冲突，这是把缓存抽出来可测的直接收益。

`TmdbRowCacheTest` 5 条：新鲜命中；TTL 左闭右开（差 1 ms 仍新鲜、到点即失效）；过期值仍可
从 `getLastKnown` 取到；上限按最久未用淘汰（读过的不先淘汰）；`put` 时清掉过期条目（D-14 的
原症状：过期项不得靠「撞上同一个 key」才被替换）。

验证：`verifyArchitecture` 14 条规则通过；137 个 JVM 用例全绿（B45 的 132 + 本批 5）；
`:app:assembleDebug` 通过。未装机——缓存策略不改任何可见输出，且装机仍被签名不匹配挡着。

## B47 · 列表项到卡片模型的映射收成一份

`TmdbSearchItem → TmdbMeta` 的构造原本逐字段抄了四份：`TmdbListFeed.list`、
`TmdbListFeed.listPaged`、`TmdbHomeRows.trending`，以及 `TmdbSearch.searchCatalog` 里的
`mapSearchItems`。四份的字段赋值完全一致，差异只有两处：`mediaType` 的兜底写法
（`discover` 的响应不带 `media_type`，要用调用方给的类型；`trending` 的响应一定带，
所以那边写成了 `?: "movie"` 这条永不触发的死分支），以及各自的过滤门槛。

抽成 `TmdbMetaMapping.kt` 里的 `TmdbSearchItem.toTmdbMeta(fallbackMediaType)`，四处各剩一行。
主源码净 −63 行。

**判空与过滤没有一起并进来**，三种调用族本来就要不同的门槛：横滑要求有竖版海报、
搜索页要求标题非空、trending 要求有 `backdrop` 且概览优先级不同。并进来只会得到一个参数
越来越多的函数——这正是 B45 反对的那类「为形式统一而合并语义不同的概念」。

同一形状的漏抄在本仓已经出过一次：D-16 三份人物身份映射里有一份少了 `Production`，
同一个人在热门页显示「制片」、在搜索页显示「影人」。四处构造比三处更容易漏，
所以这一批的价值不在于省下的 63 行，而在于「加字段只需改一处」。

`TmdbMetaMappingTest` 7 条：逐字段复制；`media_type` 缺失时用调用方类型、自带时优先自带的；
标题的四级兜底（`title` → `name` → `original_title` → `original_name`）；剧集的
`first_air_date` 同样进 `year`/`releaseDate`；`genre_ids` 翻成中文并丢弃未知 id；
缺字段时落到空串而不是 null 或占位符（UI 靠这一点判断「没有海报」）。

验证：`verifyArchitecture` 14 条规则通过；144 个 JVM 用例全绿（B46 的 137 + 本批 7）；
`:app:assembleDebug` 通过。未装机——映射是纯函数，且装机仍被签名不匹配挡着。

## B48 · 详情页四个缓存并入有界实现

B46 把首页行缓存改成有界实现时，「详情页三个附加块」还留着同样的形状：`relatedCache`、
`videoCache`、`episodeCache`、`seasonBriefCache` 各自是一个裸 `ConcurrentHashMap` 加一段
内联的 TTL 判断，写过一次就再没清理。这四处的 key 都含 tmdbId —— **看过的片越多，条目越多**，
比首页行那种「参数组合」更容易在真实使用中涨起来。

于是把 B46 的 `TmdbRowCache` 泛型化改名 `TmdbMemoryCache<T>`，四处改用：
`get` / `put` 取代「先查 map 再比时间戳」的样板，四个 `Entry` 私有类和四处
`SystemClock.elapsedRealtime()` 判断随之删除。上限取 64：一次会话不会认真看完 64 部片的详情与分集，
超出的按最久未用淘汰，代价是下次进那个详情页多打一次请求。

这不是「为形式统一而抽象」——B46 时它只有首页行一个使用点，我刻意没有泛型化（当时在文档里
写了理由）。现在有五个使用点，Deletion Test 通过：抽掉这层，四处各自的 Entry 类与时间戳判断
都会回来，且「忘了清理」这个 bug 又会各写一遍。

`TmdbMemoryCacheTest` 从 5 条扩到 6 条：新增「同 key 重复写入只留一条并刷新时间戳」
（首页下拉刷新走的正是这条路——若它变成累积，上限会被同一个 key 白白吃掉）；
其余用例改用 `String` 作值类型，因为这个类被五种不同值类型共用，用例不该假装它只装 `List<TmdbMeta>`。

验证：`verifyArchitecture` 14 条规则通过；145 个 JVM 用例全绿；`:app:assembleDebug` 通过。
未装机——缓存策略不改任何可见输出，且装机仍被签名不匹配挡着。

**本轮不做**：`TmdbPeople` 的 `personCache`（key 是演员 id/姓名）与 `personNameIndex`
（姓名 → id）是同一形状的遗留，但前者的值带 60 条作品年表、体积与失效语义都和这里不同，
留给下一批单独处理，不塞进这一批求「一次改完」。

## B49 · 人物缓存收尾（人口普查式清理的最后两处）

接 B48。`TmdbPeople` 里还剩两份同一形状的缓存：

- `personCache`：key 是 `id:123` 或 `name:张三`，值是带 60 部作品的年表。TTL 6 小时，无上限，
  同样从不清理 —— **看过多少位演员就有多少条**，而且每条比首页行的一整行还重。
  改用 `TmdbMemoryCache`，上限 32：按「一次会话认真翻过的人数」取，刻意不与其它缓存对齐，
  因为值的大小差一个数量级，对齐只会让一边不合适。
- `popularPeopleByRegion`：key 是地区（域只有九个），值是一整份热门人物。同样并入，上限 16，
  留一倍余量放「切换地区前的旧快照」。

`peekPerson` 原先直接读 map、不看 TTL，改用 `getLastKnown` 后语义不变，并把这条意图写进注释：
时间轴页直达时宁可先画一份稍旧的头像墙，也不要白屏等一次网络。

**`personNameIndex` 明确保留原样**。它是「姓名 → personId」的映射，值只有 20 字节、没有过期
一说（TMDB 的 personId 不会变）。给它加 TTL 会让搜过的名字再搜一次，加上限会在老片重看时
白白多打一次搜索——两头都是负收益。「同一形状就一起改」在这里是错的判断，所以把它写进注释，
免得下一轮治理又把它当成漏网的第四处。

本批**没有新增用例**：`TmdbPeople` 的取数全程依赖 `TmdbTransport`，在 JVM 上跑不起来；
而这里真正会出错的是缓存接线，那部分已被 `TmdbMemoryCacheTest` 的 6 条覆盖。
比起补一条需要上真机才有意义的测试，把「为什么不改」写进源码更值。

验证：`verifyArchitecture` 14 条规则通过；145 个 JVM 用例全绿；`:app:assembleDebug` 通过。
未装机——缓存策略不改可见输出。

## B50 · 缓存收敛收官 + R18 闸门

B45–B49 收掉的六份缓存之后，`data/tmdb` 里还剩两处内联新鲜度判断，它们形状不同，
所以留到最后一起做：

**类型表**（`TmdbBrowse.genreCache`）：key 是 mediaType，域只有两个，注释写着「不需要淘汰」。
话是对的，但「不需要淘汰」不等于「不需要清理」——过期条目照样会一直躺着。并入
`TmdbMemoryCache`，上限 4，失败时用 `getLastKnown` 兜底（与原来行为一致）。

**轮播**（`TmdbHomeRows.trending`）：这里原本是三个 `@Volatile` 字段拼成的一份单槽缓存
（时间戳 + 地区 + 列表）。它只能记住一个地区，切地区就把上一份扔掉，而且三个字段的读写
分散在函数各处，读起来得自己脑内拼装。改成按地区索引的缓存后三个字段一起消失，
`force` 与「空结果不入缓存」的语义原样保留。

顺带修掉 D-13 的另一半：**缓存里存的是 `take(limit)` 之后的结果**。换一个 `limit` 再取，
就只能拿到上一次裁剩的那几条——`TmdbRepository.trending(limit)` 是个公开参数，今天是首页
唯一一处传 8，明天有人传 18 就会踩到。现在缓存全量候选，裁剪留在出口。

D-13 还剩「请求全失败时返回空表、而 `list()` 返回上一次缓存」这半没改：那是首屏观感问题，
断网与冷启动两种情形都得在真机上看着定，登记在 TASKS 里等装机。

### R18：把这类缓存封死

六份缓存每一份单看都合理，问题在于「再长一份」的成本几乎为零。R18 只认一个指纹：
`data/tmdb` 下内联的 `SystemClock.elapsedRealtime() - x < …`。它恰好是「判新鲜」的形状，
而冷却（`TmdbTransport`）与 DNS 熔断恢复（`TmdbDns`）用的是 `>=` / `>` 比较未来时刻，
天然不在管辖内——这两处也确实不该进缓存类。

按 RULES.md 对新增规则的硬要求验证：现状 15 条规则全绿；埋入反例 `TempCacheProbe.kt`
（同一文件里同时写 `<` 与 `>` 两个比较）→ 只在 `<` 那一行报 R18，`>` 那行不报，
构建以 exit 1 中断；删除反例 → 恢复绿。这条规则**同时验证了「会拦」和「不误伤」**，
比只验证前者更值得。

验证：`verifyArchitecture` 15 条规则通过；145 个 JVM 用例全绿；`:app:assembleDebug` 通过。
未装机——缓存策略不改可见输出。

## B51 · ADR 0008 与架构文档同步

B46–B50 做的不是五次独立的清理，而是同一个决策被执行了五遍：**有过期语义的进程内缓存
走统一实现**。这类决策如果只散在 PROGRESS 的五个批次段落里，下一个接手的人读到的会是
「有人改过八个缓存」，而不是「为什么缓存要这样写、什么该进什么不该进」。

所以补 ADR 0008，写清楚四件事：为什么「不需要淘汰」这句注释在 key 随使用增长时不成立；
TTL 只判不删与不设上限是两种不同的问题；`get` 过期为何不删（兜底路径）；
以及两个**刻意不纳入**的例外（`personNameIndex`、`logoCache`）和理由。
ADR 里也写明 `data/watch` 的 `detailMemoryCache` 是同一形状但未纳入——留白比假装覆盖完整更有用。

`ARCHITECTURE.md` 的「包内分工」补上 B47/B48 新增的两个文件：
`TmdbMetaMapping`（列表项 → 卡片模型的唯一构造点）与 `TmdbMemoryCache`（缓存生命周期）。
这一行是接手的人查「东西该放哪个文件」的第一站，新增文件不写进去，下一轮就会有人再抄一份。

本批不动代码：`verifyArchitecture`、JVM 用例与打包状态与 B50 相同。

## B52 · 条目唯一键收成一份

「一部 TMDB 条目的唯一标识」是 `mediaType:tmdbId`。这个字符串原先手写在 26 处：data 层的
列表去重与缓存索引，UI 层的 `LazyColumn` item key、共享元素转场 seed、首页快照的
`associateBy` 键。各处看起来都无害，但它们其实共享一个约定——改一处分隔符，其余二十五处
不会跟着变，症状是「缓存命中率莫名下降」或「列表滚动位置错乱」，都是很难归因的问题。

收成 `TmdbMeta` 上的两份定义：实例属性 `key`（手里有条目时用）与伴生函数
`keyOf(mediaType, tmdbId)`（只有路由参数、或条目是 `TmdbPersonWork` / `TmdbRelatedWork`
这类非 `TmdbMeta` 类型时用）。`TmdbMetaIndex.indexKey` 随之删除，内部改用同一份定义。

**前缀没有一起合并**：`"trend:$key"`、`"topic-sub:${spec.key}:$key"` 这些前缀是为了区分
来源——同一个 tmdbId 在不同行里需要不同的转场身份。只把 `mediaType:tmdbId` 这一段固化，
前缀留给调用方，这正是「不要为形式统一而合并语义不同的概念」。

发现过程值得记一笔：我第一遍用 grep 找这个串，找到 21 处；**先把 R19 规则写出来再跑一遍，
规则报出了另外 5 处**——带数组下标的 `items[index].mediaType`，我的正则没覆盖到。
先写规则、让规则去找，比先改代码、再人工确认「应该改完了吧」更彻底。

`TmdbMetaKeyTest` 3 条：键格式本身；实例属性与静态构造必须同串（否则「按实例去重」和
「按 id 查缓存」会错位）；索引用同一份键存与取，且同一 id 的 movie / tv 不能互相覆盖。

R19 匹配全仓内联的 `"${x.mediaType}:${x.tmdbId}"`，反例验证同样覆盖两面：
探针里同时写 `bad`（内联）与 `good`（用 `meta.key`），只报前者；移除后恢复绿。

验证：`verifyArchitecture` 16 条规则通过；148 个 JVM 用例全绿（B50 的 145 + 本批 3）；
`:app:assembleDebug` 通过。未装机——键的字符串值一字未变，列表 key 与转场 seed 不可能因此改变。

## B53 · 删掉「注释承诺了、代码已经不做」的残留

用脚本按「函数名 / 属性名的全仓出现次数」扫了一遍零引用（510 个函数定义、1437 个属性定义）。
第一版脚本只数 `name(` 形式，误判了四个：`::literal` 的方法引用、`runSync {` 与
`ModernBackgroundContainer {` 的尾随 lambda 都匹配不到括号。加上 `\bname\b` 计数后误报清零。
**这说明「零引用」这类判断不能只看一种调用写法**，否则删掉的会是活代码。

真正删掉的四处，形状都一样——注释描述的是一个已经不存在的行为：

- `HapticHelper.testVibrate`：包装 `performVibration` 的「试震」入口，没有调用方；
  真正切换档位时的试震在 `setStrength` 里自己做。
- `PosterTone.prefetchPosterTone`：注释说「供列表页在卡片图片加载完成后调用」，
  但全仓没有列表页调用它。`PosterToneCache` 本身仍被 `rememberPosterTone` 读写，保留。
- `AnimatedMainScreen.LIVE_FADE_HEIGHT`：注释写「与首页、分类页取同一个 110dp」，
  直播页改由调用方决定渐隐后，这个常量再没被读过。
- `AnimatedMainScreen.NavBarGlassPanel`：注释写「当前为 false，导航栏没有托底圆角矩形；
  留着开关，以后想要托底直接翻 true」。实际上玻璃面板已经改成无条件绘制，
  `if (NavBarGlassPanel)` 不复存在——**注释里的那句「当前为 false」与屏幕上的样子相反**。

`TvBoxRepository.rawLives` 是另一种：它是对外的 `StateFlow`，零观察者，而内部的
`_rawLives` 被八处读写。删掉对外那份，内部字段去掉下划线改名 `rawLives`——
下划线前缀本来只是为了配 `asStateFlow()`。

### 明确不删的：采集源协议里没被消费的字段

同一轮扫描还报出 7 个零引用的数据字段：`TVBox` 订阅的 `wallpaper` / `quickSearch` /
`filterable`，`lives` 的 `playerType`，MacCMS 的 `pagecount` / `vod_sub` / `vod_area`。
它们由 Gson 从采集源 JSON 反射填充，**不是内部死代码，而是外部协议的映射面**：
`quickSearch` / `filterable` 是站点能力开关，`playerType` 决定播放内核，`vod_sub` 是副标题。
删掉它们不会让解析变快多少，却会让下一个接「快搜」或「筛选」的人重新翻 TVBox 源码。
这条判断写进 TASKS，免得下一轮又当成死代码扫出来。

验证：`verifyArchitecture` 16 条规则通过；148 个 JVM 用例全绿；`:app:assembleDebug` 通过。
未装机——删的都是零调用代码与未使用的公开属性，可见行为不变。

## B54 · TMDB 类型中文名收成一份

扫描「重复出现 ≥3 次的中文字面量」时撞上的：TMDB 类型 id → 中文名这张表，全仓有 **三份**。

| 位置 | 形状 | 与 `TmdbGenreZh.ID_MAP` 的关系 |
| :--- | :--- | :--- |
| `ui/search/SearchFilterRules.kt` | `RexGenreOptions`，12 条 | **不一致**：`99` 写作「纪录」 |
| `ui/main/TmdbHomeContent.kt` | `GENRE_BROWSE_LIST`，14 条 | 当时一致，是第二份副本 |
| `data/tmdb/TmdbModels.kt` | `TmdbGenreNames`，27 条 | 一字不差，第三份副本 |

三份里最危险的是第一份，因为它不只是文案：`filterTmdbResults` 拿筛选栏那份名字去比对
卡片上的 `genres`，而卡片上的 `genres` 是 `ID_MAP` 翻译出来的。比对用的是 `contains`，
「纪录片」恰好包含「纪录」，于是筛选一直能用——**纯属巧合**。换个词（或者哪天把
`ID_MAP` 的「纪录片」改成「记录片」）就静默失效，症状是「按类型筛不出东西」，
既没有报错也没有日志，很难归因。

另两份当时恰好没出问题，但它们是同一张表的副本这件事本身有代价：新增一个类型要改三处，
改漏了就是首页胶囊卡与筛选项显示两个不同的名字。

修法是给 `TmdbGenreZh` 加 `fromId(id)`（并把 `fromIds` 写成它的批量版），
三处调用点全部改成从这里取名字：

- **筛选栏**：选项表退化成「只决定有哪些类型、按什么顺序排」的 id 列表：

```kotlin
internal val RexGenreOptions: List<Pair<Int?, String>> =
    listOf(null, 28, 35, 10749, 878, 9648, 16, 18, 99, 80, 14, 53)
        .map { id -> id to (id?.let(TmdbGenreZh::fromId) ?: "不限") }
```

- **首页胶囊卡**：`GENRE_BROWSE_LIST` 同样只留 14 个 id 的**顺序**（那是参考图的排布，
  属于界面），名字现取；表里查不到的 id 直接丢掉，不显示空白胶囊。
- **人物年表**：直接删掉 `TmdbGenreNames` 这个对象——它的 `MAP` 与 `ID_MAP` 一字不差，
  唯一的 `of(ids, limit = 2)` 也就等于 `fromIds(ids).take(2)`。这是本批唯一一个被整个删除的
  抽象，也是 Deletion Test 通过得最干净的一次：删掉之后没有任何调用点需要新的间接层，
  「只显示两个标签」这个显示口径留在唯一的调用方 `TmdbPeople` 里，紧挨着它保护的布局。

`TmdbGenreNames` 的 KDoc 里有一句值得留下来的事实——`combined_credits` 只给 `genre_ids`、
movie / tv 的类型 id 是同一套编号空间——现在写在 `fromIds` 上。

**行为变化**：搜索页筛选栏的类型 chip 从「纪录」变成「纪录片」。这是修掉不一致，
不是换口径——`ID_MAP` 那份才是卡片上显示的名字，筛选栏理应跟卡片一致。

`contains` 的宽松比对保留没动：`genres` 里存的是 `fromIds` 翻译过的中文名，
精确相等在「动作冒险」这类多词类型上会漏，而收紧它属于另一个话题（要不要按 id 存类型）。
这一批只保证两边取同一份名字。

`SearchFilterRulesTest` 6 条：每个非 null 选项都能翻译出非空名、且等于 `fromId` 的结果
（防止将来往选项表里加一个 `ID_MAP` 没有的 id，界面上冒出空白项）；`99` 只认「纪录片」；
按 `99` 筛选能筛出 `genres = listOf("纪录片")` 的条目（**这条直接钉住「筛选不依赖 chip 文案」**）；
年份分档在 2020/2010 边界上不串档；两个维度都为空时原样返回、不重排；两个维度同时给定取交集。

`TmdbGenreZhTest` 5 条钉住类型表本身：`fromId` 认已知 id、未知 id 给空串；`fromIds`
保持顺序、去重、丢掉表里没有的 id；**同一类型从英文名进来（`of("Documentary")`）与从
id 进来（`fromId(99)`）必须是同一个词**——这条是「三张表并成一张」的核心断言，也只在这
一处能表达；`of` 对表外名字原样返回并裁剪空白。

**没有为此加架构规则**。想封住的是「UI 层又自己抄一份类型名」，但能写出来的正则
只能匹配「`ui/` 下出现某个 TMDB 类型中文名」，而「动作」「剧情」这些词在界面文案里
本来就会出现（空态提示、分享文本、榜单副标题），规则会常年误报。R19 那种能封住，
是因为 `mediaType:tmdbId` 这种拼串在正常代码里没有第二种合理写法；凭据不够就不立规则，
写进 D-21 让人记住就行。

验证：`verifyArchitecture` 16 条规则通过；159 个 JVM 用例全绿（B53 的 148 + 本批 11）；
`:app:assembleDebug` 通过。未装机——改动只影响筛选栏文案与三处取值来源，且装机仍被
签名不匹配挡着（待确认项记在 B41 段末）。

## B55 · 手写的按压缩放收成一份

对全仓做「8 行滑窗找重复块」时，`SourceCategoryScreen` 与 `GlassControlButton` 报出同一段
`MutableInteractionSource` + `collectIsPressedAsState` + `animateFloatAsState(spring(...))`。
顺着这条线查下去，同一个模式在 14 处、11 个文件里各写了一遍：

| 文件 | 用在哪 |
| :--- | :--- |
| `SourceCategoryScreen` | 采集源竖版海报卡 |
| `GlassControlButton` | 播放器大按钮 |
| `MovieDetailScreen` | 快捷分集按钮、分集列表项 |
| `TmdbSectionScreen` | 榜单分类瓦片 |
| `MobileVideoPlayer` | 播放器控制 chip |
| `ProfileScreen` | 空态 CTA、设置行胶囊 |
| `SearchSourceSelector` | 搜索源切换卡 |
| `SettingsScreen` | 设置页每一行 |
| `PersonTimelineScreen` | 返回按钮、时间轴卡片 |
| `RecentSearches` | 历史词 chip、chip 上的删除图标 |

收成 `ui/components/PressScale.kt` 的 `rememberPressScale(source, enabled, soft)`，14 处全部改为
两行：`val interactionSource = remember { MutableInteractionSource() }` 加
`val scale = rememberPressScale(interactionSource, ...)`。

两个参数的来历都不是猜的：

- `enabled`：禁用态不该有按压反馈。播放器控件 chip 传自己的 `enabled`，空态 CTA 传
  `onClick != null`——这两处原本就写着 `isPressed && enabled` / `&& onClick != null`。
- `soft`：整行设置项与大卡片用 `StiffnessMediumLow`，小按钮用 `StiffnessMedium`。
  这是**刻意的两档**（大块区域回弹更缓），不是不一致，所以在参数上显名，没有统一成一个值。

**与 `bouncyClickable` 不合并**，KDoc 里写了原因：那个自己接管点击（`pointerInput` +
`Animatable`），能对 20ms 的瞬时轻触也播完整段压缩回弹、并在跳转前留 85ms 让动画画出来；
这个只读组件自己的按压状态、不接管 `onClick`，用在已经有 `onClick` 的现成组件上。
两者都叫「按压反馈」，机制与适用面都不同。

### 方法论：扫「同一模式」要以模式里的固定词为键

第一遍我用 `val isPressed by interactionSource.collectIsPressedAsState()` 去 grep，找到 9 处。
改完之后编译报错，暴露了第 10 处——那处的变量叫 `itemPressed`，正则没匹配上。
于是换了个键：`MotionTokens.PressScale`（模式里唯一不变的常量），配 `animateFloatAsState`
一起搜，又找出 4 处（`backPressed` / `isCardPressed` / `chipPressed` / `closePressed`）。

**局部变量名会随写作者的习惯变，函数名会被换成别的等价写法，只有被写死的那个数值/常量不会。**
找重复实现时以它为键，比以变量名或某个具体调用为键都彻底。这条对后面几轮同样适用。

顺手修掉一处注释失真：`GlassControlButton` 的 KDoc 写「scale: 0.90」，而 `MotionTokens.PressScale`
是 0.96（B53 那类「注释描述的行为已经不存在」）。

明确不动的四处，语义不同：

- `StandardDialog` / `StandardPullToRefreshBox` 的 `scaleX`：入场与下拉进度的缩放，不是按压。
- `MovieDetailScreen.bounceScale` / `AnimatedMainScreen.iconBounceScale`：由状态触发的一次性弹跳
  （放大到 1.25 再回落），不是持续跟随按压。
- `HeroCarousel` / `ParallaxEffect` / `BingWallpaper` / `LiveStreamPreview`：视差与背景缩放。

### R20：先写规则，再用探针验证它真能拦

这条规则能写准，是因为「违规写法」只有一个形状：
`targetValue = if (…Pressed…) MotionTokens.PressScale`。一次性弹跳用的是 `1.25f`，
入场缩放用的是 `scale` 而不是 `MotionTokens.PressScale`，都不会误伤。规则只在 `ui/` 下生效，
并豁免定义文件自己（`PressScale.kt` 里就是那段 `animateFloatAsState`）。

验证方式沿用 B52 的做法：**先写规则，再造一个探针文件**，确认它能在正确的行号上报出来。

```
src/main/java/com/damon/mobilebox/ui/components/ProbePressScale.kt:5  按压反馈统一走
rememberPressScale，不手写 collectIsPressedAsState + animateFloatAsState（R20）
  →  targetValue = if (isPressed) MotionTokens.PressScale
```

删掉探针后规则恢复全绿。B52 那次是「先写规则、让规则去找漏网的 5 处」，
这次是「先写规则、用一个假违规证明它不哑」——两个方向都说明**规则的价值在于它能报出什么，
而不在于它写在文档里多好看**。

验证：`verifyArchitecture` 17 条规则通过；159 个 JVM 用例全绿；`:app:assembleDebug` 通过。
10 个改动文件 +36 / −135，加新文件 62 行，净 −37 行。未装机——缩放数值与三条弹簧曲线一字未改，
行为不可能因此改变；但按压缩放是最容易被手指察觉的交互，等签名问题解决后应顺手过一遍手感，
这一点记在 D-22。

**真机已过一遍手感（签名单据解除后装机，CPH2723）**：设置页设置行、搜索页 chip、直播页播放按钮、
播放器控制层按钮、人物页时间轴卡片逐个按过，同一屏内的控件缩放幅度与回弹一致，
没有哪一处明显快一拍或慢一拍。`soft = true` 的整行/大卡片与默认两档的差别留在手指上是「更绵」
而不是「更慢」，与 B55 迁移前的意图相符。

## B56 · 播放器数据源只有一份配置

同一轮重复块扫描的第二条命中：`LiveStreamPreview` 与 `MobileVideoPlayer` 各自构造 ExoPlayer 时，
都写了一遍 `DefaultHttpDataSource.Factory()`——移动端 UA、`setAllowCrossProtocolRedirects(true)`、
20s 连接超时、25s 读取超时，**一字不差**。

这条比 B54 更值得修，因为它坏起来的样子最难看：两处都可能因为源站改了 UA 判断或换了超时阈值
而失效，但只要漏改一处，用户看到的是「直播页背景预览能播、点进去正式播放器播不了」。
同一路视频、同一台网络，在两个地方行为不同，而这两处相隔 500 行、分属两个文件——
这种症状几乎无法从「播不了」反推到「两份 UA 不一样」。

收成 `ui/components/PlayerDataSources.kt` 的 `mobileMediaSourceFactory(context)`，两处各留三行：

```kotlin
ExoPlayer.Builder(context)
    .setMediaSourceFactory(mobileMediaSourceFactory(context))
    .build()
```

UA 与两个超时的取值**原样搬过来，没有重新选值**——当初为什么是 20s / 25s 没有留下记录，
重选就是凭空改行为。KDoc 里顺手写下了一件以前只存在于两处重复代码里、谁都没写成条文的事：
那个 `Android 14` 是**伪装值**，不代表设备真实系统版本，不要去「修正」它。

R21 封住复发，同样用探针验证（一个只写 `DefaultHttpDataSource.Factory()` 的临时文件被报出
`ProbeDataSource.kt:4`，删掉后恢复绿）。

明确不做：TMDB、采集源、WebDAV 的 OkHttp 客户端仍各自配置。D-5 在 B21 就核过它们没有两组
完全相同，R21 的措辞也把管辖范围限定在 Media3 的 HTTP 数据源。

验证：`verifyArchitecture` 18 条规则通过；159 个 JVM 用例全绿；`:app:assembleDebug` 通过
（全量 46 个任务重跑）。

**真机播放已验（装机后，CPH2723）**，两处各走了一遍，正是当初写下的确认条件：
进入直播页即在顶部卡片里由 `LiveStreamPreview` 拉出真实画面（模糊层正常盖住，无黑屏）；
点中间播放按钮挂载 `MobileVideoPlayer` 后，屏幕上出现线路提示「已切到线路 2/5 · 起播超时」，
随后播出带台标与字幕的真实画面并持续数十秒无中断。两处用的是同一个
`mobileMediaSourceFactory`，等价性由此确认——顺带也验证了「起播超时 → 自动切下一条线路」
在真机上确实会走（此前只在代码里读到过）。

## B57 · 设置类分组卡的外观收成一份

同一轮扫描的第三条：设置页里 6 个分组的 `Card` 参数四行逐字相同——

```kotlin
shape = RoundedCornerShape(16.dp),
colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
```

观影列表的 `ProfileSectionCard` 也是同一套（它是带点击的 `Card` 重载）。7 处。改一次圆角或描边
要改 7 遍，漏一处就是「这块卡片看着比旁边硬一点」——用户说不清哪里不对，只能感觉不齐。

抽成 `ui/components/SectionCard.kt`，两个重载：不带点击、带 `onClick` 与 `interactionSource`
（后者让 B55 的 `rememberPressScale` 能作用在卡片上）。外观在私有 `SectionCardImpl` 里定义一次，
两个公开重载只决定用 `Card` 的哪个重载。

**只接管外观，没有接管内边距**。设置页的内容是 `Column(padding 16.dp)`，观影胶囊是
`Row(padding 16/12)`。加一个 `contentPadding: Dp` 参数会让观影胶囊那处别扭
（它是横竖不同的内边距）——这就是「不要为形式统一而合并语义不同概念」。

### 为什么不给这条立架构规则

试过两个方向，都不成立：

- 拦「16dp + surface + 描边」这个组合，得写成跨四行的正则。格式化一改（换行位置、参数顺序）
  就漏，而且 Compose 的 `Card` 参数本来就是就地配置的常态写法。
- 拦 `outlineVariant.copy(alpha = 0.35f)` 这个描边值：它还被 TMDB Key 说明卡的 `Surface` 与
  刷新指示器用着，那两处半径与底色都不同，拦就是误报。

R19 / R20 / R21 能立住，是因为它们锚定的是**一个唯一标识符或一个唯一常量**
（`mediaType:tmdbId`、`MotionTokens.PressScale`、`DefaultHttpDataSource.Factory()`），
不是一段排版。凭据不够就不立，写进 D-24。

明确不合并的另外三处：`AnimatedMainScreen` 的 TMDB Key 说明卡（`Surface` + 12dp +
`surfaceVariant(0.45)`，那是提示块不是分组卡）、`StandardPullToRefreshBox` 的刷新指示器
（`CircleShape`）、`ProfileScreen` 顶部轮播卡（22dp + `surfaceVariant(0.5)` + 无描边）。
它们只有「描边值相同」这一个共同点。

验证：`verifyArchitecture` 18 条规则通过；159 个 JVM 用例全绿；`:app:assembleDebug` 通过。
两个文件 +10 / −44，新文件 74 行（注释占大半）。

**真机看过（装机后，CPH2723）**：设置页六个分组卡与观影列表胶囊的圆角、0.5dp 描边、
阴影全部齐平，深浅色下都没有哪一块「比旁边硬一点」。外观数值一字未改、只换了承载方式，
这正是应该看起来完全一样、只能靠眼睛确认的那类改动。

## B58 · TMDB Key 弹窗只有一处装配

把重复块扫描的条件改成「同一个窗口出现在**两个以上文件**里」之后，噪音掉到 6 条，其中 4 条是
相邻窗口重叠，真正的跨文件重复只剩两组。这一组是 `TmdbApiKeyConfigDialog(...)` 的调用块，
在主页、搜索页、设置页各写一遍。

这 12 行装配里其实是四件事：读 `PlaybackSettings.prefsFlow` 拿当前 Key、判断有没有内置 Key、
保存后写回并关窗、把「打开说明」接到本页自己的状态上。三处几乎逐字相同，只有两点不同：

- `hasBuiltInDefault`：主页与设置页写 `TmdbRepository.hasBuiltInKey()`，搜索页写
  `TmdbConfig.hasDefaultToken`。前者只是后者的转发（`fun hasBuiltInKey() = TmdbConfig.hasDefaultToken`），
  今天完全等价。**危险的不是今天的差异，而是「同一个弹窗有两个判断来源」这个结构**——
  两边各自演化，弹窗就会在一个页面说「有内置 Key，可以直接用」、在另一个页面说「请先配置」。
- 保存后是否 toast：搜索页弹一条「已保存 / 已清除」，另两处不弹。

收成 `ui/main/TmdbKeyDialogs.kt`：主页与设置页各剩一次调用，搜索页多传一个 `onSaved`。

**`hasBuiltInKey()` 整个删掉。** Deletion Test 过得干净：唯一的三个调用点里两个正好在弹窗装配里
（已迁移），第三个是设置页读取「内置 Key 是否可用」的文案，直接读 `TmdbConfig.hasDefaultToken`。
删掉之后没有任何调用点需要新的间接层——这个转发从一开始就没有增加过价值。

**toast 的差异没统一**。它是一条用户可见的行为差异，统一它属于产品决定，不是重构。
写成可选参数 `onSaved`，默认空实现，只有搜索页传。这条判断和 B54「`contains` 的宽松比对不动」、
B57「不加 `contentPadding` 参数」是同一条原则：**差异要显式化，但不要顺手抹平**。

R22 封住复发，锚定 `hasBuiltInDefault =`——定义处的参数声明是 `hasBuiltInDefault: Boolean`，
不含等号，不会误报；调用处的赋值才匹配。探针验证报出 `ProbeKeyDialog.kt:4`。

诚实记一笔：这批**行数上是净增**（+31 / −64，加新文件 52 行，净 +19）。它的收益不在行数，
在于「一处装配 + 一个删掉的转发层 + 一条防复发规则」。不是每批都能同时变小和变清楚。

验证：`verifyArchitecture` 19 条规则通过；159 个 JVM 用例全绿；`:app:assembleDebug` 通过
（全量 46 个任务重跑）。

**真机已开过弹窗（装机后，CPH2723）**：设置页「TMDB API 密钥」弹窗正常打开，
文案「留空保存则自动回退使用应用内置的默认 Key」与内置 Key 判定一致——这行文案读的就是
`TmdbConfig.hasDefaultToken`，也就是 `hasBuiltInKey()` 删掉后第三处调用点改读的那一个来源。
主页与搜索页的入口共用同一份装配，界面上一处对、三处同。

## B59 · 17sp 的标题收成一个排版 token

D-26 是 B58 扫出来的：区块标题的 `fontSize = 17.sp` + `fontWeight = FontWeight.Bold` 重复了 8 处。
实际去数是 **11 处**——D-26 漏了分类页的「切换数据源」弹窗标题、首页的「分类浏览」，
以及 TMDB 网络错误空态的主标题。而这 11 处的其余属性全不一样：

- 颜色：`scheme.onBackground`（分类页、展开页、搜索结果）、`HomeTextColors.primary`（首页三行）、
  `scheme.onSurface`（切换数据源弹窗）、`Color.White`（错误空态）
- 水平内边距：`start = 20.dp, end = 20.dp` 与 `start = 20.dp, end = 16.dp`
- 下方间距：`bottom = 12.dp` 与 `bottom = 4.dp`
- 右侧「更多」箭头：首页三行有，搜索结果没有
- `maxLines` / `overflow`：只有搜索结果与展开页设了

按 D-26 当初的判断，做成 composable 要开四个参数才装得下，那就不是一个抽象了。所以收成**排版 token**，
`ui/theme/AppTypography.kt` 的 `title()`：

```kotlin
@Composable
fun title(): TextStyle = LocalTextStyle.current.copy(
    fontSize = 17.sp,
    fontWeight = FontWeight.Bold
)
```

**为什么给的是函数而不是 `TextStyle` 常量**——这是本批唯一有风险的地方。`Text(style = 常量)` 会
**替换** `LocalTextStyle.current`（Material3 的 `bodyLarge`），连带丢掉它的 `letterSpacing` 与
`lineHeight`：字距变紧、行高变小。原先那两行逐参数写法等价于
`bodyLarge.merge(TextStyle(fontSize, fontWeight))`，这两项都保留。
`LocalTextStyle.current.copy(...)` 与原写法完全等价，观感零变化。

**错误空态那一处也收了。** 它其实是整页标题而不是区块标题，本来打算留在外面；但留下就得给规则开
文件级豁免（`allowedPrefix` 只能豁免整个文件，等于把 1496 行的 `TmdbHomeContent` 全部放开）。
合并的只是字号与字重，概念本身没有合并——它们共享的恰好是同一个数值——所以收进来，
名字因此取中性的 `title()` 而不是 `sectionTitle()`。

R23 封住复发，锚定 `fontSize\s*=\s*17\.sp` 这个唯一数值。`lineHeight = 17.sp` 出现在三处正文
（Hero 简介、海报占位、详情简介），那是行高不是字号，不会被误伤。探针验证报出
`ProbeTypography.kt:6 … fontSize = 17.sp`，删掉探针后 20 条规则全绿。

验证：`verifyArchitecture` 20 条通过；159 个 JVM 用例全绿（本批不动逻辑，没有新增用例）；
`:app:assembleDebug` 通过。真机装新包后看过三处——首页「正在热映」、搜索页「人物 / 电影 / 电视剧」、
采集源分类页「电影 / 动漫 / 纪录片」——字距与行高与改前一致，没有哪一处变紧或变矮。

行数：代码部分 **+67 / −27**。其中 34 行是新文件（注释占大半）、6 行是 R23 规则、7 行是 D-13 的判据注释；
11 处迁移本身是每处少两行、多一行，净 −11。和 B58 一样，这批的收益不是行数，
而是「一个数值只写一次」加一条能拦住复发的规则。

## D-13 的第二半 · 核完定为「不改」

D-13 剩下的一半是：`trending` 请求全失败时返回空表，与 `list()` 的「失败回退上一次缓存」口径相反。
装机条件解除后去核，结论是**这一半不该改**：

唯一调用方 `TmdbHomeContent` 早就有一整套逐字段兜底——空结果不覆盖当前轮播
（`if (trending.isNotEmpty())`），全挂时保留磁盘快照，连快照都没有才用 `heroFallback` 拿
「正在热映」顶上，最后才落到错误空态。也就是「不拿空结果冲掉好画面」这件事，**上层已经做完了**。
而 `list()` 服务的是分类页、各展开页与首页榜单，那些地方没有这套兜底，所以它必须自己回退。

在仓库层再回退一次不会改变任何可见行为，只会多一条要同时维护的路径——两份「上一次」的语义
并不相同（上层看的是当前内存里的值，缓存看的是上次同地区的结果），将来两处演化出差异时，
排查成本远高于它省下的那几行。判据写进了 `TmdbHomeRows.trending` 的 KDoc，免得下一轮又有人
把它当「不一致」来顺手统一。

真机也试过一次：用假代理（`settings put global http_proxy 127.0.0.1:9`）让请求走向一个必然失败的端口，
下拉刷新后轮播与横滑行都保持原样，页面没有变空，也没有退回错误态；代理随后恢复为 `:0`。

**但这一条只当旁证，不作为依据。** 日志里既没有出现连接失败，也没有出现 `MB-TMDB` 的
`trending(...) -> N items` 成功日志，因此无法确认 OkHttp 真的采纳了系统代理——请求也可能照常成功了。
结论的依据是上面的代码路径（调用方逐字段兜底），不是这次观察。要真正验证这条，得有一根 USB 线
把 adb 从 WiFi 上摘下来，才能安全地关掉 WiFi 断网；当前只有无线一条通道，断网即失联。

## B60 · toast 浮层的动画规格收成一份

B58 那轮把重复块扫描的条件改成「同一窗口出现在两个以上文件」后还剩一组没做：
`ModernToastMessage` 的出场动画。`AnimatedMainScreen`（主壳）与 `AppNavigation`（导航层）
各写了一遍同一个 `AnimatedVisibility`——弹入是 `slideInVertically(it / 2, spring(0.78f, MediumLow))`
+ `fadeIn(tween(160))` + `scaleIn(0.92f, spring(0.78f, MediumLow))`，弹出是
`slideOutVertically(it / 3, tween(160, FastOutLinearIn))` + `fadeOut(tween(140))` +
`scaleOut(0.95f, tween(160))`。**9 个数值逐字相同**，只有底部留白不同（76dp / 36dp，
那是让过底部导航栏的距离）。

改一处不会带动另一处，症状是「两个页面弹出的 toast 弹起来不一样高」——没人会主动报这种 bug，
但手指能察觉。

收成 `ui/components/ToastHost.kt`，两个调用点各剩一次调用：

```kotlin
ToastHost(
    message = toastMessage,
    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 76.dp)
)
```

位置与留白仍由调用方给：`align(BottomCenter)` 只能在 `BoxScope` 里取，底部留白要按页面避开
导航栏与系统手势条，收进来就得开两个参数——和 B57「只接管外观不接管内边距」是同一条边界。

**观影列表那一份没收。** `WatchListScreen` 用的是 `fadeIn() + slideInVertically { it }`，
默认 tween、没有弹簧也没有缩放，是另一种手感。统一它属于产品决定，记在 D-27。

**不加 R 规则。** 试着锚 `initialScale = 0.92f`，但全仓有 12 处 `0.92f`（颜色 alpha、`scaleX`/`scaleY`、
`TmdbSectionScreen` 自己的转场），一立就是误报；锚 `Spring.StiffnessMediumLow` 同样散落在四处。
和 B57 的结论一样：能立住的规则锚定的是唯一标识符或唯一常量，不是一段动画排版。

代码 +72 / −68：新文件 63 行（KDoc 占大半），两个调用点各少 30 行上下，合计**基本持平**。
这批的收益不是行数，而是一份 9 个数值的动画规格只写一次。

验证：`verifyArchitecture` 20 条通过；159 个 JVM 用例全绿；`:app:assembleDebug` 通过。
真机装新包后设置页、TVBox 订阅弹窗、直播页下拉刷新都正常，无崩溃。**toast 本身没抓到截图**：
主壳 toast 落在 76dp 处，被 `Dialog` 的独立窗口盖住（在 TVBox 弹窗里点站点那次就是被挡）；
直播页下拉刷新的「已为您刷新最新电视直播列表」在 1.6 秒与 3 秒两次截图里都已消失。
动画参数是逐字搬移、承载它的 composable 换了但参数没动，所以没有拿这次观察当结论。

## B61 · 分组页的沉浸式顶栏收成一份

重复块扫描给出的另一组：`WatchListScreen` 与 `SettingsScreen` 的顶部悬浮栏。两者**逐字相同**——
`Surface(pageBackgroundColor.copy(alpha = 0.94f))` → `Column(padding(top = statusBarTop))`
→ `Row(start 4 / end 16 / top 6 / bottom 10)` → 返回钮 + 标题 + 0.5dp 分隔线。只有两点不同：

- 右侧内容：设置页没有；观影列表有「共 N 条」与红色「清空」
- 返回钮：设置页可无（作为主壳 tab 内容时），观影列表必有；无的时候原本留 16dp 左缩进

这两点提成参数（`actions` 槽与可空的 `onBack`），收成 `ui/components/GroupedPage.kt` 里的 `GlassTopBar`。
位置仍由调用方给 `Modifier.align(TopCenter)`，与 `ToastHost`、`SectionCard` 是同一条边界。

顺手收掉另两段同样重复的判断：

```kotlin
// 原先两页各写三行
val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
val pageBackgroundColor = if (isLight) LightGroupedPageBackground else MaterialTheme.colorScheme.background
val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
```

`LightGroupedPageBackground` 早就是令牌，但「什么时候用它」这个判断一直是两份。判据是 **`surface` 的亮度**
而不是 `isSystemInDarkTheme()`：用户可以把应用主题强制成浅色或深色，系统深浅与当前配色并不一致，
按系统判断会在「强制浅色的深色系统」上给错底色。

`statusBarTopPadding()` 本身只有一行，收它的理由不是省行数，是**将来换 insets API 只改一处**
（`WindowInsets.statusBars.asPaddingValues().calculateTopPadding()` 这串在三处出现过）。

**不加 R 规则。** 试着锚 `0.94f`：它还被 `NavGlyphIcon` 的描边（`baseStroke * 0.94f`）用着，一立就误报；
要拦「又手写一个顶栏」得写跨十几行的正则，格式化一改就失效。这与 B57、B60 是同一条结论：
能立住的规则锚定的是唯一标识符或唯一常量，不是一段结构。

验证：`verifyArchitecture` 20 条通过；159 个 JVM 用例全绿；`:app:assembleDebug` 通过。
真机装新包后看过两页：设置页顶栏（无返回钮、16dp 左缩进、标题与分隔线位置未变），
观影列表顶栏（返回箭头 + 「观看历史」+ 「共 2 条」+ 红色「清空」+ 分隔线，浅色底也对）。
顺带删掉两文件里因此变孤儿的 import（`WindowInsets`、`asPaddingValues`、`statusBars`、
`statusBarsPadding`、`Surface`、`LightGroupedPageBackground`）。

代码 +164 / −119：新文件 122 行（KDoc 占一半），两处调用各少约 40 行。

## 本轮收尾 · B41–B60 已推送

`worktree-arch-governance-3` 上累积的 21 个提交（B41–B60 与配套文档）已推送到 `origin/main`：
`b5b1c21..222b44a`。推送前真机条件已满足——装机成功、21 条仪器化用例通过、
B55/B56/B57/B58/B59 的相关页面逐项看过。

推送前踩到的一个坑记在这里：`git push` 在无交互终端里会卡住等凭据（`git fetch` 同样），
表现为命令挂几分钟、输出文件一直为空。`api.github.com` 与 `github.com` 的连通性是 200，
问题不在网络。改成一次性 token URL 加 `-c credential.helper=`（禁用弹窗）即可，
输出里的 token 需要用 `-replace` 遮掉再打日志。

## B62 · 把 `statusBarTopPadding()` 的调用方迁完

B61 建了这个函数，但只替换了自己动过的两处（设置页、观影列表）。B61 段里写明收它的理由不是省行数，
而是「将来换 insets API 只改一处」——只要剩下的手写还在，这句话就是假的。本批把剩下 3 处迁完：

| 文件 | 原来 | 现在 |
| :--- | :--- | :--- |
| `MovieDetailScreen:261` | `WindowInsets.statusBars.asPaddingValues().calculateTopPadding()` | `statusBarTopPadding()` |
| `ProfileScreen:195` | 同上 | 同上 |
| `TmdbHomeContent:297` | `WindowInsets.statusBars.getTop(density)`，再 `toDp()` 派生 dp | `statusBarTopPadding()` |

前两处是逐字相同的串。`TmdbHomeContent` 是 px 变体：原先把 px 当原始值，dp 由它派生。
迁过来后那个 px 中间量没人用了，`-Werror` 立刻报
`e: warnings found and -Werror specified` + `w: TmdbHomeContent.kt:299 Variable 'statusBarTopPx' is never used`。
这正是 `allWarningsAsErrors` 的价值——手写的派生链在收敛后自然塌掉，编译器会点出来，不用靠肉眼找。
删掉该行后 `WindowInsets`、`statusBars` 两个 import 也成了孤儿，一并删除。

顺带记一个扫描方法的观察：`MovieDetailScreen` 与 `ProfileScreen` 用的是
`import androidx.compose.foundation.layout.*`，前缀 `WindowInsets.statusBars.asPaddingValues()` 在这两个文件里
**没有任何 import 行指向它**。按符号内容找（`rg` 全文搜代码串）能命中；按 import 行归类就会漏掉整类文件。
B57/B59/B60/B61 的扫描都是按内容找的，所以没踩到这条；但它值得记在案上，作为「重复块扫描不能按 import 归类」的说明。

验证：`verifyArchitecture` 20 条通过、159 个 JVM 用例全绿、`:app:assembleDebug` 通过。
真机（CPH2723 / API 37）装新包后看三页：首页 hero（B 层视口仍从状态栏下沿起、滚动止步未变）、
影片详情（海报仍顶到状态栏，片名与元信息落点未变）、我的（首卡顶部留白未变）。

代码 +6 / −6：三处调用点各一行，`TmdbHomeContent` 另删一个中间量与两个 import。

