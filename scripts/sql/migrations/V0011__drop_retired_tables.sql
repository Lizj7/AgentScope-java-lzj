-- 授权：2026-10-04 用户要求直接 DROP 不再使用的表。
-- 执行前必须确认新版关系查询已部署、两张关系表覆盖全部旧记录、没有活跃执行。
-- 本次核验旧关系 141 条与新表 59+82 条，编码/名称/类型/状态/元数据一致。
-- 原表结构与数据已备份至 data/db-backups/2026-10-04-retired-tables.sql。
-- 原敞口工具仍使用 bsg_customer_exposure，因此该表保留。
DROP TABLE IF EXISTS bsg_opinion_analysis;
DROP TABLE IF EXISTS bsg_opinion_document;
DROP TABLE IF EXISTS bsg_customer_relation;
DROP TABLE IF EXISTS pmg_schema_version;
