-- Current schema: 25 tables. For initialization of an existing empty database.
-- Databases with data require a reviewed, data-preserving upgrade based on schema differences.
-- Table and column comments included; foreign-key dependencies ordered.

CREATE TABLE `pmg_skill` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `name` varchar(128) NOT NULL COMMENT '唯一内部名称',
  `display_name` varchar(160) NOT NULL COMMENT '界面显示名称',
  `description` text NOT NULL COMMENT '说明或描述',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `latest_version_id` varchar(36) DEFAULT NULL COMMENT '最新 SKILL 版本主键',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `skill_type` varchar(24) NOT NULL DEFAULT 'capability' COMMENT 'SKILL 类型：orchestrator 或 capability',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_pmg_skill_name` (`name`),
  KEY `ix_pmg_skill_type` (`skill_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 基本信息与最新版本指针';

CREATE TABLE `pmg_skill_version` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  `version_no` int(11) NOT NULL COMMENT 'SKILL 内递增版本号',
  `markdown` text NOT NULL COMMENT '该版本 SKILL Markdown 正文',
  `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `change_note` varchar(500) NOT NULL DEFAULT '' COMMENT '版本变更说明',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_pmg_skill_ver_no` (`skill_id`,`version_no`),
  KEY `ix_pmg_skill_ver_skill` (`skill_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`skill_id`) REFERENCES `pmg_skill` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='不可变 SKILL 版本正文、校验值与发布状态';

CREATE TABLE `pmg_skill_asset` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `skill_version_id` varchar(36) NOT NULL COMMENT '固定 SKILL 版本主键',
  `resource_type` varchar(20) NOT NULL COMMENT '资源类型，如脚本、参考资料或资产',
  `relative_path` varchar(500) NOT NULL COMMENT 'SKILL 包内资源相对路径',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `media_type` varchar(120) NOT NULL COMMENT '资源 MIME 类型',
  `size_bytes` int(11) NOT NULL COMMENT '资源大小，字节',
  `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `object_key` varchar(500) DEFAULT NULL COMMENT '对象存储键，历史内联资源可为空',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_pmg_skill_asset_path` (`skill_version_id`,`relative_path`),
  KEY `ix_pmg_skill_asset_version` (`skill_version_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`skill_version_id`) REFERENCES `pmg_skill_version` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='已发布 SKILL 版本的资源及对象存储引用';

CREATE TABLE `pmg_mcp_server` (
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
  UNIQUE KEY `uq_pmg_mcp_server_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='MCP 服务连接配置及服务级工具白名单';

CREATE TABLE `pmg_agent` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `name` varchar(128) NOT NULL COMMENT '唯一内部名称',
  `description` varchar(500) NOT NULL DEFAULT '' COMMENT '说明或描述',
  `system_prompt` text NOT NULL COMMENT '智能体系统提示词',
  `model_provider` varchar(32) NOT NULL COMMENT '模型服务提供方',
  `model_name` varchar(128) NOT NULL COMMENT '模型名称',
  `temperature` float DEFAULT NULL COMMENT '模型采样温度，空使用模型默认',
  `max_iterations` int(11) NOT NULL COMMENT '模型工具循环最大迭代次数',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_pmg_agent_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体配置、模型参数与系统提示词';

CREATE TABLE `pmg_agent_skill_binding` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  `skill_version_id` varchar(36) NOT NULL COMMENT '固定 SKILL 版本主键',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '绑定是否启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `binding_role` varchar(24) NOT NULL DEFAULT 'capability' COMMENT '绑定角色：orchestrator 主控或 capability 能力',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_pmg_agent_skill` (`agent_id`,`skill_id`),
  KEY `fk_2` (`skill_id`),
  KEY `fk_3` (`skill_version_id`),
  KEY `ix_pmg_bind_agent` (`agent_id`),
  KEY `ix_pmg_bind_role` (`agent_id`,`binding_role`),
  CONSTRAINT `fk_1` FOREIGN KEY (`agent_id`) REFERENCES `pmg_agent` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_2` FOREIGN KEY (`skill_id`) REFERENCES `pmg_skill` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_3` FOREIGN KEY (`skill_version_id`) REFERENCES `pmg_skill_version` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体与固定 SKILL 版本绑定及角色';

CREATE TABLE `pmg_agent_mcp_binding` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  `mcp_server_id` varchar(36) NOT NULL COMMENT 'MCP 服务主键',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '绑定是否启用',
  `tool_allowlist_json` json NOT NULL COMMENT '允许调用的工具名数组',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_pmg_agent_mcp` (`agent_id`,`mcp_server_id`),
  KEY `fk_2` (`mcp_server_id`),
  KEY `ix_pmg_agent_mcp_agent` (`agent_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`agent_id`) REFERENCES `pmg_agent` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_2` FOREIGN KEY (`mcp_server_id`) REFERENCES `pmg_mcp_server` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体与 MCP 服务绑定及工具白名单';

CREATE TABLE `pmg_skill_mcp_requirement` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  `mcp_server_id` varchar(36) NOT NULL COMMENT 'MCP 服务主键',
  `required_tools_json` json NOT NULL COMMENT '依赖服务中必需的工具名数组',
  `required` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否必须满足此 MCP 依赖',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_pmg_skill_mcp_req` (`skill_id`,`mcp_server_id`),
  KEY `fk_2` (`mcp_server_id`),
  KEY `ix_pmg_skill_mcp_req_skill` (`skill_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`skill_id`) REFERENCES `pmg_skill` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_2` FOREIGN KEY (`mcp_server_id`) REFERENCES `pmg_mcp_server` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 所依赖的 MCP 服务与必需工具';

CREATE TABLE `jng_skill_builder_session` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `title` varchar(300) NOT NULL COMMENT '会话标题',
  `status` varchar(24) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `suggested_name` varchar(128) NOT NULL COMMENT '构建器建议的内部名称',
  `suggested_display_name` varchar(160) NOT NULL COMMENT '构建器建议的显示名称',
  `suggested_description` text NOT NULL COMMENT '构建器建议的 SKILL 描述',
  `draft_markdown` text NOT NULL COMMENT 'SKILL 构建草稿 Markdown',
  `readiness` int(11) NOT NULL COMMENT 'SKILL 草稿就绪评分，0 到 100',
  `missing_information_json` json NOT NULL COMMENT '构建 SKILL 尚缺信息数组',
  `resource_structure_json` json NOT NULL COMMENT '草稿资源结构',
  `published_skill_id` varchar(36) DEFAULT NULL COMMENT '构建结果发布的 SKILL 主键',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  `suggested_skill_type` varchar(24) NOT NULL DEFAULT 'capability' COMMENT '构建器建议的 SKILL 类型',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `fk_1` (`published_skill_id`),
  KEY `ix_jng_skill_builder_updated` (`updated_at`),
  KEY `ix_jng_skill_builder_status` (`status`),
  CONSTRAINT `fk_1` FOREIGN KEY (`published_skill_id`) REFERENCES `pmg_skill` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 构建草稿、就绪程度与发布状态';

CREATE TABLE `jng_skill_builder_message` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `sequence_no` int(11) NOT NULL COMMENT '父对象内单调递增顺序号',
  `role` varchar(20) NOT NULL COMMENT '消息角色，如 user、assistant 或 tool',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_skill_builder_msg_seq` (`session_id`,`sequence_no`),
  KEY `ix_jng_skill_builder_msg_session` (`session_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`session_id`) REFERENCES `jng_skill_builder_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 构建会话消息记录';

CREATE TABLE `jng_skill_builder_asset` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `resource_type` varchar(20) NOT NULL COMMENT '资源类型，如脚本、参考资料或资产',
  `relative_path` varchar(500) NOT NULL COMMENT 'SKILL 包内资源相对路径',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `media_type` varchar(120) NOT NULL COMMENT '资源 MIME 类型',
  `size_bytes` int(11) NOT NULL COMMENT '资源大小，字节',
  `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `object_key` varchar(500) DEFAULT NULL COMMENT '对象存储键，历史内联资源可为空',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_skill_builder_asset_path` (`session_id`,`relative_path`),
  KEY `ix_jng_skill_builder_asset_session` (`session_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`session_id`) REFERENCES `jng_skill_builder_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='SKILL 构建会话的资源草稿与对象存储引用';

CREATE TABLE `jng_agent_session` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  `title` varchar(300) NOT NULL COMMENT '会话标题',
  `status` varchar(24) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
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
  `dispatch_request_id` varchar(36) DEFAULT NULL COMMENT '本轮派发请求主键',
  `dispatch_seq` int(11) DEFAULT NULL COMMENT '同一请求内派发序号',
  `priority` int(11) NOT NULL DEFAULT '0' COMMENT '调度优先级：普通任务 0，人工审核恢复 10',
  `queued_at` datetime DEFAULT NULL COMMENT '进入 queued 排队队列时间 UTC',
  `storage_mode` varchar(32) NOT NULL DEFAULT 'nas_task_workspace' COMMENT '工作区存储模式：nas_task_workspace/legacy_run_dir',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_session_dispatch` (`conversation_id`,`dispatch_request_id`,`dispatch_seq`),
  KEY `fk_1` (`agent_id`),
  KEY `ix_jng_session_agent` (`agent_id`),
  KEY `ix_jng_session_status` (`status`),
  KEY `idx_jng_session_conv_status` (`conversation_id`,`status`),
  KEY `idx_jng_session_oper_status` (`oper_no`,`status`),
  KEY `idx_jng_session_queue` (`status`,`priority`,`queued_at`),
  CONSTRAINT `fk_1` FOREIGN KEY (`agent_id`) REFERENCES `pmg_agent` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体会话、绑定快照与可恢复状态';

CREATE TABLE `jng_chat_message_task` (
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

CREATE TABLE `jng_task_artifact` (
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

CREATE TABLE `jng_agent_message` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `sequence_no` int(11) NOT NULL COMMENT '父对象内单调递增顺序号',
  `role` varchar(20) NOT NULL COMMENT '消息角色，如 user、assistant 或 tool',
  `content` text NOT NULL COMMENT '文本内容或资源正文',
  `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_message_seq` (`session_id`,`sequence_no`),
  KEY `ix_jng_message_session` (`session_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`session_id`) REFERENCES `jng_agent_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体会话消息与顺序记录';

CREATE TABLE `jng_agent_run` (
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
  KEY `fk_1` (`agent_id`),
  KEY `ix_jng_run_status` (`status`),
  KEY `ix_jng_run_agent` (`agent_id`),
  KEY `fk_jng_run_session` (`session_id`),
  KEY `ix_jng_run_session` (`session_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`agent_id`) REFERENCES `pmg_agent` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_jng_run_session` FOREIGN KEY (`session_id`) REFERENCES `jng_agent_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体单次执行记录，关联会话和智能体';

CREATE TABLE `jng_agent_run_event` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `run_id` varchar(36) NOT NULL COMMENT '智能体单次执行主键',
  `sequence_no` int(11) NOT NULL COMMENT '父对象内单调递增顺序号',
  `event_type` varchar(32) NOT NULL COMMENT '运行事件类型',
  `payload_json` json NOT NULL COMMENT '执行事件结构化载荷',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_run_event_seq` (`run_id`,`sequence_no`),
  KEY `ix_jng_event_run` (`run_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`run_id`) REFERENCES `jng_agent_run` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体执行事件日志与工具调用记录';

CREATE TABLE `jng_agent_stage_result` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  `run_id` varchar(36) NOT NULL COMMENT '智能体单次执行主键',
  `sequence_no` int(11) NOT NULL COMMENT '父对象内单调递增顺序号',
  `stage_code` varchar(128) NOT NULL COMMENT '工作流阶段编码',
  `stage_name` varchar(160) NOT NULL COMMENT '阶段显示名称',
  `status` varchar(24) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `summary` text NOT NULL COMMENT '阶段结论摘要',
  `content_markdown` text NOT NULL COMMENT '阶段报告 Markdown 正文',
  `data_json` json NOT NULL COMMENT '阶段结构化数据与证据',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_jng_stage_result_seq` (`session_id`,`sequence_no`),
  KEY `fk_2` (`run_id`),
  KEY `ix_jng_stage_result_stage` (`session_id`,`stage_code`),
  KEY `ix_jng_stage_result_session` (`session_id`),
  CONSTRAINT `fk_1` FOREIGN KEY (`session_id`) REFERENCES `jng_agent_session` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_2` FOREIGN KEY (`run_id`) REFERENCES `jng_agent_run` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体工作流阶段输出与证据数据';

CREATE TABLE `jng_human_interaction` (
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
  UNIQUE KEY `uq_jng_human_tool_call` (`tool_call_id`),
  KEY `fk_1` (`session_id`),
  KEY `fk_2` (`run_id`),
  KEY `ix_jng_human_session` (`session_id`),
  KEY `ix_jng_human_status` (`status`),
  CONSTRAINT `fk_1` FOREIGN KEY (`session_id`) REFERENCES `jng_agent_session` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_2` FOREIGN KEY (`run_id`) REFERENCES `jng_agent_run` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='人工审核请求、响应与交互状态';

CREATE TABLE `bsg_corporate_relation` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `source_entity_code` varchar(64) NOT NULL COMMENT '工商关系来源企业编码',
  `source_entity_name` varchar(200) NOT NULL COMMENT '工商关系来源企业名称',
  `target_entity_code` varchar(64) NOT NULL COMMENT '工商关系目标企业编码',
  `target_entity_name` varchar(200) NOT NULL COMMENT '工商关系目标企业名称',
  `relation_type` varchar(40) NOT NULL COMMENT '工商、股权或控制关系类型',
  `relation_direction` varchar(20) NOT NULL DEFAULT 'directed' COMMENT '关系方向：directed 或 undirected',
  `ownership_pct` decimal(8,4) DEFAULT NULL COMMENT '持股比例百分数',
  `relation_strength` float NOT NULL COMMENT '关系强度评分',
  `risk_weight` float NOT NULL COMMENT '关系风险传导权重',
  `confidence` float NOT NULL COMMENT '证据可信度评分',
  `evidence_source` varchar(100) NOT NULL COMMENT '证据来源系统或 simulation 模拟标记',
  `evidence_ref` varchar(500) NOT NULL DEFAULT '' COMMENT '证据引用或来源记录标识',
  `valid_from` datetime DEFAULT NULL COMMENT '关系生效时间，UTC',
  `valid_to` datetime DEFAULT NULL COMMENT '关系截止时间，UTC',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_bsg_corporate_relation_edge` (`source_entity_code`,`target_entity_code`,`relation_type`),
  KEY `ix_bsg_corporate_relation_source` (`source_entity_code`),
  KEY `ix_bsg_corporate_relation_target` (`target_entity_code`),
  KEY `ix_bsg_corporate_relation_type` (`relation_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='企业工商、股权及控制关系图谱';

CREATE TABLE `bsg_business_fund_relation` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `party_a_code` varchar(64) NOT NULL COMMENT '业务关系 A 方企业编码',
  `party_a_name` varchar(200) NOT NULL COMMENT '业务关系 A 方名称',
  `party_b_code` varchar(64) NOT NULL COMMENT '业务关系 B 方企业编码',
  `party_b_name` varchar(200) NOT NULL COMMENT '业务关系 B 方名称',
  `business_relation_type` varchar(40) NOT NULL COMMENT '业务关系类型，如供应商、服务或融资',
  `goods_service_direction` varchar(20) NOT NULL DEFAULT 'unknown' COMMENT '商品或服务流向：a_to_b、b_to_a 或 unknown',
  `fund_direction` varchar(20) NOT NULL DEFAULT 'unknown' COMMENT '资金流向：a_to_b、b_to_a 或 unknown',
  `amount` decimal(20,2) DEFAULT NULL COMMENT '业务或资金金额，按本行币种计价',
  `currency` varchar(8) NOT NULL DEFAULT 'CNY' COMMENT '金额币种，不跨币种直接汇总',
  `period_start` date DEFAULT NULL COMMENT '业务关系统计区间开始日期',
  `period_end` date DEFAULT NULL COMMENT '业务关系统计区间结束日期',
  `relation_strength` float NOT NULL COMMENT '关系强度评分',
  `risk_weight` float NOT NULL COMMENT '关系风险传导权重',
  `confidence` float NOT NULL COMMENT '证据可信度评分',
  `related_party_flag` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否关联交易',
  `report_id` varchar(100) NOT NULL DEFAULT '' COMMENT '尽调报告编号',
  `evidence_page` int(11) DEFAULT NULL COMMENT '尽调报告证据页码',
  `evidence_source` varchar(100) NOT NULL COMMENT '证据来源系统或 simulation 模拟标记',
  `evidence_ref` varchar(500) NOT NULL DEFAULT '' COMMENT '证据引用或来源记录标识',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_bsg_business_fund_relation_edge` (`party_a_code`,`party_b_code`,`business_relation_type`,`report_id`),
  KEY `ix_bsg_business_fund_party_a` (`party_a_code`),
  KEY `ix_bsg_business_fund_party_b` (`party_b_code`),
  KEY `ix_bsg_business_fund_type` (`business_relation_type`),
  KEY `ix_bsg_business_fund_report` (`report_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='尽调业务与资金往来关系，方向与证据逐条保留';

CREATE TABLE `bsg_customer_exposure` (
  `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  `owner_customer_code` varchar(64) NOT NULL COMMENT '敞口持有人编码，不能与交易对手颠倒',
  `owner_customer_name` varchar(200) NOT NULL COMMENT '敞口持有人名称',
  `counterparty_customer_code` varchar(64) NOT NULL COMMENT '敞口交易对手企业编码',
  `counterparty_customer_name` varchar(200) NOT NULL COMMENT '敞口交易对手名称',
  `exposure_type` varchar(40) NOT NULL COMMENT '敞口类型，如 CREDIT 或 GUARANTEE',
  `instrument_type` varchar(80) NOT NULL COMMENT '金融工具或业务品种',
  `currency` varchar(8) NOT NULL DEFAULT 'CNY' COMMENT '金额币种，不跨币种直接汇总',
  `exposure_amount` decimal(20,2) NOT NULL COMMENT '通用敞口金额，不代表明确的未提款授信',
  `utilized_amount` decimal(20,2) NOT NULL COMMENT '通用敞口已用金额',
  `secured_amount` decimal(20,2) NOT NULL COMMENT '已担保或抵质押覆盖金额',
  `overdue_amount` decimal(20,2) NOT NULL COMMENT '逾期金额',
  `provision_amount` decimal(20,2) NOT NULL COMMENT '拨备金额',
  `days_past_due` int(11) NOT NULL COMMENT '逾期天数',
  `maturity_date` date DEFAULT NULL COMMENT '业务到期日',
  `risk_classification` varchar(40) NOT NULL COMMENT '台账风险分类',
  `collateral_type` varchar(120) NOT NULL COMMENT '担保或抵质押类型',
  `confidence` float NOT NULL COMMENT '证据可信度评分',
  `evidence_source` varchar(100) NOT NULL COMMENT '证据来源系统或 simulation 模拟标记',
  `evidence_ref` varchar(500) NOT NULL COMMENT '证据引用或来源记录标识',
  `as_of_date` date NOT NULL COMMENT '业务快照日期',
  `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  KEY `ix_bsg_exposure_as_of` (`as_of_date`),
  KEY `ix_bsg_exposure_counterparty` (`counterparty_customer_code`),
  KEY `ix_bsg_exposure_owner` (`owner_customer_code`),
  KEY `ix_bsg_exposure_type` (`exposure_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='通用企业风险敞口，供原敞口查询工具使用，不作为银行客户身份证明';

CREATE TABLE `bsg_bank_customer` (
  `id` varchar(36) NOT NULL COMMENT '客户身份版本主键',
  `bank_code` varchar(64) NOT NULL COMMENT '银行机构编码，如 HANGZHOU_BANK',
  `bank_customer_id` varchar(64) NOT NULL COMMENT '银行内部客户号，不是图谱企业编码',
  `entity_code` varchar(64) NOT NULL COMMENT '关联图谱中的企业精确编码',
  `unified_social_credit_code` varchar(18) DEFAULT NULL COMMENT '统一社会信用代码，模拟企业可为空',
  `customer_name` varchar(200) NOT NULL COMMENT '客户名称，名称不能作为自动匹配依据',
  `customer_status` varchar(20) NOT NULL COMMENT '身份状态：active 有效，inactive 无效',
  `valid_from` date NOT NULL COMMENT '该身份版本生效日期，含当日',
  `valid_to` date DEFAULT NULL COMMENT '该身份版本失效日期，不含当日，空表示无截止',
  `source_system` varchar(100) NOT NULL COMMENT '客户主数据来源系统',
  `source_ref` varchar(500) NOT NULL COMMENT '来源记录或证据标识',
  `simulated` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否模拟客户身份，不可用于真实业务结论',
  `synced_at` datetime NOT NULL COMMENT '源数据同步时间，UTC',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间，UTC',
  `industry_code` varchar(32) DEFAULT NULL COMMENT '行业分类编码，演示使用自定义分类',
  `industry_name` varchar(80) DEFAULT NULL COMMENT '行业名称，仅同业不构成风险传导证据',
  `region_name` varchar(80) DEFAULT NULL COMMENT '企业主要经营地区',
  `customer_size` varchar(20) DEFAULT NULL COMMENT '企业规模：large、medium 或 small',
  `credit_rating` varchar(20) DEFAULT NULL COMMENT '客户内部评级，模拟评级不代表真实银行判断',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_bank_customer_version` (`bank_code`,`bank_customer_id`,`valid_from`),
  KEY `ix_bank_customer_entity_date` (`bank_code`,`entity_code`,`valid_from`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='银行客户身份历史版本与图谱企业编码映射';

CREATE TABLE `bsg_bank_credit_snapshot_batch` (
  `id` varchar(36) NOT NULL COMMENT '授信快照同步批次主键',
  `bank_code` varchar(64) NOT NULL COMMENT '快照所属银行机构编码',
  `as_of_date` date NOT NULL COMMENT '业务快照日期，不使用当前日期替代',
  `batch_status` varchar(20) NOT NULL COMMENT '批次状态：loading 加载中，completed 已完成，failed 失败',
  `customer_data_complete` tinyint(1) NOT NULL DEFAULT '0' COMMENT '该日期客户身份数据是否覆盖完整',
  `credit_data_complete` tinyint(1) NOT NULL DEFAULT '0' COMMENT '该日期授信数据是否覆盖已用信、未提款和表外全部范围',
  `source_system` varchar(100) NOT NULL COMMENT '同步数据来源系统',
  `source_ref` varchar(500) NOT NULL COMMENT '同步批次来源及核验依据',
  `simulated` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否模拟批次',
  `synced_at` datetime NOT NULL COMMENT '源数据同步时间，UTC',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间，UTC',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_bank_credit_batch_date` (`bank_code`,`as_of_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='银行按业务日期的客户和授信数据覆盖与同步批次';

CREATE TABLE `bsg_bank_credit_facility_snapshot` (
  `id` varchar(36) NOT NULL COMMENT '授信业务快照主键',
  `batch_id` varchar(36) NOT NULL COMMENT '同步批次主键，机构和日期由批次确定',
  `customer_id` varchar(36) NOT NULL COMMENT '客户身份历史版本主键，必须在快照日期有效',
  `facility_id` varchar(100) NOT NULL COMMENT '授信合同或业务编号，同一批次不能重复',
  `facility_status` varchar(20) NOT NULL COMMENT '业务状态：active，suspended，expired，closed 或 cancelled；正余额仍需排查',
  `product_type` varchar(80) NOT NULL COMMENT '业务类型，如贷款、授信额度、保函',
  `currency` varchar(8) NOT NULL COMMENT '金额币种，禁止跨币种直接汇总',
  `granted_limit` decimal(20,2) DEFAULT NULL COMMENT '批准授信额度，空表示未知，不能与已用信重复相加',
  `drawn_balance` decimal(20,2) DEFAULT NULL COMMENT '已用信余额，空表示来源缺失',
  `undrawn_amount` decimal(20,2) DEFAULT NULL COMMENT '可用未提款授信，源系统明确提供，禁止以额度减余额推算',
  `off_balance_amount` decimal(20,2) DEFAULT NULL COMMENT '表外业务金额，如保函，空表示来源缺失',
  `maturity_date` date DEFAULT NULL COMMENT '业务到期日期，到期但有余额仍纳入排查',
  `source_system` varchar(100) NOT NULL COMMENT '授信数据来源系统',
  `source_ref` varchar(500) NOT NULL COMMENT '授信记录或证据标识',
  `simulated` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否模拟授信业务',
  `synced_at` datetime NOT NULL COMMENT '源数据同步时间，UTC',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间，UTC',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间，UTC',
  `metadata_json` json DEFAULT NULL COMMENT '业务风险扩展资料、敞口记录引用、财务样本及模拟数据集标记',
  PRIMARY KEY (`id`) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY `uq_bank_facility_batch` (`batch_id`,`facility_id`),
  KEY `ix_bank_facility_customer` (`customer_id`,`batch_id`),
  CONSTRAINT `fk_bank_facility_batch` FOREIGN KEY (`batch_id`) REFERENCES `bsg_bank_credit_snapshot_batch` (`id`),
  CONSTRAINT `fk_bank_facility_customer` FOREIGN KEY (`customer_id`) REFERENCES `bsg_bank_customer` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='银行逐授信业务快照，分别保留已用信、未提款和表外金额';

-- 通用聊天会话与消息，独立于分析工作流。
CREATE TABLE IF NOT EXISTS jng_chat_conversation (
    id VARCHAR(36) NOT NULL COMMENT '聊天会话 UUID',
    title VARCHAR(300) NOT NULL COMMENT '聊天标题',
    model_name VARCHAR(128) NOT NULL COMMENT '最近使用的聊天模型',
    summary_text MEDIUMTEXT DEFAULT NULL COMMENT '较早历史的模型摘要',
    summary_through INT NOT NULL DEFAULT 0 COMMENT '摘要覆盖的消息序号',
    active_request_id VARCHAR(36) DEFAULT NULL COMMENT '当前生成请求 UUID，用于串行化和过期保护',
    active_since DATETIME DEFAULT NULL COMMENT '当前生成开始时间 UTC',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间 UTC',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间 UTC',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='持久化多轮聊天会话';

CREATE TABLE IF NOT EXISTS jng_chat_message (
    id VARCHAR(36) NOT NULL COMMENT '消息 UUID',
    conversation_id VARCHAR(36) NOT NULL COMMENT '所属聊天会话 UUID',
    sequence_no INT NOT NULL COMMENT '会话内递增序号',
    role VARCHAR(20) NOT NULL COMMENT 'user 或 assistant',
    content MEDIUMTEXT NOT NULL COMMENT '消息正文或智能体结果',
    request_id VARCHAR(36) NOT NULL COMMENT '客户端请求 UUID，重复提交幂等',
    agent_id VARCHAR(36) DEFAULT NULL COMMENT '本轮显式指定的智能体 UUID',
    task_session_id VARCHAR(36) DEFAULT NULL COMMENT '关联的分析任务 UUID',
    model_name VARCHAR(128) NOT NULL COMMENT '本轮选择的模型',
    status VARCHAR(20) NOT NULL COMMENT 'pending、succeeded 或 failed',
    error_message VARCHAR(500) DEFAULT NULL COMMENT '失败提示',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间 UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uq_chat_sequence (conversation_id, sequence_no),
    UNIQUE KEY uq_chat_request_role (conversation_id, request_id, role),
    KEY ix_chat_task (task_session_id),
    CONSTRAINT fk_chat_message_conversation FOREIGN KEY (conversation_id)
        REFERENCES jng_chat_conversation (id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_message_task FOREIGN KEY (task_session_id)
        REFERENCES jng_agent_session (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='聊天消息、幂等请求及智能体任务引用';

CREATE TABLE `bsg_customer_risk_profile_snapshot` (
    `cust_no` VARCHAR(64) NOT NULL COMMENT '行内客户号',
    `cust_name` VARCHAR(200) NOT NULL COMMENT '客户名称',
    `cust_type` VARCHAR(20) NOT NULL COMMENT '客户类型：个人、企业',
    `agreement_no` VARCHAR(100) NOT NULL COMMENT '当前生效授信协议号',
    `exposure_amount` DECIMAL(20,2) DEFAULT NULL COMMENT '客户在该日期、该币种下的敞口；NULL表示未知，0表示明确为零',
    `currency` VARCHAR(8) NOT NULL COMMENT '敞口币种，例如CNY、USD，不同币种分别保存',
    `industry_agg` TEXT DEFAULT NULL COMMENT '标准化行业集合，使用中文分号；分隔，去重且首尾不带分隔符',
    `source_batch_no` VARCHAR(100) NOT NULL COMMENT '来源数据批次号，用于加工核验和追溯',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录更新时间',
    PRIMARY KEY (`cust_no`),
    KEY `idx_source_batch` (`source_batch_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='客户舆情排查宽表：客户范围、行业聚合及敞口日期快照';