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

新增规则须先迁移全部现存违规用法，并能用真实调用及反例验证。尚未迁移的候选项见 [TASKS.md](TASKS.md)，不当成现行规则。

## 编译期闸门

`:app` 打开 `kotlinOptions.allWarningsAsErrors`（B18）。Kotlin 告警在新代码里首次出现就构建失败，不再靠人工清理；反例验证时一个未使用的局部变量即失败并报出文件与行号。依赖升级带来的新废弃 API 会因此阻断构建——先修或先加 `@Suppress` 并写明原因，不要为了过闸门关掉整个开关。
