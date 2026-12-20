-- 适用于已有 V0013 及合并版运行锁、任务排队字段的库。在部署 M1 后端前手工执行。
ALTER TABLE `jng_agent_session` MODIFY COLUMN `status` varchar(24) NOT NULL COMMENT '对象状态：queued/running/waiting_human/waiting_async_job/succeeded/failed/stopped/cancelled';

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
