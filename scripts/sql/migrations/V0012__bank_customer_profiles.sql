-- 支持跨行业模拟排查，新增字段均可空，历史记录和原金额不改写。
ALTER TABLE bsg_bank_customer
    ADD COLUMN IF NOT EXISTS industry_code VARCHAR(32) DEFAULT NULL COMMENT '行业分类编码，演示使用自定义分类';

ALTER TABLE bsg_bank_customer
    ADD COLUMN IF NOT EXISTS industry_name VARCHAR(80) DEFAULT NULL COMMENT '行业名称，仅同业不构成风险传导证据';

ALTER TABLE bsg_bank_customer
    ADD COLUMN IF NOT EXISTS region_name VARCHAR(80) DEFAULT NULL COMMENT '企业主要经营地区';

ALTER TABLE bsg_bank_customer
    ADD COLUMN IF NOT EXISTS customer_size VARCHAR(20) DEFAULT NULL COMMENT '企业规模：large、medium 或 small';

ALTER TABLE bsg_bank_customer
    ADD COLUMN IF NOT EXISTS credit_rating VARCHAR(20) DEFAULT NULL COMMENT '客户内部评级，模拟评级不代表真实银行判断';

ALTER TABLE bsg_bank_credit_facility_snapshot
    ADD COLUMN IF NOT EXISTS metadata_json JSON DEFAULT NULL COMMENT '业务风险扩展资料、敞口记录引用、财务样本及模拟数据集标记';
