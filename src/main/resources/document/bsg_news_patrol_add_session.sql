-- 舆情排查报表与排查名单新增 session_id 字段：产生本报表/名单的智能体会话ID，用于溯源。
-- /whiteList/mcp/riskPatrol/newsSaveData 落表时由 MCP 侧透传填充；允许 NULL，存量旧数据不受影响。
ALTER TABLE `bsg_news_patrol_report`
    ADD COLUMN session_id VARCHAR(64) DEFAULT NULL COMMENT '产生本报表的智能体会话ID';

ALTER TABLE `bsg_news_patrol_customers`
    ADD COLUMN session_id VARCHAR(64) DEFAULT NULL COMMENT '智能体会话ID（冗余自所属报表）';
