-- 依据当前 TiDB SHOW CREATE TABLE 生成，仅增加注释，保留类型、默认值、索引和外键。

ALTER TABLE `bsg_business_fund_relation`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `party_a_code` varchar(64) NOT NULL COMMENT '业务关系 A 方企业编码',
  MODIFY COLUMN `party_a_name` varchar(200) NOT NULL COMMENT '业务关系 A 方名称',
  MODIFY COLUMN `party_b_code` varchar(64) NOT NULL COMMENT '业务关系 B 方企业编码',
  MODIFY COLUMN `party_b_name` varchar(200) NOT NULL COMMENT '业务关系 B 方名称',
  MODIFY COLUMN `business_relation_type` varchar(40) NOT NULL COMMENT '业务关系类型，如供应商、服务或融资',
  MODIFY COLUMN `goods_service_direction` varchar(20) NOT NULL DEFAULT 'unknown' COMMENT '商品或服务流向：a_to_b、b_to_a 或 unknown',
  MODIFY COLUMN `fund_direction` varchar(20) NOT NULL DEFAULT 'unknown' COMMENT '资金流向：a_to_b、b_to_a 或 unknown',
  MODIFY COLUMN `amount` decimal(20,2) DEFAULT NULL COMMENT '业务或资金金额，按本行币种计价',
  MODIFY COLUMN `currency` varchar(8) NOT NULL DEFAULT 'CNY' COMMENT '金额币种，不跨币种直接汇总',
  MODIFY COLUMN `period_start` date DEFAULT NULL COMMENT '业务关系统计区间开始日期',
  MODIFY COLUMN `period_end` date DEFAULT NULL COMMENT '业务关系统计区间结束日期',
  MODIFY COLUMN `relation_strength` float NOT NULL COMMENT '关系强度评分',
  MODIFY COLUMN `risk_weight` float NOT NULL COMMENT '关系风险传导权重',
  MODIFY COLUMN `confidence` float NOT NULL COMMENT '证据可信度评分',
  MODIFY COLUMN `related_party_flag` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否关联交易',
  MODIFY COLUMN `report_id` varchar(100) NOT NULL DEFAULT '' COMMENT '尽调报告编号',
  MODIFY COLUMN `evidence_page` int(11) DEFAULT NULL COMMENT '尽调报告证据页码',
  MODIFY COLUMN `evidence_source` varchar(100) NOT NULL COMMENT '证据来源系统或 simulation 模拟标记',
  MODIFY COLUMN `evidence_ref` varchar(500) NOT NULL DEFAULT '' COMMENT '证据引用或来源记录标识',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  COMMENT = '尽调业务与资金往来关系，方向与证据逐条保留';

ALTER TABLE `bsg_corporate_relation`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `source_entity_code` varchar(64) NOT NULL COMMENT '工商关系来源企业编码',
  MODIFY COLUMN `source_entity_name` varchar(200) NOT NULL COMMENT '工商关系来源企业名称',
  MODIFY COLUMN `target_entity_code` varchar(64) NOT NULL COMMENT '工商关系目标企业编码',
  MODIFY COLUMN `target_entity_name` varchar(200) NOT NULL COMMENT '工商关系目标企业名称',
  MODIFY COLUMN `relation_type` varchar(40) NOT NULL COMMENT '工商、股权或控制关系类型',
  MODIFY COLUMN `relation_direction` varchar(20) NOT NULL DEFAULT 'directed' COMMENT '关系方向：directed 或 undirected',
  MODIFY COLUMN `ownership_pct` decimal(8,4) DEFAULT NULL COMMENT '持股比例百分数',
  MODIFY COLUMN `relation_strength` float NOT NULL COMMENT '关系强度评分',
  MODIFY COLUMN `risk_weight` float NOT NULL COMMENT '关系风险传导权重',
  MODIFY COLUMN `confidence` float NOT NULL COMMENT '证据可信度评分',
  MODIFY COLUMN `evidence_source` varchar(100) NOT NULL COMMENT '证据来源系统或 simulation 模拟标记',
  MODIFY COLUMN `evidence_ref` varchar(500) NOT NULL DEFAULT '' COMMENT '证据引用或来源记录标识',
  MODIFY COLUMN `valid_from` datetime DEFAULT NULL COMMENT '关系生效时间，UTC',
  MODIFY COLUMN `valid_to` datetime DEFAULT NULL COMMENT '关系截止时间，UTC',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  COMMENT = '企业工商、股权及控制关系图谱';

ALTER TABLE `bsg_customer_exposure`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `owner_customer_code` varchar(64) NOT NULL COMMENT '敞口持有人编码，不能与交易对手颠倒',
  MODIFY COLUMN `owner_customer_name` varchar(200) NOT NULL COMMENT '敞口持有人名称',
  MODIFY COLUMN `counterparty_customer_code` varchar(64) NOT NULL COMMENT '敞口交易对手企业编码',
  MODIFY COLUMN `counterparty_customer_name` varchar(200) NOT NULL COMMENT '敞口交易对手名称',
  MODIFY COLUMN `exposure_type` varchar(40) NOT NULL COMMENT '敞口类型，如 CREDIT 或 GUARANTEE',
  MODIFY COLUMN `instrument_type` varchar(80) NOT NULL COMMENT '金融工具或业务品种',
  MODIFY COLUMN `currency` varchar(8) NOT NULL DEFAULT 'CNY' COMMENT '金额币种，不跨币种直接汇总',
  MODIFY COLUMN `exposure_amount` decimal(20,2) NOT NULL COMMENT '通用敞口金额，不代表明确的未提款授信',
  MODIFY COLUMN `utilized_amount` decimal(20,2) NOT NULL COMMENT '通用敞口已用金额',
  MODIFY COLUMN `secured_amount` decimal(20,2) NOT NULL COMMENT '已担保或抵质押覆盖金额',
  MODIFY COLUMN `overdue_amount` decimal(20,2) NOT NULL COMMENT '逾期金额',
  MODIFY COLUMN `provision_amount` decimal(20,2) NOT NULL COMMENT '拨备金额',
  MODIFY COLUMN `days_past_due` int(11) NOT NULL COMMENT '逾期天数',
  MODIFY COLUMN `maturity_date` date DEFAULT NULL COMMENT '业务到期日',
  MODIFY COLUMN `risk_classification` varchar(40) NOT NULL COMMENT '台账风险分类',
  MODIFY COLUMN `collateral_type` varchar(120) NOT NULL COMMENT '担保或抵质押类型',
  MODIFY COLUMN `confidence` float NOT NULL COMMENT '证据可信度评分',
  MODIFY COLUMN `evidence_source` varchar(100) NOT NULL COMMENT '证据来源系统或 simulation 模拟标记',
  MODIFY COLUMN `evidence_ref` varchar(500) NOT NULL COMMENT '证据引用或来源记录标识',
  MODIFY COLUMN `as_of_date` date NOT NULL COMMENT '业务快照日期',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  COMMENT = '通用企业风险敞口，供原敞口查询工具使用，不作为银行客户身份证明';

ALTER TABLE `jng_agent_message`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  MODIFY COLUMN `sequence_no` int(11) NOT NULL COMMENT '父对象内单调递增顺序号',
  MODIFY COLUMN `role` varchar(20) NOT NULL COMMENT '消息角色，如 user、assistant 或 tool',
  MODIFY COLUMN `content` text NOT NULL COMMENT '文本内容或资源正文',
  MODIFY COLUMN `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  COMMENT = '智能体会话消息与顺序记录';

ALTER TABLE `jng_agent_run`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  MODIFY COLUMN `run_type` varchar(24) NOT NULL COMMENT '执行类型，如初始执行或恢复',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `input_text` text NOT NULL COMMENT '用户输入内容',
  MODIFY COLUMN `output_text` text DEFAULT NULL COMMENT '执行输出正文',
  MODIFY COLUMN `error_message` text DEFAULT NULL COMMENT '本次执行错误信息',
  MODIFY COLUMN `model_name` varchar(128) NOT NULL COMMENT '模型名称',
  MODIFY COLUMN `started_at` datetime DEFAULT NULL COMMENT '执行开始时间，UTC',
  MODIFY COLUMN `finished_at` datetime DEFAULT NULL COMMENT '执行完成时间，UTC',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  MODIFY COLUMN `session_id` varchar(36) DEFAULT NULL COMMENT '所属会话主键',
  COMMENT = '智能体单次执行记录，关联会话和智能体';

ALTER TABLE `jng_agent_run_event`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `run_id` varchar(36) NOT NULL COMMENT '智能体单次执行主键',
  MODIFY COLUMN `sequence_no` int(11) NOT NULL COMMENT '父对象内单调递增顺序号',
  MODIFY COLUMN `event_type` varchar(32) NOT NULL COMMENT '运行事件类型',
  MODIFY COLUMN `payload_json` json NOT NULL COMMENT '执行事件结构化载荷',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  COMMENT = '智能体执行事件日志与工具调用记录';

ALTER TABLE `jng_agent_session`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  MODIFY COLUMN `title` varchar(300) NOT NULL COMMENT '会话标题',
  MODIFY COLUMN `status` varchar(24) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `current_stage` varchar(128) DEFAULT NULL COMMENT '会话当前工作流阶段编码',
  MODIFY COLUMN `input_text` text NOT NULL COMMENT '用户输入内容',
  MODIFY COLUMN `output_text` text DEFAULT NULL COMMENT '执行输出正文',
  MODIFY COLUMN `state_json` json DEFAULT NULL COMMENT 'AgentScope 可恢复运行状态与检查点',
  MODIFY COLUMN `binding_snapshot_json` json NOT NULL COMMENT '创建会话时固定的模型、SKILL 和 MCP 配置快照',
  MODIFY COLUMN `started_at` datetime DEFAULT NULL COMMENT '执行开始时间，UTC',
  MODIFY COLUMN `finished_at` datetime DEFAULT NULL COMMENT '执行完成时间，UTC',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  MODIFY COLUMN `workflow_spec_json` json DEFAULT NULL COMMENT '创建会话时固定的工作流定义',
  MODIFY COLUMN `workflow_state_json` json DEFAULT NULL COMMENT '工作流当前阶段和推进状态',
  COMMENT = '智能体会话、绑定快照与可恢复状态';

ALTER TABLE `jng_agent_stage_result`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  MODIFY COLUMN `run_id` varchar(36) NOT NULL COMMENT '智能体单次执行主键',
  MODIFY COLUMN `sequence_no` int(11) NOT NULL COMMENT '父对象内单调递增顺序号',
  MODIFY COLUMN `stage_code` varchar(128) NOT NULL COMMENT '工作流阶段编码',
  MODIFY COLUMN `stage_name` varchar(160) NOT NULL COMMENT '阶段显示名称',
  MODIFY COLUMN `status` varchar(24) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `summary` text NOT NULL COMMENT '阶段结论摘要',
  MODIFY COLUMN `content_markdown` text NOT NULL COMMENT '阶段报告 Markdown 正文',
  MODIFY COLUMN `data_json` json NOT NULL COMMENT '阶段结构化数据与证据',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  COMMENT = '智能体工作流阶段输出与证据数据';

ALTER TABLE `jng_human_interaction`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  MODIFY COLUMN `run_id` varchar(36) NOT NULL COMMENT '智能体单次执行主键',
  MODIFY COLUMN `reply_id` varchar(64) NOT NULL COMMENT '外部交互回复标识',
  MODIFY COLUMN `tool_call_id` varchar(64) NOT NULL COMMENT 'SDK 工具调用标识',
  MODIFY COLUMN `tool_name` varchar(128) NOT NULL COMMENT '工具名称',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `request_json` json NOT NULL COMMENT '人工审核请求及候选证据',
  MODIFY COLUMN `response_json` json DEFAULT NULL COMMENT '人工审核响应与确认数据',
  MODIFY COLUMN `responded_at` datetime DEFAULT NULL COMMENT '人工响应时间，UTC',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  COMMENT = '人工审核请求、响应与交互状态';

ALTER TABLE `jng_skill_builder_asset`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  MODIFY COLUMN `resource_type` varchar(20) NOT NULL COMMENT '资源类型，如脚本、参考资料或资产',
  MODIFY COLUMN `relative_path` varchar(500) NOT NULL COMMENT 'SKILL 包内资源相对路径',
  MODIFY COLUMN `content` text NOT NULL COMMENT '文本内容或资源正文',
  MODIFY COLUMN `media_type` varchar(120) NOT NULL COMMENT '资源 MIME 类型',
  MODIFY COLUMN `size_bytes` int(11) NOT NULL COMMENT '资源大小，字节',
  MODIFY COLUMN `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `object_key` varchar(500) DEFAULT NULL COMMENT '对象存储键，历史内联资源可为空',
  COMMENT = 'SKILL 构建会话的资源草稿与对象存储引用';

ALTER TABLE `jng_skill_builder_message`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `session_id` varchar(36) NOT NULL COMMENT '所属会话主键',
  MODIFY COLUMN `sequence_no` int(11) NOT NULL COMMENT '父对象内单调递增顺序号',
  MODIFY COLUMN `role` varchar(20) NOT NULL COMMENT '消息角色，如 user、assistant 或 tool',
  MODIFY COLUMN `content` text NOT NULL COMMENT '文本内容或资源正文',
  MODIFY COLUMN `metadata_json` json NOT NULL COMMENT '扩展元数据，保留模拟标记与未知字段',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  COMMENT = 'SKILL 构建会话消息记录';

ALTER TABLE `jng_skill_builder_session`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `title` varchar(300) NOT NULL COMMENT '会话标题',
  MODIFY COLUMN `status` varchar(24) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `suggested_name` varchar(128) NOT NULL COMMENT '构建器建议的内部名称',
  MODIFY COLUMN `suggested_display_name` varchar(160) NOT NULL COMMENT '构建器建议的显示名称',
  MODIFY COLUMN `suggested_description` text NOT NULL COMMENT '构建器建议的 SKILL 描述',
  MODIFY COLUMN `draft_markdown` text NOT NULL COMMENT 'SKILL 构建草稿 Markdown',
  MODIFY COLUMN `readiness` int(11) NOT NULL COMMENT 'SKILL 草稿就绪评分，0 到 100',
  MODIFY COLUMN `missing_information_json` json NOT NULL COMMENT '构建 SKILL 尚缺信息数组',
  MODIFY COLUMN `resource_structure_json` json NOT NULL COMMENT '草稿资源结构',
  MODIFY COLUMN `published_skill_id` varchar(36) DEFAULT NULL COMMENT '构建结果发布的 SKILL 主键',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  MODIFY COLUMN `suggested_skill_type` varchar(24) NOT NULL DEFAULT 'capability' COMMENT '构建器建议的 SKILL 类型',
  COMMENT = 'SKILL 构建草稿、就绪程度与发布状态';

ALTER TABLE `pmg_agent`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `name` varchar(128) NOT NULL COMMENT '唯一内部名称',
  MODIFY COLUMN `description` varchar(500) NOT NULL DEFAULT '' COMMENT '说明或描述',
  MODIFY COLUMN `system_prompt` text NOT NULL COMMENT '智能体系统提示词',
  MODIFY COLUMN `model_provider` varchar(32) NOT NULL COMMENT '模型服务提供方',
  MODIFY COLUMN `model_name` varchar(128) NOT NULL COMMENT '模型名称',
  MODIFY COLUMN `temperature` float DEFAULT NULL COMMENT '模型采样温度，空使用模型默认',
  MODIFY COLUMN `max_iterations` int(11) NOT NULL COMMENT '模型工具循环最大迭代次数',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  COMMENT = '智能体配置、模型参数与系统提示词';

ALTER TABLE `pmg_agent_mcp_binding`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  MODIFY COLUMN `mcp_server_id` varchar(36) NOT NULL COMMENT 'MCP 服务主键',
  MODIFY COLUMN `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '绑定是否启用',
  MODIFY COLUMN `tool_allowlist_json` json NOT NULL COMMENT '允许调用的工具名数组',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  COMMENT = '智能体与 MCP 服务绑定及工具白名单';

ALTER TABLE `pmg_agent_skill_binding`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `agent_id` varchar(36) NOT NULL COMMENT '智能体主键',
  MODIFY COLUMN `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  MODIFY COLUMN `skill_version_id` varchar(36) NOT NULL COMMENT '固定 SKILL 版本主键',
  MODIFY COLUMN `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '绑定是否启用',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  MODIFY COLUMN `binding_role` varchar(24) NOT NULL DEFAULT 'capability' COMMENT '绑定角色：orchestrator 主控或 capability 能力',
  COMMENT = '智能体与固定 SKILL 版本绑定及角色';

ALTER TABLE `pmg_mcp_server`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `name` varchar(128) NOT NULL COMMENT '唯一内部名称',
  MODIFY COLUMN `display_name` varchar(160) NOT NULL COMMENT '界面显示名称',
  MODIFY COLUMN `description` text NOT NULL COMMENT '说明或描述',
  MODIFY COLUMN `transport` varchar(20) NOT NULL COMMENT 'MCP 传输方式：stdio 或 HTTP',
  MODIFY COLUMN `command` varchar(500) DEFAULT NULL COMMENT 'stdio 服务启动命令',
  MODIFY COLUMN `args_json` json NOT NULL COMMENT 'MCP 进程启动参数数组',
  MODIFY COLUMN `url` varchar(1000) DEFAULT NULL COMMENT 'MCP 远程服务地址',
  MODIFY COLUMN `cwd` varchar(500) DEFAULT NULL COMMENT 'MCP 进程工作目录',
  MODIFY COLUMN `env_refs_json` json NOT NULL COMMENT '环境变量引用映射，仅存引用不存密钥',
  MODIFY COLUMN `header_env_refs_json` json NOT NULL COMMENT 'HTTP 请求头环境变量引用，不存密钥',
  MODIFY COLUMN `tool_allowlist_json` json NOT NULL COMMENT '允许调用的工具名数组',
  MODIFY COLUMN `execution_timeout` float NOT NULL COMMENT '工具执行超时秒数',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  COMMENT = 'MCP 服务连接配置及服务级工具白名单';

ALTER TABLE `pmg_skill`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `name` varchar(128) NOT NULL COMMENT '唯一内部名称',
  MODIFY COLUMN `display_name` varchar(160) NOT NULL COMMENT '界面显示名称',
  MODIFY COLUMN `description` text NOT NULL COMMENT '说明或描述',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `latest_version_id` varchar(36) DEFAULT NULL COMMENT '最新 SKILL 版本主键',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  MODIFY COLUMN `skill_type` varchar(24) NOT NULL DEFAULT 'capability' COMMENT 'SKILL 类型：orchestrator 或 capability',
  COMMENT = 'SKILL 基本信息与最新版本指针';

ALTER TABLE `pmg_skill_asset`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `skill_version_id` varchar(36) NOT NULL COMMENT '固定 SKILL 版本主键',
  MODIFY COLUMN `resource_type` varchar(20) NOT NULL COMMENT '资源类型，如脚本、参考资料或资产',
  MODIFY COLUMN `relative_path` varchar(500) NOT NULL COMMENT 'SKILL 包内资源相对路径',
  MODIFY COLUMN `content` text NOT NULL COMMENT '文本内容或资源正文',
  MODIFY COLUMN `media_type` varchar(120) NOT NULL COMMENT '资源 MIME 类型',
  MODIFY COLUMN `size_bytes` int(11) NOT NULL COMMENT '资源大小，字节',
  MODIFY COLUMN `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  MODIFY COLUMN `object_key` varchar(500) DEFAULT NULL COMMENT '对象存储键，历史内联资源可为空',
  COMMENT = '已发布 SKILL 版本的资源及对象存储引用';

ALTER TABLE `pmg_skill_mcp_requirement`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  MODIFY COLUMN `mcp_server_id` varchar(36) NOT NULL COMMENT 'MCP 服务主键',
  MODIFY COLUMN `required_tools_json` json NOT NULL COMMENT '依赖服务中必需的工具名数组',
  MODIFY COLUMN `required` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否必须满足此 MCP 依赖',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  COMMENT = 'SKILL 所依赖的 MCP 服务与必需工具';

ALTER TABLE `pmg_skill_version`
  MODIFY COLUMN `id` varchar(36) NOT NULL COMMENT '记录主键 UUID',
  MODIFY COLUMN `skill_id` varchar(36) NOT NULL COMMENT 'SKILL 主键',
  MODIFY COLUMN `version_no` int(11) NOT NULL COMMENT 'SKILL 内递增版本号',
  MODIFY COLUMN `markdown` text NOT NULL COMMENT '该版本 SKILL Markdown 正文',
  MODIFY COLUMN `checksum` varchar(64) NOT NULL COMMENT '资源内容 SHA-256 校验值',
  MODIFY COLUMN `status` varchar(20) NOT NULL COMMENT '对象状态，取值由相应业务流程定义',
  MODIFY COLUMN `change_note` varchar(500) NOT NULL DEFAULT '' COMMENT '版本变更说明',
  MODIFY COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间，UTC',
  MODIFY COLUMN `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录更新时间，UTC',
  COMMENT = '不可变 SKILL 版本正文、校验值与发布状态';
