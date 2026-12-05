-- 消息发送记录表：智能体任务完成后推送消息留痕，每次调用 pushMessage 落一条。
CREATE TABLE `jng_message_send_record` (
    `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '序号',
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
    PRIMARY KEY (`id`),
    KEY `idx_jng_msg_snd_rec_conv` (`conversation_id`),
    KEY `idx_jng_msg_snd_rec_sess` (`session_id`),
    KEY `idx_jng_msg_snd_rec_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='消息发送记录表';
