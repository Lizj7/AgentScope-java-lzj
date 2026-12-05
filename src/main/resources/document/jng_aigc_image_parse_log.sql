-- AIGC 图像识别留痕表：每次调用 /utility/imageParse/recognize 落一条记录，无论成功或失败。
CREATE TABLE `jng_aigc_image_parse_log` (
    `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '序号',
    `conversation_id` varchar(64) DEFAULT NULL COMMENT '会话ID',
    `file_name` varchar(255) DEFAULT NULL COMMENT '文件名',
    `file_size` bigint(64) DEFAULT NULL COMMENT '文件大小(字节)',
    `inside_url` varchar(1024) DEFAULT NULL COMMENT 'AIGC内网浏览地址',
    `session_id` varchar(64) DEFAULT NULL COMMENT 'AIGC会话ID',
    `model_name` varchar(100) DEFAULT NULL COMMENT '模型名称',
    `prompt` varchar(1024) DEFAULT NULL COMMENT '识别提示词',
    `result_text` text COMMENT '识别结果文本',
    `execution_status` varchar(20) DEFAULT NULL COMMENT '执行状态：success/failed',
    `error_message` varchar(2000) DEFAULT NULL COMMENT '错误信息(失败时)',
    `cost_ms` bigint(20) DEFAULT NULL COMMENT '耗时(毫秒)',
    `oper_no` varchar(20) DEFAULT NULL COMMENT '操作员编号',
    `node_no` varchar(20) DEFAULT NULL COMMENT '机构编号',
    `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='AIGC图像识别留痕表';
