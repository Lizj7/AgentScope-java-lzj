# Antigravity 协同开发规则（AgentScope_java）

本文件用于规范 Antigravity（Gemini）与 Codex（GPT-6.2-Astra）在本仓库重构过程中的分工与协同。
项目技术栈、TiDB 表前缀、SKILL/MCP 约束及测试命令以根目录 `AGENTS.md` 为准。

## 1. 角色分工

- **Antigravity（主控、前端与验收）**：
  - 负责与用户对齐重构需求、拆分模块、确定 Java 接口契约（Controller / DTO / Service 接口）。
  - 负责 `web/` 下的 Vue 3 前端界面、交互文案、页面联调与 Playwright E2E 验证。
  - 负责几十行以内的小修改、修复 Review 问题，以及最终的合并、测试与结果汇报。
- **Codex（独立后端重构与代码审查）**：
  - 只把**接口已定死、与前端页面无强耦合的独立后端模块**（如 `service/`、`persistence/`、`chat/` 重构、MyBatis-Plus XML Mapper、`scripts/sql/migrations/` 迁移脚本、单元测试）交给 Codex。
  - 负责合并/交付前的严格代码审查（对照 `AGENTS.md` 红线）。

## 2. 派活给 Codex（必须使用 `codex-worker` + Git Worktree）

- 禁止直接调用裸 `codex exec`，一律使用 `~/.local/bin/codex-worker`（固定模型 `gpt-6.2-astra`，推理强度 `high`）。
- **工作树隔离**：主工作区若存在未提交改动，必须先为本次重构任务创建独立的 Git Worktree 再派活，不得让 Codex 直接在脏主工作区里大改。
- **写清任务边界**：派活时必须在任务描述中写明：
  1. 目标模块与需要同步修改的同类文件；
  2. 已定死的接口签名/DTO 契约；
  3. 明确禁止触碰的范围与验收标准（如需通过 `mvn verify`）。
- **常用命令**：
  - 派发新任务（后台运行）：`~/.local/bin/codex-worker <工作树目录> "<任务描述>"`
  - 追加指令继续原会话：`~/.local/bin/codex-worker --resume <会话ID> <工作树目录> "<追加指令>"`
  - 只读代码审查/方案评估：`~/.local/bin/codex-worker --readonly <目录> "<审查要求>"`

## 3. 验收与代码审查

- **Codex 交回后必须亲自验收**：阅读工作树 diff，合入后在本地执行 `mvn verify`（必要时执行前端 `pnpm test` / `pnpm build`），确认通过后再向用户汇报。
- **审查分级（最多两轮）**：
  - 仅以下高危问题拦截合并：算错数据/丢数据、越权或密钥泄露、破坏 `bsg_`/`pmg_`/`jng_` 表规范或历史迁移、破坏现有接口契约、导致构建或核心流程失败（且需能说明具体触发路径）。
  - 其余风格或边界建议记为普通建议，不无限退回；两轮未过交由用户拍板。

## 4. 改全与核实（防粗心守则）

- 动手前先用 `rg` / `git grep` 搜全所有同类入口、配置、文档与测试，一起修改，避免漏改。
- 禁止未运行命令或未看实际输出就宣称“已完成/已通过”。
- 保留主工作区中他人的未提交修改；除非用户明确要求，不执行 `git commit` 或 `git push`。
