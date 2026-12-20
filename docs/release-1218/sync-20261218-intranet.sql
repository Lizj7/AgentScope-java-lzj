-- ============================================================================
-- docs/release-1218/sync-20261218-intranet.sql
-- 分支：sync/20261218（对应日期 2026-12-18）
-- 适用版本：1218 内网大版本（基线 commit 5538780）之后的运行时治理与缺陷修复升级
--
-- 本次内网执行清单汇总（严格按顺序执行）：
--   1. 【必执行 DDL / 部署前】jng_agent_stage_result.content_markdown 由 TEXT（64KB）
--      扩容至 MEDIUMTEXT（16MB），解决阶段二/三产物 JSON 水合落库超长截断报错。
--   2. 【必执行 DDL / 部署前 / V0014】scripts/sql/migrations/V0014__async_service_job.sql：
--      更新 jng_agent_session.status 注释（增加 waiting_async_job）、写入 jng_runtime_lock
--      哨兵行（async_job_dispatch / async_job_recovery）并新建 jng_async_service_job 表。
--   3. 【必执行 DDL / 部署前 / V0015】scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql：
--      bsg_news_patrol_customers 新增可空列 relation_desc varchar(255) 与 conduction_path varchar(1000)，
--      支撑排查报告 PDF（10 列）与排查名单 Excel（11 列）展示关联关系及传导路径。
--   4. 【部署新版后端与前端】（后端含阶段四异步排查 Service、受控工具与 platform.screening.* 配置；
--      前端含 waiting_async_job 轮询与实时步骤进度展示；独立 MCP risk-news-mcp 同步发版）。
--   5. 【独立可回滚种子 / 发版后执行】scripts/sql/intranet_seed_stage4_service_v2.sql：
--      独立新增「舆情风险排查（阶段四Service化）」（agent-risk-patrol-analyst-v2）及 v2 总控/阶段四 SKILL，
--      已有旧版 v2 也须重跑新版种子，5 条绑定切换至 version_no = 2，原 v1 不变。
--   6. 【按需执行 DML】若只读核查发现阶段二 risk-event-analyze 缺失
--      scripts/validate_output.py（sast-event-valid-py-v1），按第四节方式 A（推荐）或方式 B 补齐。
--
-- 执行前必读：
--   1. 本脚本不创建数据库，请先显式切换目标库（如：USE riskagent; 或 USE agentscope_platform;）。
--   2. 执行 DDL 前请先完成目标表备份或记录表结构与行数；禁止删表重建。
--   3. 须先完成第二节全部 DDL（2.1 -> 2.2 V0014 -> 2.3 V0015），再部署新版后端与前端，
--      最后再执行独立种子脚本 scripts/sql/intranet_seed_stage4_service_v2.sql。
--   4. TiDB DDL 不属于业务事务；如执行中断，请先执行 SHOW CREATE TABLE
--      核对实际列类型与表结构后再决定是否重跑，切勿盲目重复执行。
-- ============================================================================


-- ============================================================================
-- 一、上线前必跑只读核查（零写入）
-- ============================================================================

-- 1.1 核查 jng_agent_stage_result.content_markdown 当前列类型与总行数
SELECT
    TABLE_SCHEMA,
    TABLE_NAME,
    COLUMN_NAME,
    COLUMN_TYPE,
    IS_NULLABLE,
    COLUMN_COMMENT
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'jng_agent_stage_result'
  AND COLUMN_NAME = 'content_markdown';

SELECT COUNT(*) AS stage_result_row_count
FROM `jng_agent_stage_result`;

-- 1.2 核查 risk-patrol-analyst 当前绑定 SKILL 的 scripts/validate_output.py 是否齐全
SELECT
    s.name AS skill_name,
    sv.id AS skill_version_id,
    sv.version_no,
    SUM(CASE WHEN sa.relative_path = 'scripts/validate_output.py' THEN 1 ELSE 0 END) AS validate_script_count,
    COUNT(sa.id) AS total_asset_count
FROM pmg_agent a
JOIN pmg_agent_skill_binding b ON b.agent_id = a.id AND b.enabled = 1
JOIN pmg_skill_version sv ON sv.id = b.skill_version_id
JOIN pmg_skill s ON s.id = sv.skill_id
LEFT JOIN pmg_skill_asset sa ON sa.skill_version_id = sv.id
WHERE a.name = 'risk-patrol-analyst'
  AND s.name IN ('risk-event-analyze', 'risk-transmission-analysis')
GROUP BY s.name, sv.id, sv.version_no;

-- 1.3 核查 V0014 前置状态：jng_agent_session.status 列定义、jng_runtime_lock 现有哨兵及 jng_async_service_job 是否已存在
SELECT
    TABLE_SCHEMA,
    TABLE_NAME,
    COLUMN_NAME,
    COLUMN_TYPE,
    IS_NULLABLE,
    COLUMN_COMMENT
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'jng_agent_session'
  AND COLUMN_NAME = 'status';

SELECT `lock_key`, `owner_instance`, `updated_at`
FROM `jng_runtime_lock`
ORDER BY `lock_key`;

SELECT TABLE_NAME
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'jng_async_service_job';

-- 1.4 核查 bsg_news_patrol_customers 当前结构、目标列是否已存在及存量总行数（V0015 前置核查）
SHOW CREATE TABLE `bsg_news_patrol_customers`;

SELECT
    TABLE_SCHEMA,
    TABLE_NAME,
    COLUMN_NAME,
    COLUMN_TYPE,
    IS_NULLABLE,
    COLUMN_COMMENT
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'bsg_news_patrol_customers'
  AND COLUMN_NAME IN ('relation_desc', 'conduction_path');

SELECT COUNT(*) AS patrol_customers_row_count
FROM `bsg_news_patrol_customers`;


-- ============================================================================
-- 二、必执行表结构变更（DDL，部署新版后端前执行）
-- ============================================================================
-- 变更目的：
--   阶段三传导分析产物 work/transmission_output.json 体积可达 128KB+，
--   PublishStageResult 水合完整 JSON 至 content_markdown 时超出 TEXT（65,535 字节）上限。
--   扩容为 MEDIUMTEXT（16MB，与 bsg_news_analysis_report.report_markdown 对齐），
--   保留全部既有数据、主键、索引与外键（幂等可重入）。
--   同步已写入全量 scripts/sql/tidb_schema.sql 与 scripts/sql/intranet_schema_upgrade.sql。
-- ============================================================================

ALTER TABLE `jng_agent_stage_result`
    MODIFY COLUMN `content_markdown` mediumtext NOT NULL COMMENT '阶段报告 Markdown 正文';

-- 执行后复核（预期 COLUMN_TYPE = mediumtext，行数与 1.1 一致，主键/唯一索引不变）：
SHOW CREATE TABLE `jng_agent_stage_result`;

SELECT
    TABLE_SCHEMA,
    TABLE_NAME,
    COLUMN_NAME,
    COLUMN_TYPE,
    IS_NULLABLE,
    COLUMN_COMMENT
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'jng_agent_stage_result'
  AND COLUMN_NAME = 'content_markdown';

SELECT COUNT(*) AS stage_result_row_count_after
FROM `jng_agent_stage_result`;


-- 2.2 V0014：外部异步服务作业表及多副本锁哨兵（阶段四 Service 化 M1）
-- 变更目的：
--   对应迁移 scripts/sql/migrations/V0014__async_service_job.sql。
--   1) 补充 jng_agent_session.status 的 waiting_async_job 状态注释（保持 varchar(24) NOT NULL 不变）；
--   2) 在 jng_runtime_lock 幂等写入 async_job_dispatch 与 async_job_recovery 两个分布式锁哨兵；
--   3) 新建 jng_async_service_job 表持久化异步外部服务作业流水、进度、SHA-256 与挂起检查点。
--   同步已写入全量 scripts/sql/tidb_schema.sql 与 scripts/sql/intranet_schema_upgrade.sql。
ALTER TABLE `jng_agent_session`
    MODIFY COLUMN `status` varchar(24) NOT NULL COMMENT '对象状态：queued/running/waiting_human/waiting_async_job/succeeded/failed/stopped/cancelled';

INSERT IGNORE INTO `jng_runtime_lock` (`lock_key`, `owner_instance`) VALUES
    ('async_job_dispatch', 'init'),
    ('async_job_recovery', 'init');

CREATE TABLE IF NOT EXISTS `jng_async_service_job` (
    `id` varchar(36) NOT NULL COMMENT 'ajob-yyyyMMdd-xxxxxxxxxxxx',
    `session_id` varchar(36) NOT NULL,
    `run_id` varchar(36) NOT NULL COMMENT '发起外部调用的运行',
    `resume_run_id` varchar(36) DEFAULT NULL COMMENT '最近一次消费结果的恢复运行',
    `reply_id` varchar(64) NOT NULL,
    `tool_call_id` varchar(64) NOT NULL,
    `tool_name` varchar(128) NOT NULL,
    `status` varchar(24) NOT NULL COMMENT 'queued/running/completed/failed/cancelled',
    `request_json` json NOT NULL,
    `progress_json` json DEFAULT NULL,
    `result_summary_json` json DEFAULT NULL,
    `result_file_ref` varchar(500) DEFAULT NULL,
    `result_sha256` varchar(64) DEFAULT NULL,
    `error_message` text DEFAULT NULL,
    `checkpoint_state_json` json DEFAULT NULL,
    `checkpoint_workflow_state_json` json DEFAULT NULL,
    `checkpoint_current_stage` varchar(128) DEFAULT NULL,
    `owner_instance` varchar(128) DEFAULT NULL COMMENT '每次认领使用唯一实例令牌',
    `lease_until` datetime DEFAULT NULL,
    `started_at` datetime DEFAULT NULL,
    `finished_at` datetime DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
    UNIQUE KEY `uq_jng_async_job_tool_call` (`tool_call_id`),
    KEY `idx_jng_async_job_session` (`session_id`, `created_at`),
    KEY `idx_jng_async_job_status_lease` (`status`, `lease_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='外部异步服务作业及恢复检查点';

-- 执行后复核（预期 jng_async_service_job 共 23 列、4 个索引；jng_runtime_lock 含 async_job_dispatch/recovery）：
SHOW CREATE TABLE `jng_async_service_job`;
SELECT `lock_key`, `owner_instance`, `updated_at` FROM `jng_runtime_lock` ORDER BY `lock_key`;


-- 2.3 V0015：bsg_news_patrol_customers 新增关联关系与传导路径列
-- 变更目的：
--   对应迁移 scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql。
--   为排查名单表增加可空列 relation_desc（PDF 与 Excel 导出）和 conduction_path（仅 Excel 导出），
--   不修改报表表结构、主键、唯一约束、索引和外键，历史行保留 NULL（展示空值使用 '-'）。
--   同步已写入全量 scripts/sql/tidb_schema.sql 与 scripts/sql/intranet_schema_upgrade.sql。
--   部署顺序：先执行 2.1 -> 2.2 V0014 -> 2.3 V0015 -> 部署新版后端与前端 -> 执行第三节独立 v2 种子 SQL。
ALTER TABLE `bsg_news_patrol_customers`
    ADD COLUMN IF NOT EXISTS `relation_desc` varchar(255) DEFAULT NULL COMMENT '关联关系（如：XX公司的上游供应商/控股子公司）',
    ADD COLUMN IF NOT EXISTS `conduction_path` varchar(1000) DEFAULT NULL COMMENT '风险传导路径（该企业对应的完整传导链）';

-- 执行后复核（预期仅新增两列、历史行新列为 NULL、行数与 1.4 一致、原有索引及外键不变）：
SHOW CREATE TABLE `bsg_news_patrol_customers`;

SELECT
    TABLE_SCHEMA,
    TABLE_NAME,
    COLUMN_NAME,
    COLUMN_TYPE,
    IS_NULLABLE,
    COLUMN_COMMENT
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'bsg_news_patrol_customers'
  AND COLUMN_NAME IN ('relation_desc', 'conduction_path');

SELECT COUNT(*) AS patrol_customers_row_count_after
FROM `bsg_news_patrol_customers`;


-- ============================================================================
-- 三、发版后执行——导入独立可回滚 v2 舆情智能体与 v2 SKILL（不影响原 v1）
-- ============================================================================
-- 请在【完成全部后端副本、前端与独立 MCP 升级之后】执行独立幂等脚本：
--   scripts/sql/intranet_seed_stage4_service_v2.sql
--
-- 说明：
--   - Item 8 不新增 DDL。新装与旧版 v2 升级均执行新版种子，使用同一连接。
--   - 先按 intranet-sql-checklist.sql 第 1.7 节核对版本号 2 无冲突和初始资产完整性。
--   - 执行后应返回 patrol_r2_ready = 1。核对 agent-risk-patrol-analyst-v2 的 5 个固定绑定
--     均为 version_no = 2，事件理解与传导分析资产分别为 5、10 项，正文校验通过。
--   - 阶段一核验来源，阶段二按需补核，阶段四仍依次使用 ExecuteCustomerScreening 和 SavePatrolReport。
--   - v2 仅绑定 risk-common-mcp 的 ["bd_search"]，权限层彻底移除旧阶段四 6 个业务 MCP 工具；
--   - 原 v1 舆情智能体（agent-risk-patrol-analyst）及全部 v1 SKILL 零改动，随时可切回 v1 回滚。
-- ============================================================================

-- 导入后核验 v1 与 v2 智能体、SKILL 绑定及 MCP 白名单对照（只读）：
SELECT id, name, model_name, temperature, max_iterations, status
FROM `pmg_agent`
WHERE id IN ('agent-risk-patrol-analyst', 'agent-risk-patrol-analyst-v2')
ORDER BY id;

SELECT a.id AS agent_id, a.name AS agent_name, b.binding_role, s.name AS skill_name, sv.id AS skill_version_id, sv.version_no
FROM `pmg_agent` a
JOIN `pmg_agent_skill_binding` b ON b.agent_id = a.id AND b.enabled = 1
JOIN `pmg_skill` s ON s.id = b.skill_id
JOIN `pmg_skill_version` sv ON sv.id = b.skill_version_id
WHERE a.id IN ('agent-risk-patrol-analyst', 'agent-risk-patrol-analyst-v2')
ORDER BY a.id, b.binding_role DESC, s.name;

SELECT a.id AS agent_id, a.name AS agent_name, m.name AS mcp_name, bm.tool_allowlist_json
FROM `pmg_agent` a
JOIN `pmg_agent_mcp_binding` bm ON bm.agent_id = a.id AND bm.enabled = 1
JOIN `pmg_mcp_server` m ON m.id = bm.mcp_server_id
WHERE a.id IN ('agent-risk-patrol-analyst', 'agent-risk-patrol-analyst-v2')
ORDER BY a.id, m.name;


-- ============================================================================
-- 四、按需执行——阶段二缺失 scripts/validate_output.py 资产补齐
-- ============================================================================
-- 若 1.2 查询显示 risk-event-analyze 的 validate_script_count = 0，必须补齐：
--   - 方式 A（推荐，遵循已发布 SKILL 不可变规范）：
--       在 SKILL 工作台基于当前 risk-event-analyze 版本克隆草稿新版本，
--       上传 docs/release-1218/risk-event-analyze-validate_output.py 为 scripts/validate_output.py
--       （size_bytes = 11756, sha256 = e4e96fbfdf9077d639d708d8d83573d5cc6feadcac06203dc50a64136161df02），
--       发布后将 agent-risk-patrol-analyst 绑定切换至新版本。
--   - 方式 B（仅限确认当前绑定仍为初始漏导版本 sver-event-anayalize-v1 且经 DBA 审批）：
--       打开同目录 docs/release-1218/intranet-sql-checklist.sql 第二节，
--       取消 INSERT INTO `pmg_skill_asset` 语句注释后执行并复核。
-- ============================================================================


-- ============================================================================
-- 五、上线后回归核验 SQL（跑通一笔 v2 舆情排查任务后执行）
-- ============================================================================

-- 5.1 核查目标会话各阶段产物大小与状态（替换 <替换为内网session_id>）
SELECT
    sequence_no,
    stage_code,
    stage_name,
    status,
    OCTET_LENGTH(content_markdown) AS content_markdown_bytes,
    CHAR_LENGTH(content_markdown) AS content_markdown_chars,
    created_at
FROM `jng_agent_stage_result`
WHERE session_id = '<替换为内网session_id>'
ORDER BY sequence_no;

-- 5.2 核查目标会话异步排查作业流水（V0014 / M1-M2，替换 <替换为内网session_id>）
SELECT
    id,
    run_id,
    resume_run_id,
    tool_name,
    status,
    progress_json,
    result_file_ref,
    result_sha256,
    error_message,
    started_at,
    finished_at
FROM `jng_async_service_job`
WHERE session_id = '<替换为内网session_id>'
ORDER BY created_at;

-- 5.3 核查目标运行关键审计事件（含阶段四异步作业事件，替换 <替换为内网run_id>）
SELECT
    sequence_no,
    event_type,
    created_at,
    payload_json
FROM `jng_agent_run_event`
WHERE run_id = '<替换为内网run_id>'
  AND event_type IN (
      'WORKFLOW_GATE_REJECTED',
      'SKILL_ASSET_CHECK_FAILED',
      'SANDBOX_SCRIPT_GUARD_BLOCKED',
      'WORKFLOW_GUARD_CONTINUATION',
      'ASYNC_SERVICE_DISPATCHED',
      'ASYNC_SERVICE_PROGRESS',
      'ASYNC_SERVICE_COMPLETED',
      'ASYNC_SERVICE_FAILED',
      'MODEL_CALL_END',
      'CONTEXT_COMPACTED',
      'RUN_ERROR'
  )
ORDER BY sequence_no;

-- 5.4 核查新生成排查名单的关联关系与传导路径落库情况（替换 <替换为内网report_uid>）
SELECT
    id,
    customer_code,
    customer_name,
    conduction_type,
    relation_desc,
    conduction_path
FROM `bsg_news_patrol_customers`
WHERE uid = '<替换为内网report_uid>'
ORDER BY id;
