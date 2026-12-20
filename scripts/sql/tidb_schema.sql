-- ============================================================================
-- tidb_schema.sql
-- 当前全量建表脚本：共 32 张表（pmg_ 9 张、jng_ 19 张、bsg_ 4 张）
-- 构成：内网 riskagent 30 张基线表 + 主子智能体架构与会话归档增量变更（2 张新表 + 2 张表列/索引扩展）
-- 用途：仅用于初始化已创建的空数据库（不自动建库）；存量内网库请执行 scripts/sql/intranet_schema_upgrade.sql。
-- 约定：所有表名严格遵守 pmg_ / jng_ / bsg_ 前缀规范；应用侧保持 spring.sql.init.mode=never。
-- ============================================================================


-- ============================================================================
-- 一、参数与配置管理表（pmg_，9 张）
-- ============================================================================

CREATE TABLE IF NOT EXISTS `pmg_skill` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `name` varchar(128) NOT NULL COMMENT '唯一内部名称',
  `display_name` varchar(160) NOT NULL COMMENT '界面显示名称',
  `description` text NOT NULL COMMENT '说明或描述',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `latest_version_id` varchar(36) DEFAULT NULL COMMENT '最新 SKILL 版本主键',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `skill_type` varchar(24) NOT NULL DEFAULT 'capability' COMMENT 'SKILL 类型：orchestrator 或 capability',
  `oper_no` varchar(100) DEFAULT NULL COMMENT '操作员编号',
  `role_no` varchar(100) DEFAULT NULL COMMENT '角色编号(可见组)',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_name` (`name`),
  KEY `idx_skill_type` (`skill_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 基本信息与最新版本指针';

CREATE TABLE IF NOT EXISTS `pmg_skill_version` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  `version_no` int NOT NULL COMMENT 'SKILL 内递增版本号',
  `markdown` text NOT NULL COMMENT '该版本 SKILL Markdown 正文',
  `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `change_note` varchar(500) NOT NULL DEFAULT '' COMMENT '版本变更说明',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_skill_version` (`skill_id`,`version_no`),
  KEY `idx_skill_id` (`skill_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='不可变 SKILL 版本正文、校验值与发布状态';

CREATE TABLE IF NOT EXISTS `pmg_skill_asset` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `skill_version_id` varchar(36) NOT NULL COMMENT '固定 SKILL 版本主键',
  `resource_type` varchar(20) NOT NULL COMMENT '资源类型，如脚本、参考资料或资产',
  `relative_path` varchar(500) NOT NULL COMMENT 'SKILL 包内资源相对路径',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `media_type` varchar(120) NOT NULL COMMENT '资源 MIME 类型',
  `size_bytes` int NOT NULL COMMENT '资源大小，字节',
  `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `object_key` varchar(500) DEFAULT NULL COMMENT '对象存储键，历史内联资源可为空',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_skill_v_rela_path` (`skill_version_id`,`relative_path`),
  KEY `idx_skill_v_id` (`skill_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='已发布 SKILL 版本的资源及对象存储引用';

CREATE TABLE IF NOT EXISTS `pmg_mcp_server` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `name` varchar(128) NOT NULL COMMENT '唯一内部名称',
  `display_name` varchar(160) NOT NULL COMMENT '界面显示名称',
  `description` text NOT NULL COMMENT '说明或描述',
  `transport` varchar(20) NOT NULL COMMENT 'MCP 传输方式：stdio 或 HTTP',
  `command` varchar(500) DEFAULT NULL COMMENT 'stdio 服务启动命令',
  `args_json` json NOT NULL COMMENT 'MCP 进程启动参数数组',
  `url` varchar(1000) DEFAULT NULL COMMENT 'MCP 远程服务地址',
  `cwd` varchar(500) DEFAULT NULL COMMENT 'MCP 进程工作目录',
  `env_refs_json` json NOT NULL COMMENT '环境变量引用映射，仅存引用不存密钥',
  `header_env_refs_json` json NOT NULL COMMENT 'HTTP 请求头环境变量引用，不存密钥',
  `tool_allowlist_json` json NOT NULL COMMENT '允许调用的工具名数组',
  `execution_timeout` float NOT NULL COMMENT '工具执行超时秒数',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='MCP 服务连接配置及服务级工具白名单';

CREATE TABLE IF NOT EXISTS `pmg_agent` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `name` varchar(128) NOT NULL COMMENT '唯一内部名称',
  `description` varchar(500) NOT NULL DEFAULT '' COMMENT '说明或描述',
  `system_prompt` text NOT NULL COMMENT '智能体系统提示词',
  `model_provider` varchar(32) NOT NULL COMMENT '模型服务提供方',
  `model_name` varchar(128) NOT NULL COMMENT '模型名称',
  `temperature` float DEFAULT NULL COMMENT '模型采样温度，空使用模型默认',
  `max_iterations` int NOT NULL COMMENT '模型工具循环最大迭代次数',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `oper_no` varchar(100) DEFAULT NULL COMMENT '操作员编号',
  `role_no` varchar(100) DEFAULT NULL COMMENT '角色编号',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体配置、模型参数与系统提示词';

CREATE TABLE IF NOT EXISTS `pmg_agent_skill_binding` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  `skill_version_id` varchar(36) NOT NULL COMMENT '固定 SKILL 版本主键',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '绑定是否启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `binding_role` varchar(24) NOT NULL DEFAULT 'capability' COMMENT '绑定角色：orchestrator 主控或 capability 能力',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_agent_skill_id` (`agent_id`,`skill_id`),
  KEY `idx_skill_id` (`skill_id`),
  KEY `idx_skill_v_id` (`skill_version_id`),
  KEY `idx_agent_id` (`agent_id`),
  KEY `idx_agent_binding` (`agent_id`,`binding_role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体与固定 SKILL 版本绑定及角色';

CREATE TABLE IF NOT EXISTS `pmg_agent_mcp_binding` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  `mcp_server_id` varchar(36) NOT NULL COMMENT 'MCP 服务主键',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '绑定是否启用',
  `tool_allowlist_json` json NOT NULL COMMENT '允许调用的工具名数组',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_agent_mcp_id` (`agent_id`,`mcp_server_id`),
  KEY `idx_mcp_server_id` (`mcp_server_id`),
  KEY `idx_agent_id` (`agent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体与 MCP 服务绑定及工具白名单';

CREATE TABLE IF NOT EXISTS `pmg_skill_mcp_requirement` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  `mcp_server_id` varchar(36) NOT NULL COMMENT 'MCP 服务主键',
  `required_tools_json` json NOT NULL COMMENT '依赖服务中必需的工具名数组',
  `required` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否必须满足此 MCP 依赖',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_skill_mcp_server_id` (`skill_id`,`mcp_server_id`),
  KEY `idx_mcp_server_id` (`mcp_server_id`),
  KEY `idx_skill_id` (`skill_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 所依赖的 MCP 服务与必需工具';

CREATE TABLE IF NOT EXISTS `pmg_agent_routing_config` (
  `id` varchar(64) NOT NULL COMMENT '主键 ID（UUID）',
  `intent_type` varchar(50) NOT NULL COMMENT '意图类型：RISK_ANALYSIS/WORK_ASSISTANT/FOLLOWUP_QUERY',
  `agent_id` varchar(64) NOT NULL COMMENT '默认 Agent ID',
  `priority` int DEFAULT '0' COMMENT '优先级，数字越大优先级越高',
  `enabled` tinyint DEFAULT '1' COMMENT '是否启用：1=启用，0=禁用',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注说明',
  `oper_no` varchar(50) DEFAULT NULL COMMENT '操作员编号',
  `created_at` timestamp DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` timestamp DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uk_intent_type` (`intent_type`),
  KEY `idx_enabled` (`enabled`),
  KEY `idx_priority` (`priority`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='Agent 路由配置表（历史硬路由回退保留）';


-- ============================================================================
-- 二、运行流水、会话、任务与归档产物表（jng_，19 张）
-- ============================================================================

CREATE TABLE IF NOT EXISTS `jng_chat_conversation` (
  `id` varchar(36) NOT NULL COMMENT '聊天会话 UUID',
  `title` varchar(300) NOT NULL COMMENT '聊天标题',
  `model_name` varchar(128) NOT NULL COMMENT '最近使用的聊天模型',
  `summary_text` mediumtext DEFAULT NULL COMMENT '较早历史的模型摘要',
  `summary_through` int NOT NULL DEFAULT '0' COMMENT '摘要覆盖的消息序号',
  `active_request_id` varchar(36) DEFAULT NULL COMMENT '当前生成请求 UUID，用于串行化和过期保护',
  `active_since` datetime DEFAULT NULL COMMENT '当前生成开始时间 UTC',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间 UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间 UTC',
  `oper_no` varchar(100) DEFAULT NULL COMMENT '操作员编号',
  `node_no` varchar(100) DEFAULT NULL COMMENT '机构编号',
  `read_status` tinyint(1) NOT NULL DEFAULT '0' COMMENT '阅读状态：0-已读，1-有未读任务结果提醒',
  `workspace_status` varchar(24) NOT NULL DEFAULT 'active' COMMENT '对话工作区状态：active/cleaning/cleaned',
  `workspace_updated_at` datetime DEFAULT NULL COMMENT '对话工作区最近变更时间 UTC',
  `is_archived` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已归档：0-正常，1-已归档',
  `archived_at` datetime DEFAULT NULL COMMENT '归档时间',
  `last_viewed_at` datetime DEFAULT NULL COMMENT '用户最后查看会话详情时间',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_jng_chat_conv_oper_no` (`oper_no`),
  KEY `idx_jng_chat_conv_oper_arch_upd` (`oper_no`,`is_archived`,`updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='持久化多轮聊天会话';

CREATE TABLE IF NOT EXISTS `jng_chat_message` (
  `id` varchar(36) NOT NULL COMMENT '消息 UUID',
  `conversation_id` varchar(36) NOT NULL COMMENT '所属聊天会话 UUID',
  `sequence_no` int NOT NULL COMMENT '会话内递增序号',
  `role` varchar(20) NOT NULL COMMENT 'user 或 assistant',
  `content` mediumtext NOT NULL COMMENT '消息正文或智能体结果',
  `request_id` varchar(36) NOT NULL COMMENT '客户端请求 UUID，重复提交幂等',
  `agent_id` varchar(36) DEFAULT NULL COMMENT '本轮显式指定的智能体 UUID',
  `task_session_id` varchar(36) DEFAULT NULL COMMENT '关联的分析任务 UUID（历史单任务兼容字段）',
  `model_name` varchar(128) NOT NULL COMMENT '本轮选择的模型',
  `status` varchar(20) NOT NULL COMMENT 'pending、succeeded、failed 或 stopped',
  `error_message` varchar(500) DEFAULT NULL COMMENT '失败提示',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间 UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_con_seq` (`conversation_id`,`sequence_no`),
  UNIQUE KEY `idx_con_req_role` (`conversation_id`,`request_id`,`role`),
  KEY `idx_task_session_id` (`task_session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='聊天消息、幂等请求及智能体任务引用';

CREATE TABLE IF NOT EXISTS `jng_agent_session` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  `title` varchar(300) NOT NULL COMMENT '会话标题',
  `status` varchar(24) NOT NULL COMMENT '对象状态：queued/running/waiting_human/waiting_async_job/succeeded/failed/stopped/cancelled',
  `current_stage` varchar(128) DEFAULT NULL COMMENT '会话当前工作流阶段编码',
  `input_text` text NOT NULL COMMENT '用户输入内容',
  `output_text` text DEFAULT NULL COMMENT '执行输出正文',
  `state_json` json DEFAULT NULL COMMENT 'AgentScope 可恢复运行状态与检查点',
  `binding_snapshot_json` json NOT NULL COMMENT '创建会话时固定的模型、SKILL 和 MCP 配置快照',
  `started_at` datetime DEFAULT NULL COMMENT '执行开始时间，UTC',
  `finished_at` datetime DEFAULT NULL COMMENT '执行完成时间，UTC',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `workflow_spec_json` json DEFAULT NULL COMMENT '创建会话时固定的工作流定义',
  `workflow_state_json` json DEFAULT NULL COMMENT '工作流当前阶段和推进状态',
  `oper_no` varchar(100) DEFAULT NULL COMMENT '操作员编号',
  `node_no` varchar(100) DEFAULT NULL COMMENT '机构编号',
  `conversation_id` varchar(36) DEFAULT NULL COMMENT '所属对话会话主键（jng_chat_conversation.id）',
  `chat_message_id` varchar(36) DEFAULT NULL COMMENT '触发派发的助手消息主键（jng_chat_message.id）',
  `dispatch_request_id` varchar(36) DEFAULT NULL COMMENT '本轮派发请求主键（与 dispatch_seq 组成单轮多任务幂等键）',
  `dispatch_seq` int(11) DEFAULT NULL COMMENT '同一请求内派发序号（从 1 开始）',
  `priority` int(11) NOT NULL DEFAULT '0' COMMENT '调度优先级：普通任务 0，人工审核恢复 10',
  `queued_at` datetime DEFAULT NULL COMMENT '进入 queued 排队队列时间 UTC',
  `storage_mode` varchar(32) NOT NULL DEFAULT 'nas_task_workspace' COMMENT '工作区存储模式：nas_task_workspace/legacy_run_dir',
  `sandbox_id` varchar(128) DEFAULT NULL COMMENT '当前关联的 OpenSandbox 容器实例 ID（用于跨副本停止与僵尸清理）',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_session_dispatch` (`conversation_id`,`dispatch_request_id`,`dispatch_seq`),
  KEY `idx_agent_id` (`agent_id`),
  KEY `idx_status` (`status`),
  KEY `idx_jng_session_conv_status` (`conversation_id`,`status`),
  KEY `idx_jng_session_oper_status` (`oper_no`,`status`),
  KEY `idx_jng_session_queue` (`status`,`priority`,`queued_at`),
  KEY `idx_jng_session_sandbox` (`sandbox_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体会话、绑定快照、调度队列与可恢复状态';

CREATE TABLE IF NOT EXISTS `jng_runtime_lock` (
  `lock_key` varchar(64) NOT NULL COMMENT '全局分布式锁键名（如 subagent_dispatch、expired_recovery）',
  `owner_instance` varchar(128) DEFAULT NULL COMMENT '最近持有锁的实例标识（主机名/Pod名）',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最近加锁更新时间 UTC',
  PRIMARY KEY (`lock_key`) /*T![clustered_index] CLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='多副本运行时分布式互斥锁表（基于 TiDB 行锁 FOR UPDATE）';

INSERT IGNORE INTO `jng_runtime_lock` (`lock_key`, `owner_instance`) VALUES
  ('subagent_dispatch', 'init'),
  ('expired_recovery', 'init');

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
  KEY `idx_jng_async_job_session` (`session_id`,`created_at`),
  KEY `idx_jng_async_job_status_lease` (`status`,`lease_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='外部异步服务作业及恢复检查点';

CREATE TABLE IF NOT EXISTS `jng_chat_message_task` (
  `id` varchar(36) NOT NULL COMMENT '关联记录主键',
  `conversation_id` varchar(36) NOT NULL COMMENT '所属对话会话主键',
  `chat_message_id` varchar(36) NOT NULL COMMENT '所属助手消息主键',
  `task_session_id` varchar(36) NOT NULL COMMENT '关联的子智能体任务会话主键',
  `agent_id` varchar(36) NOT NULL COMMENT '目标子智能体主键',
  `dispatch_seq` int(11) NOT NULL DEFAULT '1' COMMENT '同条消息内子任务派发序号',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间 UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_cmt_msg_task` (`chat_message_id`,`task_session_id`),
  KEY `idx_jng_cmt_conv` (`conversation_id`),
  KEY `idx_jng_cmt_msg_seq` (`chat_message_id`,`dispatch_seq`),
  KEY `idx_jng_cmt_task` (`task_session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='聊天消息与多并发子智能体任务关联表';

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
  KEY `idx_jng_art_conv` (`conversation_id`,`created_at`),
  KEY `idx_jng_art_task` (`task_session_id`,`created_at`),
  KEY `idx_jng_art_oper` (`oper_no`,`conversation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体任务受控归档产物索引表';

CREATE TABLE IF NOT EXISTS `jng_agent_message` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `sequence_no` int NOT NULL COMMENT '父对象内单调递增顺序号',
  `role` varchar(20) NOT NULL COMMENT '消息角色，如 user、assistant 或 tool',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_session_seq` (`session_id`,`sequence_no`),
  KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体会话消息与顺序记录';

CREATE TABLE IF NOT EXISTS `jng_agent_run` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  `run_type` varchar(24) NOT NULL COMMENT '执行类型，如初始执行或恢复',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `input_text` text NOT NULL COMMENT '用户输入内容',
  `output_text` text DEFAULT NULL COMMENT '执行输出正文',
  `error_message` text DEFAULT NULL COMMENT '本次执行错误信息',
  `model_name` varchar(128) NOT NULL COMMENT '模型名称',
  `started_at` datetime DEFAULT NULL COMMENT '执行开始时间，UTC',
  `finished_at` datetime DEFAULT NULL COMMENT '执行完成时间，UTC',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `session_id` varchar(36) DEFAULT NULL COMMENT '所属会话主键',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_agent_id` (`agent_id`),
  KEY `idx_status` (`status`),
  KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体单次执行记录，关联会话和智能体';

CREATE TABLE IF NOT EXISTS `jng_agent_run_event` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `run_id` varchar(36) NOT NULL COMMENT '智能体单次执行主键',
  `sequence_no` int NOT NULL COMMENT '父对象内单调递增顺序号',
  `event_type` varchar(32) NOT NULL COMMENT '运行事件类型',
  `payload_json` json NOT NULL COMMENT '执行事件结构化载荷',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `stage_result_id` varchar(50) DEFAULT NULL COMMENT '关联的阶段结果主键',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_run_id_req` (`run_id`,`sequence_no`),
  KEY `idx_run_id` (`run_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体执行事件日志与工具调用记录';

CREATE TABLE IF NOT EXISTS `jng_agent_stage_result` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `run_id` varchar(36) NOT NULL COMMENT '智能体单次执行主键',
  `sequence_no` int NOT NULL COMMENT '父对象内单调递增顺序号',
  `stage_code` varchar(128) NOT NULL COMMENT '工作流阶段编码',
  `stage_name` varchar(160) NOT NULL COMMENT '阶段显示名称',
  `status` varchar(24) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `summary` text NOT NULL COMMENT '阶段结论摘要',
  `content_markdown` mediumtext NOT NULL COMMENT '阶段报告 Markdown 正文',
  `data_json` json NOT NULL COMMENT '阶段结构化数据与证据',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_session_seq` (`session_id`,`sequence_no`),
  KEY `idx_run_id` (`run_id`),
  KEY `idx_session_stage` (`session_id`,`stage_code`),
  KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体工作流阶段输出与证据数据';

CREATE TABLE IF NOT EXISTS `jng_human_interaction` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `run_id` varchar(36) NOT NULL COMMENT '智能体单次执行主键',
  `reply_id` varchar(64) NOT NULL COMMENT '外部交互回复标识',
  `tool_call_id` varchar(64) NOT NULL COMMENT 'SDK 工具调用标识',
  `tool_name` varchar(128) NOT NULL COMMENT '工具名称',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `request_json` json NOT NULL COMMENT '人工审核请求及候选证据',
  `response_json` json DEFAULT NULL COMMENT '人工审核响应与确认数据',
  `responded_at` datetime DEFAULT NULL COMMENT '人工响应时间，UTC',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_tool_call_id` (`tool_call_id`),
  KEY `idx_session_id` (`session_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='人工审核请求、响应与交互状态';

CREATE TABLE IF NOT EXISTS `jng_file_asset` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `conversation_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `session_id` varchar(36) NOT NULL COMMENT '所属任务主键',
  `resource_type` varchar(20) NOT NULL COMMENT '资源类型，如脚本、参考资料或资产',
  `relative_path` varchar(500) NOT NULL COMMENT '任务内资源相对路径',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `media_type` varchar(120) NOT NULL COMMENT '资源 MIME 类型',
  `size_bytes` int NOT NULL COMMENT '资源大小，字节',
  `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `file_url` varchar(500) DEFAULT NULL COMMENT '文件存放路径',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_session_relative` (`session_id`,`relative_path`),
  KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体生成文件存储记录';

CREATE TABLE IF NOT EXISTS `jng_skill_builder_session` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `title` varchar(300) NOT NULL COMMENT '会话标题',
  `status` varchar(24) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `suggested_name` varchar(128) NOT NULL COMMENT '构建器建议的内部名称',
  `suggested_display_name` varchar(160) NOT NULL COMMENT '构建器建议的显示名称',
  `suggested_description` text NOT NULL COMMENT '构建器建议的 SKILL 描述',
  `draft_markdown` text NOT NULL COMMENT 'SKILL 构建草稿 Markdown',
  `readiness` int NOT NULL COMMENT 'SKILL 草稿就绪评分，0 到 100',
  `missing_information_json` json NOT NULL COMMENT '构建 SKILL 尚缺信息数组',
  `resource_structure_json` json NOT NULL COMMENT '草稿资源结构',
  `published_skill_id` varchar(36) DEFAULT NULL COMMENT '构建结果发布的 SKILL 主键',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `suggested_skill_type` varchar(24) NOT NULL DEFAULT 'capability' COMMENT '构建器建议的 SKILL 类型',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_pub_skill_id` (`published_skill_id`),
  KEY `idx_updated_at` (`updated_at`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 构建草稿、就绪程度与发布状态';

CREATE TABLE IF NOT EXISTS `jng_skill_builder_message` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `sequence_no` int NOT NULL COMMENT '父对象内单调递增顺序号',
  `role` varchar(20) NOT NULL COMMENT '消息角色，如 user、assistant 或 tool',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_session_id_seq` (`session_id`,`sequence_no`),
  KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 构建会话消息记录';

CREATE TABLE IF NOT EXISTS `jng_skill_builder_asset` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `resource_type` varchar(20) NOT NULL COMMENT '资源类型，如脚本、参考资料或资产',
  `relative_path` varchar(500) NOT NULL COMMENT 'SKILL 包内资源相对路径',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `media_type` varchar(120) NOT NULL COMMENT '资源 MIME 类型',
  `size_bytes` int NOT NULL COMMENT '资源大小，字节',
  `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `object_key` varchar(500) DEFAULT NULL COMMENT '对象存储键，历史内联资源可为空',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `idx_session_relative` (`session_id`,`relative_path`),
  KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 构建会话的资源草稿与对象存储引用';

CREATE TABLE IF NOT EXISTS `jng_aigc_image_parse_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '序号',
  `conversation_id` varchar(64) DEFAULT NULL COMMENT '会话ID',
  `file_name` varchar(255) DEFAULT NULL COMMENT '文件名',
  `file_size` bigint DEFAULT NULL COMMENT '文件大小(字节)',
  `inside_url` varchar(1024) DEFAULT NULL COMMENT 'AIGC内网浏览地址',
  `session_id` varchar(64) DEFAULT NULL COMMENT 'AIGC会话ID',
  `model_name` varchar(100) DEFAULT NULL COMMENT '模型名称',
  `prompt` varchar(1024) DEFAULT NULL COMMENT '识别提示词',
  `result_text` text DEFAULT NULL COMMENT '识别结果文本',
  `execution_status` varchar(20) DEFAULT NULL COMMENT '执行状态：success/failed',
  `error_message` varchar(2000) DEFAULT NULL COMMENT '错误信息(失败时)',
  `cost_ms` bigint DEFAULT NULL COMMENT '耗时(毫秒)',
  `oper_no` varchar(20) DEFAULT NULL COMMENT '操作员编号',
  `node_no` varchar(20) DEFAULT NULL COMMENT '机构编号',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `agent_session_id` varchar(64) DEFAULT NULL COMMENT 'Agent 侧 taskSessionId（createSession 产物）',
  `file_path` varchar(512) DEFAULT NULL COMMENT '前端传入的原始文件路径',
  `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求UUID',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='AIGC图像识别留痕表';

CREATE TABLE IF NOT EXISTS `jng_aigc_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '序号',
  `conversation_id` varchar(64) DEFAULT NULL COMMENT '会话ID',
  `file_name` varchar(255) DEFAULT NULL COMMENT '文件名',
  `file_size` bigint DEFAULT NULL COMMENT '文件大小(字节)',
  `inside_url` varchar(1024) DEFAULT NULL COMMENT 'AIGC内网浏览地址',
  `session_id` varchar(64) DEFAULT NULL COMMENT 'AIGC会话ID',
  `model_name` varchar(100) DEFAULT NULL COMMENT '模型名称',
  `prompt` varchar(1024) DEFAULT NULL COMMENT '识别提示词',
  `result_text` text DEFAULT NULL COMMENT '识别结果文本',
  `execution_status` varchar(20) DEFAULT NULL COMMENT '执行状态：success/failed',
  `error_message` varchar(2000) DEFAULT NULL COMMENT '错误信息(失败时)',
  `cost_ms` bigint DEFAULT NULL COMMENT '耗时(毫秒)',
  `oper_no` varchar(20) DEFAULT NULL COMMENT '操作员编号',
  `node_no` varchar(20) DEFAULT NULL COMMENT '机构编号',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `agent_session_id` varchar(64) DEFAULT NULL COMMENT 'Agent 侧 taskSessionId（createSession 产物）',
  `file_path` varchar(512) DEFAULT NULL COMMENT '前端传入的原始文件路径',
  `request_id` varchar(64) DEFAULT NULL COMMENT '客户端请求UUID',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='AIGC图像识别留痕历史表';

CREATE TABLE IF NOT EXISTS `jng_intent_recognition_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID（自增）',
  `conversation_id` varchar(64) NOT NULL COMMENT '会话 ID',
  `message_id` varchar(64) DEFAULT NULL COMMENT '消息 ID（如果有）',
  `request_id` varchar(64) DEFAULT NULL COMMENT '请求 ID',
  `user_message` text NOT NULL COMMENT '用户原始消息',
  `context_info` json DEFAULT NULL COMMENT '上下文信息快照（JSON 格式）',
  `has_active_task` tinyint DEFAULT '0' COMMENT '是否有活动任务：1=有，0=无',
  `intent_type` varchar(50) NOT NULL COMMENT '识别的意图类型',
  `confidence` double DEFAULT NULL COMMENT '置信度（AI 返回的值）',
  `reason` text DEFAULT NULL COMMENT '识别原因（AI 返回的 reason）',
  `model_name` varchar(100) DEFAULT NULL COMMENT '使用的 LLM 模型名称',
  `routed_agent_id` varchar(64) DEFAULT NULL COMMENT '路由到的 Agent ID',
  `is_user_specified` tinyint DEFAULT '0' COMMENT '是否用户指定：1=用户指定，0=意图识别',
  `execution_status` varchar(20) DEFAULT NULL COMMENT '执行状态：success/failed/timeout',
  `error_message` text DEFAULT NULL COMMENT '错误信息（如果失败）',
  `is_correct` tinyint DEFAULT NULL COMMENT '识别是否正确：1=正确，0=错误，NULL=未评估',
  `feedback_note` varchar(500) DEFAULT NULL COMMENT '反馈备注',
  `feedback_oper_no` varchar(50) DEFAULT NULL COMMENT '标注人工号',
  `feedback_time` timestamp NULL DEFAULT NULL COMMENT '标注时间',
  `oper_no` varchar(50) DEFAULT NULL COMMENT '操作员编号',
  `node_no` varchar(50) DEFAULT NULL COMMENT '机构编号',
  `created_at` timestamp DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_conversation_id` (`conversation_id`),
  KEY `idx_created_at` (`created_at`),
  KEY `idx_intent_type` (`intent_type`),
  KEY `idx_routed_agent_id` (`routed_agent_id`),
  KEY `idx_is_correct` (`is_correct`),
  KEY `idx_oper_no` (`oper_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='意图识别日志表（历史硬路由回退保留）';

CREATE TABLE IF NOT EXISTS `jng_mcp_invoke_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '序号',
  `conversation_id` varchar(64) DEFAULT NULL COMMENT '用户对话会话ID(jng_chat_conversation)',
  `session_id` varchar(64) DEFAULT NULL COMMENT '智能体任务会话ID(jng_agent_session)',
  `run_id` varchar(64) DEFAULT NULL COMMENT '任务执行段ID(jng_agent_run)',
  `method_name` varchar(200) NOT NULL COMMENT '被调用方法(类简名#方法名)',
  `url_path` varchar(255) DEFAULT NULL COMMENT '请求路径',
  `request_body` mediumtext DEFAULT NULL COMMENT '方法入参(JSON)',
  `response_body` mediumtext DEFAULT NULL COMMENT '方法出参(JSON)',
  `execution_status` varchar(20) DEFAULT NULL COMMENT '执行状态:success/failed',
  `error_message` varchar(2000) DEFAULT NULL COMMENT '错误信息(失败时)',
  `cost_ms` bigint DEFAULT NULL COMMENT '耗时(毫秒)',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '调用时间',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_jng_mcp_inv_rec_conv` (`conversation_id`),
  KEY `idx_jng_mcp_inv_rec_sess` (`session_id`),
  KEY `idx_jng_mcp_inv_rec_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体调用mcp工具记录表';

CREATE TABLE IF NOT EXISTS `jng_message_send_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '序号',
  `conversation_id` varchar(64) DEFAULT NULL COMMENT '用户对话会话ID(jng_chat_conversation)',
  `session_id` varchar(64) DEFAULT NULL COMMENT '智能体任务会话ID(jng_agent_session)',
  `run_id` varchar(64) DEFAULT NULL COMMENT '任务执行段ID(jng_agent_run)',
  `request_body` mediumtext DEFAULT NULL COMMENT 'pushMessage入参(JSON)',
  `response_body` mediumtext DEFAULT NULL COMMENT 'pushMessage出参(JSON)',
  `send_person_no` varchar(32) DEFAULT NULL COMMENT '发送人(operator编号，固定system)',
  `recv_person_no_list` varchar(512) DEFAULT NULL COMMENT '接收人操作员编号列表(逗号分隔，预留多人)',
  `send_time` datetime DEFAULT NULL COMMENT '发送时间',
  `send_status` varchar(20) DEFAULT NULL COMMENT '发送状态:success/failed',
  `error_message` varchar(2000) DEFAULT NULL COMMENT '错误信息(失败时)',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_jng_msg_snd_rec_conv` (`conversation_id`),
  KEY `idx_jng_msg_snd_rec_sess` (`session_id`),
  KEY `idx_jng_msg_snd_rec_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='消息发送记录表';


-- ============================================================================
-- 三、业务事实与舆情排查结果表（bsg_，4 张）
-- ============================================================================

CREATE TABLE IF NOT EXISTS `bsg_news_cust_profile_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增 ID',
  `cust_no` varchar(64) NOT NULL COMMENT '行内客户号',
  `cust_name` varchar(200) NOT NULL COMMENT '客户名称',
  `cust_type` varchar(20) NOT NULL COMMENT '客户类型：个人、企业',
  `industry_agg` text DEFAULT NULL COMMENT '标准化行业集合，使用中文分号；分隔，去重且首尾不带分隔符',
  `main_business` text DEFAULT NULL COMMENT '主营业务',
  `product_composition` varchar(1024) DEFAULT NULL COMMENT '企业产品构成',
  `trade_type` varchar(1024) DEFAULT NULL COMMENT '贸易类型',
  `node_name` varchar(100) DEFAULT NULL COMMENT '所属机构',
  `team_name` varchar(100) DEFAULT NULL COMMENT '所属团队',
  `busi_type` varchar(50) DEFAULT NULL COMMENT '业务品种',
  `used_amt` decimal(20,2) DEFAULT NULL COMMENT '用信余额',
  `biz_line` varchar(50) DEFAULT NULL COMMENT '所属条线',
  `guar_mode` varchar(50) DEFAULT NULL COMMENT '担保方式',
  `created_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录更新时间',
  PRIMARY KEY (`cust_no`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_customer_date` (`cust_no`),
  KEY `idx_customer_name_date` (`cust_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='客户舆情排查宽表：客户范围、行业聚合及敞口快照';

CREATE TABLE IF NOT EXISTS `bsg_news_cust_updown_relation` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增 ID',
  `cust_name` varchar(256) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '客户名称',
  `cust_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '客户编号',
  `cust_type` int DEFAULT NULL COMMENT '客户类型（1：个人，2：企业）',
  `related_company_name` varchar(256) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '关联公司名称',
  `related_company_cust_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '关联公司客户号',
  `relation_type` int NOT NULL COMMENT '上下游类型（0：上游供应商，1：下游客户）',
  `ratio_type` int NOT NULL COMMENT '占比类型（0：供应占比，1：销售占比）',
  `ratio_value` decimal(5,2) DEFAULT '0' COMMENT '占比值（百分比，如 25.50 表示 25.5%）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户上下游关系';

CREATE TABLE IF NOT EXISTS `bsg_news_patrol_report` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键ID',
  `session_id` varchar(64) DEFAULT NULL COMMENT '所属会话ID，关联 jng_agent_session.id',
  `run_id` varchar(64) DEFAULT NULL COMMENT '智能体单次执行ID，关联 jng_agent_run.id',
  `stage_result_id` varchar(64) DEFAULT NULL COMMENT '来源阶段结果ID，关联 jng_agent_stage_result.id(stage_code=final_report)',
  `report_title` varchar(256) DEFAULT NULL COMMENT '报告标题，如"恒大暴雷对杭银影响分析报告"',
  `report_summary` varchar(512) DEFAULT NULL COMMENT '报告摘要(PublishStageResult.summary)',
  `report_markdown` mediumtext DEFAULT NULL COMMENT 'Markdown 分析报告正文(content_markdown)',
  `warning_date` date DEFAULT NULL COMMENT '预警日期(执行当日)',
  `source_batch_no` varchar(64) DEFAULT NULL COMMENT '来源数据批次号，用于加工核验和追溯',
  `created_time` datetime DEFAULT NULL COMMENT '记录创建时间，UTC',
  `updated_time` datetime DEFAULT NULL COMMENT '记录更新时间，UTC',
  `uid` varchar(36) DEFAULT NULL COMMENT '记录唯一标识UUID',
  PRIMARY KEY (`id`) /*T![clustered_index] NONCLUSTERED */,
  UNIQUE KEY `uk_stage_result` (`stage_result_id`),
  KEY `idx_session_id` (`session_id`),
  KEY `idx_warning_date` (`warning_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='舆情排查-分析报表表';

CREATE TABLE IF NOT EXISTS `bsg_news_patrol_customers` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '记录主键ID',
  `report_id` bigint DEFAULT NULL COMMENT '所属报表ID，关联 bsg_news_patrol_report.id',
  `session_id` varchar(64) DEFAULT NULL COMMENT '所属会话ID(冗余自报表，便于按会话检索)',
  `run_id` varchar(64) DEFAULT NULL COMMENT '智能体单次执行ID(冗余自报表)',
  `stage_result_id` varchar(64) DEFAULT NULL COMMENT '来源阶段结果ID(冗余自报表，便于溯源)',
  `customer_code` varchar(32) DEFAULT NULL COMMENT '客户编号，对应 snapshot.cust_no',
  `customer_name` varchar(128) DEFAULT NULL COMMENT '客户名称',
  `customer_type` varchar(16) DEFAULT NULL COMMENT '客户类型：个人/企业',
  `warning_date` date DEFAULT NULL COMMENT '预警日期(执行当日)',
  `source_batch_no` varchar(64) DEFAULT NULL COMMENT '来源数据批次号，用于加工核验和追溯',
  `created_time` datetime DEFAULT NULL COMMENT '记录创建时间，UTC',
  `updated_time` datetime DEFAULT NULL COMMENT '记录更新时间，UTC',
  `industry_agg` text DEFAULT NULL COMMENT '标准化行业集合，使用中文分号；分隔，去重且首尾不带分隔符',
  `node_name` varchar(100) DEFAULT NULL COMMENT '所属机构',
  `team_name` varchar(100) DEFAULT NULL COMMENT '所属团队',
  `busi_type` varchar(50) DEFAULT NULL COMMENT '业务品种',
  `used_amt` decimal(20,2) DEFAULT NULL COMMENT '用信余额',
  `biz_line` varchar(50) DEFAULT NULL COMMENT '所属条线',
  `guar_mode` varchar(50) DEFAULT NULL COMMENT '担保方式',
  `uid` varchar(36) DEFAULT NULL COMMENT '记录唯一标识UUID（冗余自所属报表）',
  `conduction_type` varchar(64) DEFAULT NULL COMMENT '传导类型',
  `relation_desc` varchar(255) DEFAULT NULL COMMENT '关联关系（如：XX公司的上游供应商/控股子公司）',
  `conduction_path` varchar(1000) DEFAULT NULL COMMENT '风险传导路径（该企业对应的完整传导链）',
  PRIMARY KEY (`id`) /*T![clustered_index] NONCLUSTERED */,
  UNIQUE KEY `uk_report_customer` (`report_id`,`customer_code`),
  KEY `idx_report_id` (`report_id`),
  KEY `idx_session_id` (`session_id`),
  KEY `idx_warning_date` (`warning_date`),
  KEY `idx_customer_code` (`customer_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='舆情排查名单-客户信息表';

-- 文档中台预览流水表（2026-12-16 新增）
CREATE TABLE `jng_file_preview_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '序号',
  `conversation_id` varchar(64) DEFAULT NULL COMMENT '会话ID(jng_chat_conversation)',
  `session_id` varchar(64) DEFAULT NULL COMMENT '任务ID(jng_agent_session)',
  `target` varchar(500) DEFAULT NULL COMMENT '文件在nas上存储的相对路径',
  `file_name` varchar(255) DEFAULT NULL COMMENT '文件名(含扩展名)',
  `file_id` varchar(64) DEFAULT NULL COMMENT '文件唯一编号(RIAG_+UUID)',
  `oper_no` varchar(20) DEFAULT NULL COMMENT '操作员编号',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `idx_jng_fp_rec_conv_sess_file` (`conversation_id`,`session_id`,`file_name`),
  KEY `idx_jng_fp_rec_file_id` (`file_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin AUTO_INCREMENT=30001 COMMENT='文档中台预览流水表';
