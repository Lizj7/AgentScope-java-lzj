# 后端代码变动文件清单（对比提交 `af63c34`）

- **对比基线**：`af63c34`（`feat(platform): sync terminal archiving, refactor web composables, and add mobile app`）
- **生成时间**：2026-12-08
- **变更范围**：仅统计后端源码、构建/配置、内置资源、单元测试、SQL 脚本与交付文档（已排除 `web/`、`mobile/` 前端改动）。
- **汇总统计**：Git 跟踪变动共 **35 个文件**（新增 11 个、修改 24 个，含本清单文档）；另含 **4 个**被 `.gitignore` 忽略但本地磁盘已同步更新的环境配置文件。

---

## 一、后端主源码（`src/main/java`，新增 1 个、修改 17 个）

| 状态 | 相对路径 | 变动摘要 |
| --- | --- | --- |
| 新增 | `src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/VolumeMount.java` | 新增 BatchSandbox 声明式多卷挂载模型（支持内网 PVC `claimName`+`subPath` 与本地 Docker `hostPath`） |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/config/platform/SandboxProperties.java` | 移除扁平 `mountMode`/`pvcClaimName`，改为 `List<VolumeMount> volumes` |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxClientOptions.java` | 适配 `List<VolumeMount> volumes` 声明式挂载 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxState.java` | 改为 `List<VolumeMount> volumes`，更新 `hasMountedWorkspace()` 防误删保护 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxClient.java` | 复制 `volumes` 到 state；沙箱 `sessionId` 改为见名知意 `IdGenerator.sandboxSessionId()` |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxSandbox.java` | 改用 `buildVolumes` + `builder.volumes(...)`，新增 `poolRef` 与 `volumes` 互斥自动剔除与路径穿越校验 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntime.java` | 动态解析卷占位符、剔除互斥 `poolRef`、适配 debug 隔离目录；收紧沙箱通用提示词禁止随意写入 `/workspace/output/` |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/runtime/SkillPackageMaterializer.java` | 新增 `ensureHostDirectoryForVolume(...)` 安全预建非只读挂载的宿主机真实 NAS 目录 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/runtime/PublishStageResultTool.java` | `summary` 字段 Schema 增加约 50 字（40~60 字）带 `**加粗**` Markdown 约束 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/service/platform/RunArchiveService.java` | 分析过程归档由 `_分析过程.txt`（`text/plain`）升级为结构化 Markdown `_分析过程.md`（`text/markdown`） |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/service/platform/SupervisorWorkspaceService.java` | `classifyOutputCategory` 同时兼容 `_分析过程.md` 与历史 `_分析过程.txt` 归类为 `ANALYSIS` |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/service/platform/PatrolReportPdfService.java` | 优先支持从 classpath 加载内置字体 `fonts/ArialUnicode.ttf`（兼容 Fat JAR） |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/util/IdGenerator.java` | 补齐见名知意主键：`skillAssetId()`（`sast-*`）、`skillMcpReqId()`（`sreq-*`）、`sandboxSessionId()`（`sbox-*`）、`routingConfigId()`（`route-*`） |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/repository/platform/SkillCommandRepository.java` | `pmg_skill_asset` 改用 `sast-*`、`pmg_skill_mcp_requirement` 改用 `sreq-*`，清理无用 `UUID` 导入 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/repository/platform/AgentCommandRepository.java` | 清理无用 `UUID` 导入 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/repository/platform/McpServerCommandRepository.java` | 清理无用 `UUID` 导入 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/repository/platform/SessionCommandRepository.java` | 清理无用 `UUID` 导入 |
| 修改 | `src/main/java/com/hzbank/risk/newsagent/repository/platform/SkillBuilderCommandRepository.java` | 清理无用 `UUID` 导入 |

---

## 二、构建、配置与静态资源（`pom.xml`、`src/main/resources`，新增 1 个、修改 3 个）

| 状态 | 相对路径 | 变动摘要 |
| --- | --- | --- |
| 新增 | `src/main/resources/fonts/ArialUnicode.ttf` | 内置中文字体（约 22 MB），供内网 Linux 容器零依赖渲染中文 PDF |
| 修改 | `pom.xml` | 配置 `maven-resources-plugin` 跳过 `ttf`/`ttc`/`otf` 过滤，防止打包损坏二进制字体 |
| 修改 | `src/main/resources/application.yml` | 移除 `poolRef`，切换为 BatchSandbox `volumes` 声明式挂载配置 |
| 修改 | `src/main/resources/application-local.yml` | （**仅本地开发用，不带入内网**）改用 `volumes` + `host-path: "{taskRootDir}"` 本地 Docker 挂载配置 |
| 本地修改（`.gitignore` 忽略） | `src/main/resources/application-dev.yml`<br>`src/main/resources/application-sit.yml`<br>`src/main/resources/application-lp.yml`<br>`src/main/resources/application-uat.yml` | 已同步移除 `poolRef` 并切换为 BatchSandbox `volumes` 配置（未被 Git 跟踪，合内网时请按需同步至对应环境配置或 Nacos） |

---

## 三、后端单元测试（`src/test/java`，新增 4 个、修改 1 个）

| 状态 | 相对路径 | 变动摘要 |
| --- | --- | --- |
| 修改 | `src/test/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxIsolationTest.java` | 适配 `VolumeMount` 多卷挂载、JSON 往返与 `poolRef` 过滤校验 |
| 新增 | `src/test/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntimeSandboxSpecTest.java` | 验证动态占位符解析、宿主机目录预建、`poolRef` 剔除与沙箱提示词边界 |
| 新增 | `src/test/java/com/hzbank/risk/newsagent/service/platform/RunArchiveMarkdownTest.java` | 验证 `_分析过程.md` Markdown 渲染与分类兼容 |
| 新增 | `src/test/java/com/hzbank/risk/newsagent/service/platform/PatrolReportPdfServiceTest.java` | 实测内置 `ArialUnicode.ttf` 渲染中文 PDF 并用 PDFBox 提取中文校验 |
| 新增 | `src/test/java/com/hzbank/risk/newsagent/util/IdGeneratorTest.java` | 验证全部 23 类见名知意主键前缀与长度约束（≤ 36 字符） |

---

## 四、SQL 脚本与交付文档（`scripts/sql`、`docs`，新增 5 个、修改 3 个）

| 状态 | 相对路径 | 变动摘要 |
| --- | --- | --- |
| 新增 | `scripts/sql/intranet-release/01_intranet_schema_upgrade.sql` | 内网存量 30 表库增量升级至 32 表 DDL + 回填 DML |
| 新增 | `scripts/sql/intranet-release/02_intranet_full_schema.sql` | 空库 32 张表全量建表 DDL |
| 新增 | `scripts/sql/intranet-release/03_intranet_seed_supervisor_agents_v1.sql` | 内网双 Agent + 7 个 v1 SKILL（含业务原版事件理解/传导分析与 15 个原件附件）+ 见名知意 ID + 内网真实 MCP 绑定 |
| 修改 | `scripts/sql/seed_external_supervisor_config.sql` | （**仅外网/本地调试用，不带入内网**）同步精炼 5 个舆情 SKILL 的 `PublishStageResult.summary` 至约 50 字并重算 SHA-256 |
| 新增 | `docs/INTRANET_DEV_HANDOVER.md` | 面向内网开发人员的完整改造变更、SQL、Nacos 配置与上线验收说明 |
| 新增 | `docs/BACKEND_CHANGE_LIST.md` | 本文件（对比提交 `af63c34` 的后端改动文件清单） |
| 修改 | `docs/ARCHITECTURE.md` | 更新 BatchSandbox 声明式 `volumes` 挂载架构说明 |
| 修改 | `docs/INTRANET_DIFF_AND_UPGRADE.md` | 同步关联新交付文档、SQL 交付包、BatchSandbox 与内置字体说明 |

---

## 五、带入内网合码速查提示

1. **跳过仅本地文件**：合入内网时**不要**带入 `src/main/resources/application-local.yml` 与 `scripts/sql/seed_external_supervisor_config.sql`。
2. **`pom.xml` 注意事项**：只合入本次新增的 `maven-resources-plugin`（`<nonFilteredFileExtensions>` 保护 `ttf/ttc/otf`），同时按 `docs/INTRANET_DEV_HANDOVER.md` 第五节保留/恢复行内私服依赖。
3. **Nacos 沙箱配置**：确保移除/注释 `extensions.poolRef` 并配置 BatchSandbox `volumes`（`pvc-agentrisksandbox-nas` + `sub-path: "workspaces/{taskSubPath}"` + `mount-path: /workspace`）。
4. **数据库执行**：内网存量库按顺序执行 `scripts/sql/intranet-release/01_intranet_schema_upgrade.sql` → `03_intranet_seed_supervisor_agents_v1.sql`。
