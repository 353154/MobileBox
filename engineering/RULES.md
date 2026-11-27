# RULES.md — 可执行工程约束

每条规则都必须是**当前代码 100% 满足**的。机器版：`./gradlew verifyArchitecture`（`preBuild` 已挂依赖，破坏即编译失败）。
代码里删掉一类混乱，就在这里加一条规则；规则不得为了放行某次改动而放宽。

| ID | 规则 | 机器检查 | 引入批次 |
| :--- | :--- | :--- | :--- |
| R1 | 单 Activity + 纯 Compose，禁止 Fragment / Leanback | `import androidx.fragment.*`、`androidx.leanback.*` | B1 |
| R2 | 只有一套 UI 栈：禁止 View 体系库（appcompat、com.google.android.material 的类） | import 扫描 | B1 |
| R3 | 界面不由 XML 描述：禁止 `R.layout/menu/navigation/id/drawable/color`、`setContentView`、ViewBinding | 正则扫描 | B1 |
| R4 | 禁止废弃 API `startActivityForResult` | 正则扫描 | B1 |
| R5 | 触控优先：XML 里禁止 `android:focusable="true"`（D-pad 焦点） | XML 扫描 | B1 |

## 尚未入闸、但已成为目标态的方向

入闸前提是「当前全仓已满足」。下列条目在对应治理批次（见 `TASKS.md`）完成后立即升级为闸门规则：

- **R6 网络**：`OkHttpClient.Builder(` 只允许出现在 `core/network/`。现状：6 处散落。
- **R7 偏好存储**：`preferencesDataStore(` 只允许出现在 `core/store/`。现状：7 处散落。
- **R8 时间格式**：时间/时长格式化只允许来自 `core/format/`。现状：6 套实现。
- **R9 设计令牌**：`Color(0xFF…)` 只允许出现在 `ui/theme/`。现状：约 90 处散落在 15 个文件。
- **R10 导航**：`navController.navigate("…")` 只允许出现在 `ui/navigation/Routes.kt`。现状：同一路径字符串在 `AppNavigation.kt` 内重复 6 次。
- **R11 单一数据源**：`TmdbMeta` / `VideoDetailData` 的跨层交接禁止走 `object` 上的全局可写变量（现状：`TvBoxRepository.selectedDetail`）。

规则编号稳定，不复用；废弃规则标注 ~~删除线~~ 并写明原因。
