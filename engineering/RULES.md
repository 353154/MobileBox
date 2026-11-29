# 已执行的架构约束

`./gradlew :app:verifyArchitecture` 在本地 `preBuild` 和 CI 执行，扫描 `app/src` 各生产变体的常规 Java、Kotlin 和 XML 目录，并报告文件与行号。这是针对曾出现问题的文本检查，不解析 AST（注释也可能匹配），不证明没有其他写法、循环依赖或行为回归。

| ID | 守住的边界 | 具体匹配 | 批次 |
| :--- | :--- | :--- | :--- |
| R1 | 不恢复 Fragment / Leanback 界面 | Kotlin 中的对应导入和 `Fragment()` | B1 |
| R2 | 页面用 Compose，不恢复 AppCompat / Material Views | Kotlin 中的对应导入；XML 启动主题仍保留 | B1 |
| R3 | 不恢复旧 UI 布局和视图绑定 | `layout*` / `menu*` / `navigation*` 下的 XML，以及 `R.layout` / `R.menu` / `R.navigation`、`setContentView`、`ViewBinding` 等既定模式 | B1 / B4 |
| R4 | Activity 结果使用新 API | `startActivityForResult(` | B1 |
| R5 | 不恢复旧页面的显式 XML 焦点配置 | `android:focusable="true"` | B1 |
| R8 | 日期解析/格式与播放时钟不在调用处重写 | `core/format` 外的 `SimpleDateFormat(` 和常用时钟格式串 | B4 |
| R10 | 导航使用 `Routes` 构造路径 | `navigate`、`composable` 以字面量传入路径，含 `route =` 写法；不追踪间接变量 | B2 / B4 |
| R12 | `data` 不反向引用应用表现层 | `data` 包目录中的 `com.damon.mobilebox.ui.*` 导入与限定引用 | B5 |
| R13 | 共享设置独立于 TMDB 和观影数据 | `data/settings` 中对 `data/tmdb` 或 `data/watch` 的直接导入与限定引用 | B6 |
| R14 | 观影数据不反向依赖 TMDB | `data/watch` 中对 `data/tmdb` 的直接导入与限定引用；片名归一用 `core/text` | B9 |
| R15 | TMDB 元数据层不认识采集源 | `data/tmdb` 中对 `data/tvbox` 的直接导入与限定引用；找源编排放 `data/source` | B11 |
| R16 | 已收敛的色值不能在其他文件重写 | `ui/theme` 之外出现 `0xFF111418`、`0xFF5A616B`、`0xFFEDF1F7`、`0xFFA9B2C0`、`0xFF1B2028`、`0xFF8E8E93` 字面量；只盯已成为令牌的取值，不影响页面自有配色 | B22 |
| R17 | 不引入依赖注入框架 | Kotlin 中的 `import dagger.*` 与 `@HiltAndroidApp` / `@AndroidEntryPoint` / `@HiltViewModel` / `@Module` / `@Provides`；进程级服务一律 `object` + 显式 `init(context)` | B42 |
| R18 | 有 TTL 的内存缓存统一走 `TmdbMemoryCache` | `data/tmdb` 中出现内联的 `SystemClock.elapsedRealtime() - x < …` 新鲜度判断。这条只认「过去时刻 + 小于」，冷却与熔断那类「未来时刻」比较写成 `>` / `>=`，不会被误伤；永久映射（`personNameIndex`、`logoCache`）没有时间比较，也不在管辖内 | B50 |
| R19 | 条目唯一键只在 `TmdbMeta.keyOf` 定义 | 全仓出现内联的 `"${x.mediaType}:${x.tmdbId}"`。这个字符串原先手写在 21 处：列表去重、`LazyColumn` 的 item key、共享元素转场 seed、缓存与内存索引的 key | B52 |
| R20 | 按压反馈统一走 `rememberPressScale` | `ui/` 下出现 `targetValue = if (…Pressed…) MotionTokens.PressScale` 的手写缩放。原先 14 处各写一遍（两档弹簧、三种启用条件），定义文件 `ui/components/PressScale.kt` 自身豁免。一次性弹跳（放大到 1.25 再回落）用的是别的数值，不在管辖内 | B55 |
| R21 | 播放器数据源只有一份配置 | `DefaultHttpDataSource.Factory()` 只允许出现在 `ui/components/PlayerDataSources.kt`。移动端 UA、跨协议重定向、20s/25s 超时原先在直播预览与播放器里各写一遍，一字不差；一处漏改的症状是「预览能播、点进去播不了」。别的 HTTP 客户端（OkHttp 等）不受这条管辖 | B56 |
| R22 | TMDB Key 弹窗只有一处装配 | `hasBuiltInDefault =` 只允许出现在 `ui/main/TmdbKeyDialogs.kt`。配置弹窗与使用说明弹窗原先在主页、搜索页、设置页各装配一遍（读 prefs、判断内置 Key、保存关窗、接「打开说明」四件事一起写），其中一处读的是纯转发的 `TmdbRepository.hasBuiltInKey()`。锚定的是装配处的赋值，定义处的参数声明不含等号，不会误报 | B58 |
| R23 | 17sp 标题只在 `AppTypography.title()` 定义 | `fontSize = 17.sp` 的字面量。原先手写在 11 处（首页三行、分类浏览、分类页类型名、各展开页标题、搜索结果两组与站点名、切换数据源弹窗、TMDB 错误空态）；颜色、内边距、间距各不一样，收的只是字号与字重。`lineHeight = 17.sp` 是正文行高，不在管辖内 | B59 |

新增规则须先迁移全部现存违规用法，并能用真实调用及反例验证。尚未迁移的候选项见 [TASKS.md](TASKS.md)，不当成现行规则。

## 编译期闸门

`:app` 打开 `kotlinOptions.allWarningsAsErrors`（B18）。Kotlin 告警在新代码里首次出现就构建失败，不再靠人工清理；反例验证时一个未使用的局部变量即失败并报出文件与行号。依赖升级带来的新废弃 API 会因此阻断构建——先修或先加 `@Suppress` 并写明原因，不要为了过闸门关掉整个开关。

## 仪器化测试（真机回归）

JVM 单测跑在电脑上，碰不到 `android.util.Xml`、`Uri`、DataStore 和真实触摸；这些只能用仪器化测试补。命令：

```
./gradlew :app:connectedDebugAndroidTest    # 需要插着设备；21 个用例实测 40 秒–2 分钟
```

只跑某一类：`-Pandroid.testInstrumentationRunnerArguments.class=<类的全名>`。

CI 不跑这一层（runner 上没有设备），它是本地回归工具，不是发布闸门。

四条约束，都是踩过的：

1. **界面冒烟走 UiAutomator，不走 Espresso / Compose ui-test。** 本机是 API 37，Espresso 3.5/3.6 的 `Espresso.onIdle` 会反射 `InputManager.getInstance()`，该方法已从新 SDK 移除，一调就崩。UiAutomator 走无障碍树 + 真实触摸注入，和 idling 机制无关。
2. **不要写「等界面静止」的断言。** 首页、搜索页、人物页常驻 `rememberInfiniteTransition`（Ken Burns、shimmer），等 idle 就永远等不到。用「元素在不在无障碍树里」判断，而不是截图比对或 `waitForIdle`。
3. **断言结构，不断言数据。** 网络内容随时会变；这里守的是「点了之后界面还在、导航没坏」。
4. **懒加载列表里的行要先滚到再断言。** 设置页是 `LazyColumn`，没滚到的行不在合成树里，无障碍树也找不到，直接 `findObject` 拿到 null。

五条硬要求，「忘了就出事故」的那种：

- **一台手机只留一条 adb 通道。** 手机同时开着 USB 与无线调试时，`adb devices` 会列出两条同序列号的 transport，AGP 会把它当成两台设备轮流跑，表现为「整批用例很久跑不完」，或者跑到一半 USB 一抖动就整体失败（`DeviceException: No connected devices!`）。跑之前 `adb devices -l` 看一眼，重复的就 `adb disconnect <ip>:5555`；USB 不稳时反过来只留无线通道也能跑通。
- **不许让测试卸载应用。** `connectedAndroidTest` 默认在结束时把 app 与 test 两个 APK 一起卸载，连 `/data/data` 一起删——真机上就是订阅、观看历史、追剧全部归零。`gradle.properties` 里的 `android.injected.androidTest.leaveApksInstalledAfterRun=true` 就是防这个的，不要删。
- **跑之前先杀掉屏幕抓取工具的 `app_process`。** 用 mobile-mcp 之类工具驱动过手机之后，`adb shell ps -A | grep app_process` 会看到一个 shell 名下的常驻进程，它占着 UiAutomation。此时跑仪器化会得到 `UiAutomationService ... already registered!`，随后整批用例报 `UiAutomation not connected` —— 看着像应用崩了，其实是连接被别人占着。跑之前 `adb shell kill <pid>` 即可（工具下次用时会自己重启）。
- **屏幕必须是亮的。** 屏幕熄灭时无障碍树整棵为空，任何 `Until.hasObject` 都只会耗到超时。用例自己 `wakeUp()`，不要依赖「跑之前手机正好是亮的」。
- **不要假设「启动即外壳」。** 应用会恢复上次所在的页面，详情页/播放器/搜索页都没有底部导航。冒烟用例要先给外壳一点时间，没出现就一路 BACK 退回去。

新增仪器化用例时，优先补 JVM 覆盖不到的分支（Android API 依赖、跨页面导航），不要把纯逻辑搬到这里——那类东西用 `src/test` 更快、还能进 CI。
