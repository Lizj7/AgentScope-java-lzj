# 内网迁入与验收指南

核对日期：2026-10-04，依据当前仓库代码与配置。本文提供目标环境操作顺序，
不代表已在内网部署或验收。文档索引见 [README](README.md)。

## 1. 准备交付物与依赖

运行部署需要 JDK 17、可执行 `agentscope-platform-java-0.1.0-SNAPSHOT.jar`、
`web/dist/`、目标环境配置、TiDB/MySQL 和可访问的 RustFS/S3 服务。
三个业务 MCP 使用同一 JAR 的 stdio 模式，无需旧 Python AgentScope 项目。

维护源码还应携带 `pom.xml`、`src/`、`config/`、`scripts/`、`docs/`、完整 `web/`
工程（含 `pnpm-lock.yaml`）及 `.env.example`。构建要求 Maven 3.9+、Node.js 20.19+
（20.x）、pnpm 10.34.6。Python 3 只用于附带的模拟数据生成和只读核验脚本，
Java 服务本身不靠 Python 运行。

当前 pom 使用阿里云 Maven 镜像，不能假定内网可访问；准备内部 Maven 镜像或完整本地缓存。
前端同样需要内部 npm 镜像或 pnpm 离线缓存；应在匹配的系统、架构和版本下验证依赖可用。
离线构建可执行：

```bash
mvn -o clean verify
pnpm --dir web install --offline --frozen-lockfile
pnpm --dir web test
pnpm --dir web build
```

这些命令依赖缓存齐全，`-o`/`--offline` 不会自动补齐缺失依赖。
浏览器测试另需可用 Chrome，普通生产运行无需浏览器测试依赖。
只运行交付 JAR 和静态站点时不需要 Maven、Node 或 pnpm。

## 2. 目标环境配置

从 `.env.example` 生成目标环境自己的配置；应用从启动工作目录读取 `.env` 与 `.env.local`（后者覆盖前者），
也可由部署系统注入环境变量。密码、密钥单独交付，不随源码、文档或静态站点携带。

| 配置 | 内网设置 |
| --- | --- |
| `APP_HOST`、`APP_PORT` | 默认 `127.0.0.1:8000`；按反向代理与服务监听需求设置 |
| `TIDB_HOST/PORT/DATABASE/USER/PASSWORD` | 目标数据库连接，数据库需预先存在 |
| `LLM_BASE_URL`、`LLM_API_KEY`、`LLM_MODEL`、`LLM_MODELS` | 内网 OpenAI 兼容网关、网关密钥、默认模型、可选模型列表 |
| `RUSTFS_ENDPOINT/ACCESS_KEY/SECRET_KEY/REGION/BUCKET` | 目标对象存储连接；容器内 localhost 指容器本身 |
| `PLATFORM_APPLICATION_ROOT` | 建议设置为部署目录绝对路径 |
| `PLATFORM_APPLICATION_JAR` | JAR 绝对路径，或相对 application root 的路径 |
| `PLATFORM_SKILL_CACHE_ROOT`、`PLATFORM_RUNTIME_RUN_ROOT` | 持久可写目录；建议绝对路径，避免随工作目录变化 |
| `PLATFORM_CUTOVER_*`、`PLATFORM_LEGACY_WORKER_ENABLED` | 初始保持示例默认值，再依据目标验收证据配置 |

内网配置示例（地址和模型名以基座服务实际提供的值为准）：

```dotenv
LLM_BASE_URL=http://model-gateway.internal:8000/v1
LLM_API_KEY=你的网关密钥
LLM_MODEL=你的默认模型名称
LLM_MODELS=模型一,模型二
```

base URL 是 API 前缀，客户端会追加 `/chat/completions`，不要填写完整推理 URL。
需要 `/v1` 的服务必须把 `/v1` 写入 base URL。网关无鉴权时可填写占位密钥，客户端仍会发送 Authorization。
旧 `DEEPSEEK_*` 配置保留兼容；只配置新网关地址而没有新密钥时会拒绝调用，不会把旧密钥发送给新网关。
统一使用 OpenAI Chat Completions 协议，无需配置 `LLM_FORMAT`。旧 `DEEPSEEK_*` 名称仍兼容，实际本地配置已迁移为 `LLM_*`。
修改环境配置后重启后端。SKILL 创建器使用 `LLM_MODEL`；新建或修改 Agent 留空 `model_name` 使用默认模型，
也可填写网关支持的其他模型名。环境默认值不会覆盖已保存的 Agent 模型名称。
当前所有模型名共享同一 base URL 与密钥，支持通过网关路由不同模型，不提供每个 Agent 独立的网关配置。
`LLM_MODEL` 必须为单个默认模型，`LLM_MODELS` 使用逗号分隔；列表会去空格、去重并包含默认模型。
页面调用本地 `/api/v1/models` 读取配置列表，不自动请求外网。内网应填基座实际提供的模型标识。
“智能体任务 → 发起任务 → 分析模型”可选择单个模型，创建请求传 `model_name`；
未配置模型会在创建前被拒绝。选择写入 Agent 运行快照和 Run 的模型字段，不改变 Agent 默认配置。
人工续跑和重试继续使用快照模型；旧历史任务显示其原始模型。若 Agent 的默认模型不在当前列表，则使用环境默认值。
已有 Session 固定运行配置，切换模型后用新 Session 验证；目标基座仍需验收工具调用和流式响应。

2026-10-04 只读查询当前 DeepSeek `/models` 返回 `deepseek-flash`、`deepseek-v4-pro`，
`.env.example` 和本机配置采用这两个标识，默认 `deepseek-flash`。该清单不是内网模型固定限制。
当前 SKILL 不提供新闻联网检索工具，隔离环境的新闻内容和来源需由任务输入提供。

## 3. 按目标数据库状态选择初始化方式

应用 `spring.sql.init.mode=never`，没有 Flyway/Liquibase，不会启动时自动迁移。

| 目标状态 | 操作 |
| --- | --- |
| 已预建的空数据库 | 使用 [tidb_schema.sql](../scripts/sql/tidb_schema.sql) 初始化当前 23 张表；不再叠加 V0009–V0012 或 object_key 加列脚本 |
| 从当前开发库恢复 | 恢复一致性数据库备份和附件对象后，比对结构及数据；源码不含被 Git 忽略的数据库备份 |
| 旧 Python/过渡版本数据库 | 先备份并核对实际结构、数据和运行会话，再选择缺失的增量迁移；V0009 依赖的既有结构不齐时需先补齐迁移方案 |

[迁移目录](../scripts/sql/migrations/) 从 V0009 开始，不提供旧库 V0001–V0008 的完整升级链。
`skill_asset_object_storage.sql` 的两个 ALTER 非幂等，仅对缺列的表执行。
V0011 包含 DROP TABLE，必须先验证旧关系已迁入两张现用表、无引用并完成恢复准备；
不能把旧环境的“已执行”当作目标库执行理由。
[TiDB 说明](TIDB_SCHEMA.md) 中的 CHECK 设置、行数和备份路径均需在目标重新核对。

全量 DDL 只建结构，不创建 MCP 注册、Agent、SKILL 版本与绑定，也不写入演示数据。
空库初始化后需通过平台配置接口或经核对的配置数据导入完成这些配置。

## 4. MCP、SKILL 和对象存储

按 [双关系 MCP](DUAL_RELATION_MCP_DESIGN.md) 注册三个服务并设置服务及 Agent 工具白名单，
风险敞口白名单应包含 `screen_bank_credit_customers`。
`split_relation_mcps.sql` 依赖现有工商 MCP 注册/Agent 绑定，不能直接作为空库配置初始化脚本。
stdio 子进程的 `cwd` 当前未由运行时设置，需从部署配置目录启动 Java，
并将 `TIDB_HOST/PORT/DATABASE/USER/PASSWORD` 配为 MCP 环境引用（值为同名配置变量名），
避免仅修改 `PLATFORM_APPLICATION_ROOT` 后子进程读不到连接配置。
迁入旧记录时去除 `{python}`、`{project_root}` 等不支持的旧占位符，核对 JAR 路径及环境引用。

发布 [主控 v5](skills/opinion-risk-investigation-v5.md)，绑定到目标 Agent，
并补齐主控引用的五项能力 SKILL 与 MCP 依赖。
本文档目录没有这五项能力 SKILL 的完整包，需要从现有平台导出版本包或迁移其配置及资源。
五项能力为 `event-understanding`、`customer-entity-resolution`、`risk-propagation`、
`risk-rating`、`report-generation`。主控 v5 固定杭州银行 `HANGZHOU_BANK`；若更换银行，需同步修改流程、任务与数据范围。
数据库中的本地已发布/绑定状态不会随 Markdown 文件复制生效。

迁移附件时同时迁移数据库的对象引用和 RustFS bucket 对象。
新上传会尝试创建 bucket，应检查目标存储的访问和建 bucket 权限；文件读取按 SHA-256 校验。
运行目录、SKILL 缓存和数据库之外还要备份 bucket，详见 [附件文档](SKILL_STORAGE_AND_PYTHON.md)。
其中 `run_skill_script` 是设计方案，当前没有开放执行工具。

## 5. 启动与目标环境验收

在部署工作目录设置配置后启动（JAR 路径根据交付位置调整）：

```bash
java -jar target/agentscope-platform-java-0.1.0-SNAPSHOT.jar
curl --fail http://127.0.0.1:8000/api/v1/health
curl --fail http://127.0.0.1:8000/api/v1/cutover/readiness
```

静态站点部署 `web/dist/`，配置 `/api/` 同源反向代理和 history 路由回退 `index.html`。
`VITE_` 配置会编入浏览器资源，只放非敏感参数；见 [前端维护](../web/README.md)。

先验证数据库连通、列表接口、三个 MCP 的连接测试、附件上传下载及固定版本包。
默认 DRAIN 不允许创建 Session，健康检查成功也不能证明模型、对象存储、MCP 和切换条件全部通过。
依照 [切换手册](PHASE5_CUTOVER_RUNBOOK.md) 完成 readiness 证据，再验证新会话、
人工确认和失败恢复。不要通过关闭 readiness enforcement 完成部署验收。
已有 Session 保留旧 SKILL/MCP 快照，绑定升级只影响新任务。

## 6. 可选模拟演练

仅在独立演练库、明确需要模拟样本时导入：

1. 当前结构就绪后执行 [四客户种子](../scripts/sql/seed_hangzhou_bank_credit_demo.sql)，建立 2026-09-30 批次。
2. 按需执行 [跨行业种子](../scripts/sql/seed_hangzhou_multisector_demo.sql)。
3. 构建 JAR 后，仓库根目录使用 Python 3 运行只读检查：

```bash
python3 scripts/verify_bank_credit_mcp.py
python3 scripts/verify_hangzhou_multisector_mcp.py
```

核验脚本固定使用仓库 `target/` JAR、模拟编码/日期与金额断言，不适合直接验证没有样本的生产库；
`java` 需在 PATH 指向 JDK 17。脚本只读数据库、不启动 Agent/LLM，但会在本地 data/ 保存结果。
四客户种子只写银行台账，不包含星澜工商/业务关系；完整星澜关系演练需另迁移其现用关系表数据，
不能靠重跑依赖退役表的旧种子补齐。
任务样例见 [星澜演练](HANGZHOU_BANK_DEMO_TASK.md) 和 [跨行业演练](HANGZHOU_MULTISECTOR_DEMO.md)。

旧 `seed_banking_demo.sql`、`seed_zhejiang_banks_demo.sql` 和
`seed_multisector_demo_relations.sql` 含退役混合关系表写入，不能在当前结构上原样重跑。
真实机构/企业名称不使模拟关系、金额或客户身份成为真实证据。
