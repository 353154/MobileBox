# 架构治理批次记录

基线 `6892f98`，隔离分支 `worktree-arch-governance`。本轮只提交到本地分支。构建通过、线上 CI、真机验收分开记录。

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
