# 平台进程与常驻 MCP 进程部署

后端通过一次 Java 17 `mvn verify` 构建两个可执行 JAR，使用两个独立 Spring 上下文：

| 服务 | 运行包 | 默认监听 | 加载的本地配置 |
| --- | --- | --- | --- |
| 平台 API / Agent runtime | `target/agentscope-platform-java-0.1.0-SNAPSHOT.jar` | `127.0.0.1:8000` | `.env`、`.env.local` |
| 常驻业务 MCP | `target/agentscope-platform-java-0.1.0-SNAPSHOT-mcp.jar` | `127.0.0.1:8001` | `.env.mcp`、`.env.mcp.local` |

MCP 入口为 `com.agentscope.mcp.McpApplication`，只导入工具协议、HTTP 数据适配器和 MCP HTTP 配置。
数据库查询、关系遍历和敞口计算均由平台 Service/Repository 完成。调用链为：

```text
Agent 平台 runtime → Streamable HTTP → MCP 工具服务
                                      ↓ HTTP + 独立服务凭据
                              平台 /internal/v1/data/* → TiDB
```

MCP 不加载 DataSource、JdbcTemplate、Repository 或业务 Service，也不扫描平台 API/worker。
MCP JAR 排除 JDBC、HikariCP 和 MySQL driver，配置文件不含数据库连接参数。
两个运行包共用源码构建，服务生命周期、配置和端口独立；只有平台持有数据库凭据和连接池。
平台不自动建库、建表或迁移，继续使用已存在的 `agentscope_platform`。

## 1. 构建和启动

准备 Java 17、Maven 3.9+ 和现有数据库结构。macOS Homebrew JDK 示例：

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
mvn verify
cp deploy/mcp.env.example .env.mcp.local
# 编辑 .env.local 和 .env.mcp.local，配置平台地址及服务凭据。
```

在平台 `.env.local` 设置 `PLATFORM_DATA_API_TOKEN`，在 MCP `.env.mcp.local` 设置相同值的
`MCP_PLATFORM_DATA_TOKEN`。使用独立随机服务凭据，不能复用数据库密码、模型 key 或外层 MCP token。
`MCP_PLATFORM_BASE_URL` 默认为 `http://127.0.0.1:8000`。
平台内部接口缺少 token 时返回 503，MCP 缺少 token 时拒绝启动。

先在一个终端启动平台，再在另一个终端启动 MCP：

```bash
bash scripts/start_platform.sh
```

```bash
bash scripts/start_mcp.sh
```

也可分别执行 `java -jar` 对应运行包。脚本固定 WorkingDirectory 为项目根目录；
传入的参数原样交给 Spring，例如 `bash scripts/start_mcp.sh --server.port=8011`。
`MCP_APPLICATION_JAR` 可覆盖 MCP 运行包路径；平台的 `PLATFORM_APPLICATION_JAR` 继续用于
平台启动及历史 stdio 快照。不要让它指向 MCP HTTP 运行包。

正式部署由服务管理器分别管理两个进程、独立重启和日志；先启动平台数据 API，再验证 MCP，
最后开放任务入口。MCP 服务只需平台数据 API 凭据和外层 MCP 访问配置，单独提供进程环境，
不提供 TiDB、LLM 或 S3 凭据。从旧版升级时移除 MCP 环境中的 `TIDB_*` 和 `MCP_DB_POOL_SIZE`。
前端仍访问平台 8000，不直接连接 MCP。

## 2. 三个协议入口

| 逻辑服务 | Streamable HTTP URL | 工具数量 |
| --- | --- | --- |
| 工商关系 | `http://127.0.0.1:8001/mcp/customer-relations` | 3 |
| 业务资金关系 | `http://127.0.0.1:8001/mcp/business-fund-relations` | 4 |
| 风险敞口 / 授信筛查 | `http://127.0.0.1:8001/mcp/risk-exposures` | 3 |

每个 endpoint 是独立 MCP Server，使用 SDK Streamable HTTP 的 POST/GET/DELETE 协议及
15 秒 keepalive，工具 Schema、模拟来源提示和查询口径与 stdio 入口一致。
工具列表按 endpoint 隔离，不合并为一个全局工具目录。

`GET http://127.0.0.1:8001/actuator/health` 通过平台受保护的数据 health 接口检查上游可用性；
平台健康仍为 `GET http://127.0.0.1:8000/api/v1/health`。
健康成功后还应从平台 MCP 测试接口验证协议和全部工具，不能只以 GET endpoint 的状态验收 MCP。

### 平台内部数据 API

以下只读接口位于平台 8000 端口，均为 POST；请求 JSON 保留现有工具的 snake_case 参数，
返回原业务 JSON（保留模拟标记、金额精度和数据缺口语义），不是 MCP JSON-RPC 包装：

| MCP 工具 | 平台数据路径（前缀 `/internal/v1/data`） |
| --- | --- |
| `search_customers` | `/customer-relations/search` |
| `get_related_companies` | `/customer-relations/related-companies` |
| `get_relation_path` | `/customer-relations/path` |
| `search_business_entities` | `/business-fund-relations/search` |
| `get_business_partners` | `/business-fund-relations/partners` |
| `get_fund_flows` | `/business-fund-relations/fund-flows` |
| `get_business_relation_path` | `/business-fund-relations/path` |
| `get_customer_exposures` | `/risk-exposures/customer` |
| `aggregate_risk_exposure` | `/risk-exposures/aggregate` |
| `screen_bank_credit_customers` | `/risk-exposures/bank-credit-screening` |

`GET /internal/v1/data/health` 使用相同认证并检查平台数据库连接。
数据接口只执行查询，不触发新 Agent，不占用 Agent runtime worker；请求由平台 HTTP 线程处理。
不要将 `/internal/` 加入浏览器前端代理或公网路由；这组路径是独立服务边界。
参数错误返回 422，数据库不可用返回 503；MCP 不把上游故障转成空列表。

## 3. 现有注册切换与回退

此升级适用于已有三个业务 MCP 注册和对应 Agent/SKILL 绑定的数据库，后端版本必须包含本次
HTTP 服务入口。无需 DDL 或新迁移编号，不修改全量表结构。

切换前备份数据库配置和两个运行包，记录正在执行及等待人工的任务。
保留原 MCP UUID、注册 name、两级工具白名单、超时和状态，保持工具命名空间及依赖关系。
先启动两个新运行包，再执行配置预览：

```bash
python3 scripts/configure_http_mcps.py
```

确认显示的三条注册正确后应用：

```bash
python3 scripts/configure_http_mcps.py --apply
```

脚本通过现有 API 查询和 PUT 更新注册，不创建新记录、修改绑定或历史快照。
它按原 stdio mode 或约定 name 匹配，任一服务缺失或有重复注册时停止，避免更新错记录。
更新前保存仅包含配置和变量引用的回退文件至被 Git 忽略的 `data/mcp-config-backups/`；
更新后逐字段核对，再运行三个 MCP 连接测试。API 更新逐条执行，失败可能留下部分更新；
先核对输出与服务状态，再使用打印出的备份文件恢复：

```bash
python3 scripts/configure_http_mcps.py --restore data/mcp-config-backups/BACKUP.json
python3 scripts/configure_http_mcps.py --restore data/mcp-config-backups/BACKUP.json --apply
```

跨主机或非默认端口使用 `--platform-url` 和 `--mcp-url` 指定地址。
脚本仅适配当前无需管理鉴权的本地平台 API；接入统一认证后需按部署认证方式扩展访问。
脚本不读取或输出密钥值。

手工通过平台 MCP 管理页面切换时，`transport` 使用 `http`，URL 使用上表地址，
清空 `command/args_json/cwd/env_refs_json`，保留其他注册字段。PUT 是全量替换，先读取完整配置。

已有完整任务快照仍保留旧 stdio 命令，继续使用平台原 JAR 子进程恢复；不能删除旧入口或改写
`binding_snapshot_json`。切换后的新任务使用 HTTP。旧格式缺完整 MCP 快照的任务有当前配置回退路径，
需要按记录核对。HTTP URL 固定在新任务快照中；以后改变地址需保留旧地址访问路径。
MCP Server 实现本身不由任务快照冻结，升级工具语义仍需验证历史任务兼容性。

## 4. 凭据与访问边界

默认监听回环地址。跨主机部署时配置 `MCP_HTTP_HOST`，在网关启用 TLS，并配置
MCP 进程的 `MCP_HTTP_TOKEN`。平台 `.env.local` 提供 `INTRANET_MCP_AUTHORIZATION`，其值为
`Bearer ` 加同一 token；密钥值只存在受控环境配置中。

```bash
python3 scripts/configure_http_mcps.py --authorization-env INTRANET_MCP_AUTHORIZATION --apply
```

数据库保存 `header_env_refs_json={"Authorization":"INTRANET_MCP_AUTHORIZATION"}`，不保存 header 值。
HTTP MCP 服务通过 `MCP_PLATFORM_DATA_TOKEN` 调用平台数据 API，平台校验 `PLATFORM_DATA_API_TOKEN`。
这是与 `MCP_HTTP_TOKEN` 独立的凭据；数据 API 始终要求认证并拒绝带 Origin 的请求。
MCP 配置及进程环境不提供数据库凭据。HTTP 数据客户端禁用重定向，不向其他地址转发凭据。
配置 token 后，所有三个 MCP endpoint 的 POST/GET/DELETE 都校验 Bearer header。
带 Origin 的请求仅接受 `MCP_HTTP_ALLOWED_ORIGINS` 中的精确值，默认拒绝所有带 Origin 的请求；
后端 Java Client 不发送 Origin，不受此限制。没有开放浏览器 CORS。
health/info 由部署网络控制访问，不要求 MCP token。

这个共享 token 表示平台到工具服务的身份，当前不提供按用户或 Agent 的服务端授权。
平台仍按服务级白名单和 Agent 白名单过滤注册给模型的工具，SKILL 不授予权限。
如果存在绕过平台的调用方，需另行在服务端接入身份和工具授权。

## 5. 并发、会话和恢复

Agent 绑定逻辑 `mcp_server_id`，不绑定物理 JVM。每次任务执行按固定绑定分别创建 Client 和 Toolkit；
多个执行共享 MCP 进程，但协议会话分开。关闭 Client 会清理对应会话，不关闭共享进程。
进入人工等待后客户端关闭，恢复时新建 MCP 会话，再使用平台保存的 Agent 检查点继续。
`Mcp-Session-Id` 与平台任务 ID 独立，当前不会自动传递 Agent/Run 身份。

此版本使用 SDK 有状态 Streamable HTTP，协议会话存在 MCP 进程内存中，目标为单个常驻实例。
进程重启会丢失 MCP 会话；正在执行的调用可能失败，平台按现有失败/重试流程处理，
不会自动重放工具调用或把检查点等同于 HTTP 会话恢复。
以后部署多个 MCP 副本，必须提供会话亲和或实现共享协议状态，不能直接采用随机轮询。

`MCP_HTTP_THREADS` 控制 MCP Tomcat 线程数；SDK 工具执行还使用自身 Reactor 调度，
Tomcat 线程数不是工具总并发的硬上限。结合平台 HTTP 线程、worker 数、平台数据库连接池与查询成本调参。
平台 Agent 等待 MCP 时，数据请求由独立 HTTP 线程处理，不在同一 Agent worker 池中排队。
平台数据 API 或 MCP 服务故障都会影响使用这些工具的任务。
`MCP_HTTP_REQUEST_TIMEOUT_SECONDS` 设置 SDK 请求超时，平台注册 `execution_timeout`
设置 Client 超时。SDK 超时不是 JDBC 查询终止保证，网络超时也不等于业务取消。
`MCP_PLATFORM_DATA_TIMEOUT_SECONDS` 设置 MCP → 平台数据请求的连接和读取超时，默认 20 秒，
应小于外层工具调用超时。客户端不会自动重试或使用本地数据库回退；金额反序列化为 BigDecimal。
网关需支持长连接、关闭 SSE 缓冲，并协调请求和空闲超时。

## 6. 验证

`mvn verify` 包含真实 HTTP/SDK 集成测试：三个 endpoint 的工具隔离、业务查询和模拟提示、
12 个独立 Client 并发、客户端关闭后的服务存活、平台工厂的独立白名单、Bearer/Origin 校验、
MCP 上下文不含 DataSource/JdbcTemplate/业务 Service/Repository、全部十项工具经过平台 HTTP 数据 API、
金额精度、上游认证/网络失败及健康检查，以及原 stdio 协议回归。临时 H2 只连接测试平台上下文。

历史 stdio 入口保留协议和命令格式，也使用同一 HTTP 数据适配器，不直连数据库。
平台工厂识别内置业务 mode，忽略旧快照中的 TIDB 变量引用，并向子进程注入当前平台数据 API 地址
和凭据；优先使用平台环境的 `MCP_PLATFORM_BASE_URL`，否则使用平台监听地址和端口。
历史快照不重写。直接运行旧 mode 或独立核验脚本时，需要可用的平台数据 API 和 `.env.mcp.local`。
SDK stdio 子进程的通用环境继承仍属于现有生产隔离待完善项，部署环境不要注入无关密钥。

目标 TiDB 验收需要记录三个平台连接测试结果，并创建一个新任务验证其 MCP 快照为 HTTP，
再执行真实业务查询和人工暂停/恢复。H2 测试不代替目标 TiDB、模型和历史任务验收。
