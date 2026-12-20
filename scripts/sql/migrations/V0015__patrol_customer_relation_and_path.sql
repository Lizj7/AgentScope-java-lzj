-- 适用于已存在排查名单表的 TiDB 库。在部署读取新字段的后端前手工执行，历史行保留 NULL。
ALTER TABLE `bsg_news_patrol_customers`
    ADD COLUMN IF NOT EXISTS `relation_desc` varchar(255) DEFAULT NULL COMMENT '关联关系（如：XX公司的上游供应商/控股子公司）',
    ADD COLUMN IF NOT EXISTS `conduction_path` varchar(1000) DEFAULT NULL COMMENT '风险传导路径（该企业对应的完整传导链）';
