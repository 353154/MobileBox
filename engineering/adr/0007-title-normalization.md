# ADR 0007 — 片名归一放在与 TMDB 无关的 core/text

- 状态：已采纳（B9）
- 日期：2026-11-28

片名归一原本写在 `TmdbMatcher`。这套规则同时被观影历史与追剧清单用来判断「是不是同一部作品」，于是 `data/watch` 为了一个与 TMDB 无关的字符串规则整包依赖 `data/tmdb`。任何刮削内部调整都可能波及播放记录。

把 `normalize`、`stripTrailingYear`、`extractYear` 移到 `core/text/TitleNormalizer`，规则逐字保留。`TmdbMatcher` 只留刮削相关的候选打分与类型推断，两处调用方直接引用新位置，不做转发包装。观影包因此不再出现 TMDB 引用，R14 锁定这条方向。

这批不改变匹配结果，也没有趁机调严规则：括号、季数、画质后缀、标点与末尾年份的现行行为，包括单字标题加年份不剥离，都由 JVM 用例固定。真机比对未经复验。
