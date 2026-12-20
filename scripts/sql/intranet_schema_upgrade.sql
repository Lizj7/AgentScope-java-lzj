-- ============================================================================
-- intranet_schema_upgrade.sql
-- 目标：将内网 riskagent（30 张基线表）一次性升级至当前主子智能体（Super-Agent / Claw）+ 阶段四 Service 化多副本版本（34 张表）
-- 整合范围：
--   - V0013__supervisor_architecture.sql（主子智能体调度、多任务关联、受控归档产物、工作区状态与会话归档/未读提醒）
--   - V0014__async_service_job.sql（外部异步服务作业表 jng_async_service_job、jng_runtime_lock 异步调度/回收哨兵、jng_agent_session.status 含 waiting_async_job 注释）
--   - V0015__patrol_customer_relation_and_path.sql（排查名单关联关系及传导路径，要求已有 bsg_news_patrol_customers）
--   - 多副本纯 TiDB 分布式控制（jng_runtime_lock 全局行锁表、jng_agent_session.sandbox_id 容器追踪列）
--
-- 适用基线结构：
--   内网 risk-agent 库当前 30 张表（以 scripts/sql/intranet-risk-agent/{bsg,jng,pmg}/*建表*.sql 为准）
--   已包含内网扩展列：jng_chat_conversation.{oper_no,node_no,read_status}、
--   jng_agent_session.{oper_no,node_no}、pmg_agent.{oper_no,role_no}、
--   pmg_skill.{oper_no,role_no}、jng_agent_run_event.stage_result_id。
--
-- 执行顺序与注意事项：
--   1. 执行前务必完成目标 TiDB 库全量备份（逻辑备份或快照），严禁删表重建。
--   2. 在部署新版后端（支持主子智能体、会话归档与未读提醒）之前执行本脚本。
--   3. TiDB DDL 不属于业务事务，且支持 IF NOT EXISTS 幂等语法；若某步中断，请先执行
--      SHOW CREATE TABLE 核对实际结构，再继续执行未完成语句，勿盲目重复建索引。
--   4. TiDB 约束：新增列与基于新列的索引已拆分为独立 DDL 语句。
--   5. 本脚本不创建数据库，请先显式切换目标库（例如：USE riskagent; 或 USE agentscope_platform;）。
-- ============================================================================


-- ============================================================================
-- 一、表结构增量变更（DDL）
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. jng_chat_conversation：
--    - 新增对话工作区生命周期状态字段（workspace_status / workspace_updated_at）
--    - 新增会话归档与最后查看时间字段（is_archived / archived_at / last_viewed_at）
--    - 校正 read_status 默认值由 1 改为 0（默认已读，仅在后台子任务完成/失败/待人工确认时置 1）
--    - 新增按操作员及“操作员 + 归档状态 + 更新时间”复合索引
-- ----------------------------------------------------------------------------
ALTER TABLE `jng_chat_conversation`
    ADD COLUMN IF NOT EXISTS `workspace_status` varchar(24) NOT NULL DEFAULT 'active' COMMENT '对话工作区状态：active/cleaning/cleaned',
    ADD COLUMN IF NOT EXISTS `workspace_updated_at` datetime DEFAULT NULL COMMENT '对话工作区最近变更时间 UTC',
    ADD COLUMN IF NOT EXISTS `is_archived` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已归档：0-正常，1-已归档',
    ADD COLUMN IF NOT EXISTS `archived_at` datetime DEFAULT NULL COMMENT '归档时间',
    ADD COLUMN IF NOT EXISTS `last_viewed_at` datetime DEFAULT NULL COMMENT '用户最后查看会话详情时间';

ALTER TABLE `jng_chat_conversation`
    MODIFY COLUMN `read_status` tinyint(1) NOT NULL DEFAULT '0' COMMENT '阅读状态：0-已读，1-有未读任务结果提醒';

CREATE INDEX IF NOT EXISTS `idx_jng_chat_conv_oper_no`
    ON `jng_chat_conversation` (`oper_no`);

CREATE INDEX IF NOT EXISTS `idx_jng_chat_conv_oper_arch_upd`
    ON `jng_chat_conversation` (`oper_no`, `is_archived`, `updated_at`);


-- ----------------------------------------------------------------------------
-- 2. jng_agent_session：
--    - 新增所属对话与助手消息关联字段（conversation_id / chat_message_id）
--    - 新增单轮多任务幂等派发键（dispatch_request_id / dispatch_seq）
--    - 新增三级并发排队优先级与入队时间（priority / queued_at）
--    - 新增工作区存储模式标识（storage_mode，兼容在途旧任务 legacy_run_dir）
--    - 新增幂等唯一索引与并发调度/排队查询索引
-- ----------------------------------------------------------------------------
ALTER TABLE `jng_agent_session`
    ADD COLUMN IF NOT EXISTS `conversation_id` varchar(36) DEFAULT NULL COMMENT '所属对话会话主键（jng_chat_conversation.id）',
    ADD COLUMN IF NOT EXISTS `chat_message_id` varchar(36) DEFAULT NULL COMMENT '触发派发的助手消息主键（jng_chat_message.id）',
    ADD COLUMN IF NOT EXISTS `dispatch_request_id` varchar(36) DEFAULT NULL COMMENT '本轮派发请求主键（与 dispatch_seq 组成单轮多任务幂等键）',
    ADD COLUMN IF NOT EXISTS `dispatch_seq` int(11) DEFAULT NULL COMMENT '同一请求内派发序号（从 1 开始）',
    ADD COLUMN IF NOT EXISTS `priority` int(11) NOT NULL DEFAULT '0' COMMENT '调度优先级：普通任务 0，人工审核恢复 10',
    ADD COLUMN IF NOT EXISTS `queued_at` datetime DEFAULT NULL COMMENT '进入 queued 排队队列时间 UTC',
    ADD COLUMN IF NOT EXISTS `storage_mode` varchar(32) NOT NULL DEFAULT 'nas_task_workspace' COMMENT '工作区存储模式：nas_task_workspace/legacy_run_dir',
    ADD COLUMN IF NOT EXISTS `sandbox_id` varchar(128) DEFAULT NULL COMMENT '当前关联的 OpenSandbox 容器实例 ID（用于跨副本停止与僵尸清理）';

ALTER TABLE `jng_agent_session`
    MODIFY COLUMN `status` varchar(24) NOT NULL COMMENT '对象状态：queued/running/waiting_human/waiting_async_job/succeeded/failed/stopped/cancelled';

CREATE UNIQUE INDEX IF NOT EXISTS `uq_jng_session_dispatch`
    ON `jng_agent_session` (`conversation_id`, `dispatch_request_id`, `dispatch_seq`);

CREATE INDEX IF NOT EXISTS `idx_jng_session_conv_status`
    ON `jng_agent_session` (`conversation_id`, `status`);

CREATE INDEX IF NOT EXISTS `idx_jng_session_oper_status`
    ON `jng_agent_session` (`oper_no`, `status`);

CREATE INDEX IF NOT EXISTS `idx_jng_session_queue`
    ON `jng_agent_session` (`status`, `priority`, `queued_at`);

CREATE INDEX IF NOT EXISTS `idx_jng_session_sandbox`
    ON `jng_agent_session` (`sandbox_id`);


-- ----------------------------------------------------------------------------
-- 3. 新增表 jng_chat_message_task：
--    支持主智能体单条助手消息挂载 1~N 个并发子任务（同时向后兼容历史 jng_chat_message.task_session_id）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `jng_chat_message_task` (
    `id` varchar(36) NOT NULL COMMENT '关联记录主键',
    `conversation_id` varchar(36) NOT NULL COMMENT '所属对话会话主键',
    `chat_message_id` varchar(36) NOT NULL COMMENT '所属助手消息主键',
    `task_session_id` varchar(36) NOT NULL COMMENT '关联的子智能体任务会话主键',
    `agent_id` varchar(36) NOT NULL COMMENT '目标子智能体主键',
    `dispatch_seq` int(11) NOT NULL DEFAULT '1' COMMENT '同条消息内子任务派发序号',
    `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间 UTC',
    PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
    UNIQUE KEY `uq_jng_cmt_msg_task` (`chat_message_id`, `task_session_id`),
    KEY `idx_jng_cmt_conv` (`conversation_id`),
    KEY `idx_jng_cmt_msg_seq` (`chat_message_id`, `dispatch_seq`),
    KEY `idx_jng_cmt_task` (`task_session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='聊天消息与多并发子智能体任务关联表';


-- ----------------------------------------------------------------------------
-- 4. 新增表 jng_task_artifact：
--    记录子任务受控归档产物（PDF 报告/过程产物）及主智能体生成文档的元数据与归属权
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `jng_task_artifact` (
    `id` varchar(36) NOT NULL COMMENT '归档产物主键（art-yyyyMMdd-xxxxxxxxxxxx）',
    `oper_no` varchar(100) NOT NULL DEFAULT 'default' COMMENT '归属操作员编号',
    `conversation_id` varchar(36) NOT NULL COMMENT '所属对话会话主键',
    `task_session_id` varchar(36) NOT NULL COMMENT '所属子任务会话主键',
    `run_id` varchar(36) DEFAULT NULL COMMENT '产出该产物的执行记录主键',
    `stage_code` varchar(128) DEFAULT NULL COMMENT '产出该产物的工作流阶段编码',
    `artifact_type` varchar(32) NOT NULL COMMENT '产物类型：REPORT_PDF/ANALYSIS/DATA/SUPERVISOR_DOC',
    `file_name` varchar(255) NOT NULL COMMENT '归档文件名',
    `media_type` varchar(120) NOT NULL DEFAULT 'application/octet-stream' COMMENT 'MIME 类型',
    `archive_rel_path` varchar(500) NOT NULL COMMENT '相对于 NAS archives 根目录的安全相对路径',
    `sha256` varchar(64) NOT NULL DEFAULT '' COMMENT '文件 SHA-256 校验值',
    `size_bytes` bigint(20) NOT NULL DEFAULT '0' COMMENT '文件字节大小',
    `summary_text` text DEFAULT NULL COMMENT '产物核心摘要（供主智能体快速读取）',
    `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '归档时间 UTC',
    PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
    KEY `idx_jng_art_conv` (`conversation_id`, `created_at`),
    KEY `idx_jng_art_task` (`task_session_id`, `created_at`),
    KEY `idx_jng_art_oper` (`oper_no`, `conversation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体任务受控归档产物索引表';


-- ----------------------------------------------------------------------------
-- 5. 新增表 jng_runtime_lock：
--    基于 TiDB 悲观行锁（SELECT ... FOR UPDATE）实现 K8s 多副本无 Redis/MQ 全局并发调度与僵尸巡检互斥
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `jng_runtime_lock` (
    `lock_key` varchar(64) NOT NULL COMMENT '全局分布式锁键名（如 subagent_dispatch、expired_recovery）',
    `owner_instance` varchar(128) DEFAULT NULL COMMENT '最近持有锁的实例标识（主机名/Pod名）',
    `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最近加锁更新时间 UTC',
    PRIMARY KEY (`lock_key`) /*T![clustered_index] CLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='多副本运行时分布式互斥锁表（基于 TiDB 行锁 FOR UPDATE）';

INSERT IGNORE INTO `jng_runtime_lock` (`lock_key`, `owner_instance`) VALUES
    ('subagent_dispatch', 'init'),
    ('expired_recovery', 'init'),
    ('async_job_dispatch', 'init'),
    ('async_job_recovery', 'init');


-- ----------------------------------------------------------------------------
-- 6. jng_agent_stage_result：
--    - 将 content_markdown 从 text（64KB）扩容为 mediumtext（16MB），避免阶段二/三水合完整 JSON 后超长截断
-- ----------------------------------------------------------------------------
ALTER TABLE `jng_agent_stage_result`
    MODIFY COLUMN `content_markdown` mediumtext NOT NULL COMMENT '阶段报告 Markdown 正文';


-- ----------------------------------------------------------------------------
-- 7. 新增表 jng_async_service_job（V0014）：
--    持久化外部异步服务作业流水、实时进度、结果文件 SHA-256 指纹及挂起检查点，支撑多副本租约认领与超时回收
-- ----------------------------------------------------------------------------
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


-- ----------------------------------------------------------------------------
-- 8. bsg_news_patrol_customers（V0015）：
--    - 新增可选的逐户关联关系及风险传导路径列，不修改报表和历史行
-- ----------------------------------------------------------------------------
ALTER TABLE `bsg_news_patrol_customers`
    ADD COLUMN IF NOT EXISTS `relation_desc` varchar(255) DEFAULT NULL COMMENT '关联关系（如：XX公司的上游供应商/控股子公司）',
    ADD COLUMN IF NOT EXISTS `conduction_path` varchar(1000) DEFAULT NULL COMMENT '风险传导路径（该企业对应的完整传导链）';

-- ============================================================================
-- 二、存量数据回填与状态归一化（幂等 DML）
-- ============================================================================

-- 1. 将历史通过 jng_chat_message.task_session_id 关联的旧任务回填至 jng_agent_session
UPDATE `jng_agent_session` s
    JOIN `jng_chat_message` m ON m.`task_session_id` = s.`id`
SET s.`conversation_id` = m.`conversation_id`,
    s.`chat_message_id` = m.`id`
WHERE s.`conversation_id` IS NULL;

-- 2. 将存量历史会话的 read_status 归零为 0（已读），避免上线瞬间历史会话全部亮未读红点
UPDATE `jng_chat_conversation`
SET `read_status` = 0
WHERE `read_status` IS NULL OR `read_status` <> 0;


-- ============================================================================
-- 三、执行后核验参考 SQL（人工核对时按需执行）
-- ============================================================================
-- SHOW CREATE TABLE `bsg_news_patrol_customers`;
-- SHOW CREATE TABLE `jng_chat_conversation`;
-- SHOW CREATE TABLE `jng_agent_session`;
-- SHOW CREATE TABLE `jng_chat_message_task`;
-- SHOW CREATE TABLE `jng_task_artifact`;
-- SHOW CREATE TABLE `jng_runtime_lock`;
-- SHOW CREATE TABLE `jng_async_service_job`;
-- SHOW CREATE TABLE `jng_agent_stage_result`;
-- SELECT * FROM `jng_runtime_lock`;
-- SELECT COUNT(*) AS total_sessions, SUM(conversation_id IS NOT NULL) AS linked_sessions FROM `jng_agent_session`;
-- SELECT read_status, is_archived, COUNT(*) AS cnt FROM `jng_chat_conversation` GROUP BY read_status, is_archived;
