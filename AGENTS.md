# AGENTS.md

本项目的**完整接手说明**在兄弟仓库 `mobilebox-handover`：

```
../mobilebox-handover/AGENTS.md
```

如果你是在新机器上、只 clone 了本项目，先把那个仓库 clone 到同级：

```bash
cd .. && git clone <mobilebox-handover 仓库地址> mobilebox-handover
```

## 摘要（完整规则以那个文件为准）

**MobileBox** —— 自研 TVBox 手机竖屏观影 App，Kotlin + Jetpack Compose，包名 `com.damon.mobilebox`，97 个源文件约 29.3k 行。

三条底线：

1. **动手改代码前先向用户书面汇报三件事**：读到的当前进度、遗留问题清单（含 `git status`）、打算做什么和不动什么。等用户确认再开工。
2. **真机验证通过后才 commit + push**。拿不到真机就如实说明只过了构建闸门，不要声称完成。
3. **文档与凭据在 `../mobilebox-handover/`**：含 TMDB key、订阅地址、`BACKLOG.md`（P0/P1/P2 缺口清单）、`ARCHITECTURE.md`、`REFACTOR_ROADMAP.md`。本仓库的 `.gitignore` 忽略了 `/docs/`，那些文档只存在于那边。

`AGENTS.md` 里还有：读文档的正确顺序（`HANDOVER.md` 有 20 万字，不要顺序读）、环境准备命令、验证标准、已知未完成任务。
