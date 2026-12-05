-- ============================================================================
-- V0013__supervisor_architecture.sql
-- 目标：主子智能体（Super-Agent / Claw 模式）架构增量表结构演进
-- 适用数据库：TiDB（agentscope_platform / riskagent）
-- 执行顺序：在 V0012 及既有内网 jng_* 基础表之后执行；不删除、不重建历史表
-- 注意：TiDB DDL 不属于业务事务，失败后请先 SHOW CREATE TABLE 核对实际结构再恢复
-- ============================================================================

-- 1. jng_chat_conversation：扩展工作区生命周期状态与操作员索引（oper_no 已存在）
ALTER TABLE `jng_chat_conversation`
  ADD COLUMN IF NOT EXISTS `workspace_status` varchar(24) NOT NULL DEFAULT 'active' COMMENT '对话工作区状态：active/cleaning/cleaned',
  ADD COLUMN IF NOT EXISTS `workspace_updated_at` datetime DEFAULT NULL COMMENT '对话工作区最近变更时间 UTC';

CREATE INDEX IF NOT EXISTS `idx_jng_chat_conv_oper_no` ON `jng_chat_conversation` (`oper_no`);

-- 2. jng_agent_session：扩展所属对话/消息、单轮多任务幂等、优先级排队与存储模式
-- TiDB 约束：新增列与基于新列的索引须拆分为独立 DDL 语句
ALTER TABLE `jng_agent_session`
  ADD COLUMN IF NOT EXISTS `conversation_id` varchar(36) DEFAULT NULL COMMENT '所属对话会话主键（jng_chat_conversation.id）',
  ADD COLUMN IF NOT EXISTS `chat_message_id` varchar(36) DEFAULT NULL COMMENT '触发派发的助手消息主键（jng_chat_message.id）',
  ADD COLUMN IF NOT EXISTS `dispatch_request_id` varchar(36) DEFAULT NULL COMMENT '本轮派发请求主键（与 dispatch_seq 组成单轮多任务幂等键）',
  ADD COLUMN IF NOT EXISTS `dispatch_seq` int(11) DEFAULT NULL COMMENT '同一请求内派发序号（从 1 开始）',
  ADD COLUMN IF NOT EXISTS `priority` int(11) NOT NULL DEFAULT 0 COMMENT '调度优先级：普通任务 0，人工审核恢复 10',
  ADD COLUMN IF NOT EXISTS `queued_at` datetime DEFAULT NULL COMMENT '进入 queued 排队队列时间 UTC',
  ADD COLUMN IF NOT EXISTS `storage_mode` varchar(32) NOT NULL DEFAULT 'nas_task_workspace' COMMENT '工作区存储模式：nas_task_workspace/legacy_run_dir';

CREATE UNIQUE INDEX IF NOT EXISTS `uq_jng_session_dispatch`
  ON `jng_agent_session` (`conversation_id`, `dispatch_request_id`, `dispatch_seq`);
CREATE INDEX IF NOT EXISTS `idx_jng_session_conv_status`
  ON `jng_agent_session` (`conversation_id`, `status`);
CREATE INDEX IF NOT EXISTS `idx_jng_session_oper_status`
  ON `jng_agent_session` (`oper_no`, `status`);
CREATE INDEX IF NOT EXISTS `idx_jng_session_queue`
  ON `jng_agent_session` (`status`, `priority`, `queued_at`);

-- 3. jng_chat_message_task：单条主智能体助手消息挂载 1~N 个并发子任务（兼容历史 task_session_id）
CREATE TABLE IF NOT EXISTS `jng_chat_message_task` (
  `id` varchar(36) NOT NULL COMMENT '关联记录主键',
  `conversation_id` varchar(36) NOT NULL COMMENT '所属对话会话主键',
  `chat_message_id` varchar(36) NOT NULL COMMENT '所属助手消息主键',
  `task_session_id` varchar(36) NOT NULL COMMENT '关联的子智能体任务会话主键',
  `agent_id` varchar(36) NOT NULL COMMENT '目标子智能体主键',
  `dispatch_seq` int(11) NOT NULL DEFAULT 1 COMMENT '同条消息内子任务派发序号',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间 UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_cmt_msg_task` (`chat_message_id`, `task_session_id`),
  KEY `idx_jng_cmt_conv` (`conversation_id`),
  KEY `idx_jng_cmt_msg_seq` (`chat_message_id`, `dispatch_seq`),
  KEY `idx_jng_cmt_task` (`task_session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='聊天消息与多并发子智能体任务关联表';

-- 4. jng_task_artifact：子任务受控归档产物登记表（供主智能体按归属权安全检索与读取）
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
  `size_bytes` bigint(20) NOT NULL DEFAULT 0 COMMENT '文件字节大小',
  `summary_text` text DEFAULT NULL COMMENT '产物核心摘要（供主智能体快速读取）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '归档时间 UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_jng_art_conv` (`conversation_id`, `created_at`),
  KEY `idx_jng_art_task` (`task_session_id`, `created_at`),
  KEY `idx_jng_art_oper` (`oper_no`, `conversation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体任务受控归档产物索引表';

-- 5. 存量数据回填：将历史 jng_chat_message.task_session_id 补齐到 jng_agent_session.conversation_id（幂等）
UPDATE `jng_agent_session` s
  JOIN `jng_chat_message` m ON m.task_session_id = s.id
SET s.conversation_id = m.conversation_id,
    s.chat_message_id = m.id
WHERE s.conversation_id IS NULL;
