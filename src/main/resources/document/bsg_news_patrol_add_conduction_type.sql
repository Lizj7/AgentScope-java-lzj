-- bsg_news_patrol_customers 新增 conduction_type 字段：传导类型。
-- /whiteList/mcp/riskPatrol/newsSaveData 落表时由 MCP 侧透传填充；允许 NULL，存量旧数据不受影响。
ALTER TABLE `bsg_news_patrol_customers`
    ADD COLUMN conduction_type VARCHAR(64) DEFAULT NULL COMMENT '传导类型';
