-- ============================================================================
-- docs/release-1218/sync-20261218-intranet.sql
-- 分支：sync/20261218（对应日期 2026-12-18）
-- 适用版本：1218 内网大版本（基线 commit 5538780）之后的运行时治理与缺陷修复升级
--
-- 本次内网执行清单汇总：
--   1. 【必执行 DDL】jng_agent_stage_result.content_markdown 由 TEXT（64KB）
--      扩容至 MEDIUMTEXT（16MB），解决阶段二/三产物 JSON 水合落库超长截断报错。
--   2. 【必执行 DDL / V0015】bsg_news_patrol_customers 新增可空列
--      relation_desc varchar(255) 与 conduction_path varchar(1000)，
--      支撑排查报告 PDF（10 列）与排查名单 Excel（11 列）展示关联关系及传导路径
--      （对应迁移脚本 scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql，
--      须在部署新版后端前执行）。
--   3. 【按需执行 DML】若只读核查发现阶段二 risk-event-analyze 缺失
--      scripts/validate_output.py（sast-event-valid-py-v1），按第三节方式 A（推荐）
--      或方式 B 补齐。
--
-- 执行前必读：
--   1. 本脚本不创建数据库，请先显式切换目标库（如：USE riskagent; 或 USE agentscope_platform;）。
--   2. 执行 DDL 前请先完成目标表备份或记录表结构与行数；禁止删表重建。
--   3. 应在部署本次 sync/20261218 新后端包之前执行第二节 DDL（扩容兼容旧版后端）。
--   4. TiDB DDL 不属于业务事务；如执行中断，请先执行 SHOW CREATE TABLE
--      核对实际列类型后再决定是否重跑，切勿盲目重复执行。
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

-- 1.3 核查 bsg_news_patrol_customers 当前结构、目标列是否已存在及存量总行数（V0015 前置核查）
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


-- 2.2 V0015：bsg_news_patrol_customers 新增关联关系与传导路径列
-- 变更目的：
--   对应迁移 scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql。
--   为排查名单表增加可空列 relation_desc（PDF 与 Excel 导出）和 conduction_path（仅 Excel 导出），
--   不修改报表表结构、主键、唯一约束、索引和外键，历史行保留 NULL（展示空值使用 '-'）。
--   同步已写入全量 scripts/sql/tidb_schema.sql 与 scripts/sql/intranet_schema_upgrade.sql。
--   部署顺序：先执行本 DDL -> 再部署新版平台后端 -> 最后部署声明新可选字段的独立 MCP。
ALTER TABLE `bsg_news_patrol_customers`
    ADD COLUMN IF NOT EXISTS `relation_desc` varchar(255) DEFAULT NULL COMMENT '关联关系（如：XX公司的上游供应商/控股子公司）',
    ADD COLUMN IF NOT EXISTS `conduction_path` varchar(1000) DEFAULT NULL COMMENT '风险传导路径（该企业对应的完整传导链）';

-- 执行后复核（预期仅新增两列、历史行新列为 NULL、行数与 1.3 一致、原有索引及外键不变）：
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
-- 三、按需执行——阶段二缺失 scripts/validate_output.py 资产补齐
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
-- 四、上线后回归核验 SQL（跑通一笔舆情排查任务后执行）
-- ============================================================================

-- 4.1 核查目标会话各阶段产物大小与状态（替换 <替换为内网session_id>）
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

-- 4.2 核查目标运行关键审计事件（替换 <替换为内网run_id>）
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
      'MODEL_CALL_END',
      'CONTEXT_COMPACTED',
      'RUN_ERROR'
  )
ORDER BY sequence_no;

-- 4.3 核查新生成排查名单的关联关系与传导路径落库情况（替换 <替换为内网report_uid>）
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
