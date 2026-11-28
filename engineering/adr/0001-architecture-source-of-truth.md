# ADR 0001 — 架构描述的权威来源是 `engineering/`

- 状态：已采纳（治理批次 B1）
- 日期：2026-11-28

## 背景

仓库里存在两份互相矛盾的架构描述：
1. `docs/ARCHITECTURE.md`（本地私有，未入库）：多模块 `feature:* / core:*`、Room、Hilt ViewModel、IJK/MPV 双核播放器、leanback 移除清单。
2. 代码本身：单模块 `:app`、无 Room、无 ViewModel、单核 ExoPlayer、28 个 `object` 单例。

新 Agent 或新开发者读 1 会得出错误结论（例如去 `feature:vod` 找代码、以为要新增模块），读 2 才知道真实结构。文档误导的代价高于文档缺失。

## 决策

- `engineering/` 入库，描述**现状事实**、约束与台账，作为唯一权威。
- `docs/` 保留但不入库，仅作历史交接与需求沿革；与本目录冲突时以本目录为准。
- 不删除 `docs/`：它记录了「为什么这么做」的真实决策与用户验收记录，是有价值的考古层。

## 后果

- 每次架构级改动必须同批更新 `engineering/ARCHITECTURE.md`，否则算未闭环。
- 蓝图类想法写进 `TASKS.md` 的 `待确认`，不写进 `ARCHITECTURE.md`。
