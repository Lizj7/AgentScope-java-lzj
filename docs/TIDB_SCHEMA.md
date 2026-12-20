# TiDB 结构变更说明

## 一、TiDB 异步外部服务作业（M1 / V0014）

平台复用 `agentscope_platform`。全量结构以 [tidb_schema.sql](../scripts/sql/tidb_schema.sql) 为准。历史迁移已在基线合并，最后的编号为 `V0013__supervisor_architecture.sql`。M1 不改变工作流 YAML、SKILL 种子或人工交互表。

### 手工部署

1. 核对目标环境、备份和既有迁移记录。升级前需已有 V0013 及合并版运行时结构，包括 `jng_runtime_lock`、会话 priority、queued_at、conversation_id、sandbox_id、工作流快照和任务调度索引。缺少这些字段的早期环境需先按基线升级。
2. 新环境执行全量结构即可。已有环境在部署 M1 后端之前手工执行 [V0014](../scripts/sql/migrations/V0014__async_service_job.sql)。不要让旧副本消费新版本的恢复队列，先完成所有副本升级再启用声明异步工具的编排。
3. 用 `SHOW CREATE TABLE`、`SHOW INDEX`、`information_schema.KEY_COLUMN_USAGE` 和行数核对三张表。会话状态列仅修改注释，保持 varchar(24) NOT NULL、原数据、索引和外键。锁表增加两个哨兵，重复 INSERT IGNORE 不覆盖 owner。新作业表初始为空，23 列、四个索引、无物理外键。若同名表已存在，必须逐列比对，IF NOT EXISTS 不会修复旧结构。
4. TiDB DDL 独立提交。失败时先核实注释、哨兵与表结构，只补缺失的步骤。回滚后端前停止接收新作业并排空挂起、恢复队列，保留已存在的业务数据与审计，不删除作业表。各环境独立核对执行记录，应用启动不执行 DDL。

### 表和状态

- `jng_agent_session.status = waiting_async_job` 表示任务仍活跃，释放模型并发槽位，无未读提示。停止会话同事务取消排队中或运行中的作业。作业成功后会话重新进入 queued，priority 为 10。
- `jng_runtime_lock` 的 `async_job_dispatch` 和 `async_job_recovery` 两个哨兵用于串行认领和超时回收。外部请求在事务外执行。
- `jng_agent_run` 保留发起运行。完成后新增 `async_job_resume` 运行，原始调用的响应作为 SUCCESS 工具结果回填。恢复失败可重放已完成结果。
- `jng_agent_run_event` 在原运行下按序追加 ASYNC_SERVICE_DISPATCHED、ASYNC_SERVICE_PROGRESS、ASYNC_SERVICE_COMPLETED 和 ASYNC_SERVICE_FAILED 事件。

#### jng_async_service_job

| 字段 | 含义 |
| --- | --- |
| id | 聚簇主键，ajob-yyyyMMdd-xxxxxxxxxxxx |
| session_id、run_id、resume_run_id | 所属会话、原运行、最近恢复运行，挂起时恢复运行为空 |
| reply_id、tool_call_id、tool_name | SDK 回复与调用关联，调用 ID 全表唯一 |
| request_json | 原始工具入参，失败重试复用 |
| status、progress_json | queued、running、completed、failed 或 cancelled。进度含 step、completed、total、message |
| result_summary_json、result_file_ref、result_sha256 | 可空摘要、相对于任务 work 目录的结果引用、文件摘要。工具回执含 job_id、summary_json、result_file_ref、result_sha256 |
| error_message | 失败类别，禁止包含未脱敏外部请求或凭据 |
| checkpoint_state_json、checkpoint_workflow_state_json、checkpoint_current_stage | 首次挂起时的 SDK 状态、工作流状态及当前阶段备份 |
| owner_instance、lease_until | 每次认领唯一的实例及尝试令牌，租约使用数据库时钟 |
| started_at、finished_at、created_at、updated_at | 当前尝试起止时间与流水创建、更新时间 |

除主键外，`uq_jng_async_job_tool_call(tool_call_id)` 保证一次调用只有一条流水，`idx_jng_async_job_session(session_id, created_at)` 用于回查，`idx_jng_async_job_status_lease(status, lease_until)` 用于调度和过期回收。

### 处理器契约

注册 AsyncServiceJobHandler Bean 后，只有固定工作流的 exit_requires.tools 中声明同名工具才会挂载。同步扩展使用 ControlledToolProvider。每个检查点仅支持一个外部调用。处理器须按 jobId 保证外部副作用幂等，设置远程超时，分步检查 isCancelled 并响应线程中断。租约丢失后本地结果会被拒绝，远端已经产生的副作用不能由平台自动撤销。

`platform.async-job-core-pool-size` 和 `platform.async-job-max-pool-size` 默认为 4 和 8。外部线程池没有等待队列，满载时退回数据库。每 3 秒兜底调度，每秒检测取消，租期复用 platform.runtime-lease-seconds。过期后标记失败，用户重试才重新提交处理器。恢复默认使用只读本地文件工具。当前或后续可达阶段声明 execute、write_file、edit_file 时保留容器。若脚本要求仅存在于技能正文，处理器须覆盖 requiresSandboxOnResume 并返回 true。工作区需在各副本间共享。

---

## 二、排查名单结构变更（V0015）

本次变更只扩展 `bsg_news_patrol_customers`。报表表结构、主键、唯一约束、索引和外键均保持不变。推送人取自 `jng_agent_session.oper_no`，生成报告时查询姓名。查询失败或无姓名时显示有效工号，空工号或 `default` 使用 `platform.pdf.default-pusher`，未配置时显示 `-`。

| 数据库列 | news_save_data 客户字段 | 类型 | 导出 |
| --- | --- | --- | --- |
| `relation_desc` | `relationDesc` | varchar(255) DEFAULT NULL | PDF 和 Excel 的关联关系 |
| `conduction_path` | `conductionPath` | varchar(1000) DEFAULT NULL | 仅 Excel 的传导路径 |

两项均可省略。写入时去掉首尾空白，空白写入 NULL，超长按 Unicode 码点截断。历史记录不回填，展示空值时使用 `-`。上游提供模拟关系时应保留模拟来源标记及可见提示。

### 手工部署

1. 备份并确认目标库。空库使用 [全量结构](../scripts/sql/tidb_schema.sql)。已有名单表的库先执行 `SHOW CREATE TABLE bsg_news_patrol_customers`，记录行数、索引和外键，核对两列是否已有同名不同定义。
2. 已完成前序升级的库在部署读取新列的排查报告后端前，手工执行 [V0015](../scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql)。符合[内网整包升级](../scripts/sql/intranet_schema_upgrade.sql)基线的库可改用整包脚本，已含 V0015。TiDB DDL 独立提交，中断后核对实际结构再继续。
3. 复核建表语句和行数，确认仅新增两列、历史行新列为 NULL，原有索引及外键不变。先部署支持 V0015 的平台后端，再部署声明两个可选字段的独立 MCP。旧请求仍然有效，已有 NAS 归档不重写。
