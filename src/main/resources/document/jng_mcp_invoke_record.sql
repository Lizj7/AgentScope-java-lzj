-- 智能体调用mcp工具记录表：每次被 @McpToolInvoke 标记的 MCP 数据端点调用落一条记录，无论成功或失败。
CREATE TABLE `jng_mcp_invoke_record` (
    `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '序号',
    `conversation_id` varchar(64) DEFAULT NULL COMMENT '用户对话会话ID(jng_chat_conversation)',
    `session_id` varchar(64) DEFAULT NULL COMMENT '智能体任务会话ID(jng_agent_session)',
    `run_id` varchar(64) DEFAULT NULL COMMENT '任务执行段ID(jng_agent_run)',
    `method_name` varchar(200) NOT NULL COMMENT '被调用方法(类简名#方法名)',
    `url_path` varchar(255) DEFAULT NULL COMMENT '请求路径',
    `request_body` mediumtext DEFAULT NULL COMMENT '方法入参(JSON)',
    `response_body` mediumtext DEFAULT NULL COMMENT '方法出参(JSON)',
    `execution_status` varchar(20) DEFAULT NULL COMMENT '执行状态:success/failed',
    `error_message` varchar(2000) DEFAULT NULL COMMENT '错误信息(失败时)',
    `cost_ms` bigint(20) DEFAULT NULL COMMENT '耗时(毫秒)',
    `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '调用时间',
    PRIMARY KEY (`id`),
    KEY `idx_jng_mcp_inv_rec_conv` (`conversation_id`),
    KEY `idx_jng_mcp_inv_rec_sess` (`session_id`),
    KEY `idx_jng_mcp_inv_rec_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='智能体调用mcp工具记录表';
