# 阶段 4 业务 MCP 切换记录

> 本文保留原迁移设计。2026-10-04 已完成新客户/授信接入及旧表清理，当前结构以 `docs/TIDB_SCHEMA.md` 和 `scripts/sql/tidb_schema.sql` 为准。

阶段 4 初始版本不执行 DDL，继续复用 `agentscope_platform` 中的
`bsg_customer_relation`、`bsg_customer_exposure` 和既有 MCP 注册记录。后续关系域拆分新增了
`bsg_corporate_relation`、`bsg_business_fund_relation` 和第三条 MCP 注册记录，执行脚本见
`scripts/sql/split_relation_mcps.sql`。

切换前的回滚集成测试已确认，使用 `{python}` 的记录只有：

- `40000000-0000-0000-0000-000000000001`：`customer_relations`
- `40000000-0000-0000-0000-000000000002`：`risk_exposures`
- `40000000-0000-0000-0000-000000000003`：`business_fund_relations`

## Java 配置

构建可执行包后，将两条既有记录更新为同一 Spring Boot JAR 的 MCP 模式：

```sql
UPDATE pmg_mcp_server
SET command = '{java}',
    args_json = JSON_ARRAY(
        '-jar',
        '{application_jar}',
        '--platform.mcp-server=customer-relations'
    ),
    cwd = '{application_root}'
WHERE id = '40000000-0000-0000-0000-000000000001';

UPDATE pmg_mcp_server
SET command = '{java}',
    args_json = JSON_ARRAY(
        '-jar',
        '{application_jar}',
        '--platform.mcp-server=risk-exposures'
    ),
    cwd = '{application_root}'
WHERE id = '40000000-0000-0000-0000-000000000002';

UPDATE pmg_mcp_server
SET command = '{java}',
    args_json = JSON_ARRAY(
        '-jar',
        '{application_jar}',
        '--platform.mcp-server=business-fund-relations'
    ),
    cwd = '{application_root}'
WHERE id = '40000000-0000-0000-0000-000000000003';
```

`PLATFORM_APPLICATION_ROOT` 指向工程或部署目录，`PLATFORM_APPLICATION_JAR` 可使用相对该目录的
路径，也可使用绝对路径。默认值为：

```properties
PLATFORM_APPLICATION_ROOT=.
PLATFORM_APPLICATION_JAR=target/agentscope-platform-java-0.1.0-SNAPSHOT.jar
```

## 回退值

仅在同时回退到仍支持 Python MCP 的旧版本 Java 服务时，才能恢复以下旧配置：

```sql
UPDATE pmg_mcp_server
SET command = '{python}',
    args_json = JSON_ARRAY('-m', 'agent_platform.mcp.customer_relations'),
    cwd = '{project_root}'
WHERE id = '40000000-0000-0000-0000-000000000001';

UPDATE pmg_mcp_server
SET command = '{python}',
    args_json = JSON_ARRAY('-m', 'agent_platform.mcp.risk_exposures'),
    cwd = '{project_root}'
WHERE id = '40000000-0000-0000-0000-000000000002';
```

当前版本已删除 `{python}`、`PYTHONPATH` 和 legacy Python executable 的运行时兼容逻辑。
