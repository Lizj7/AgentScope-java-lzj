-- V0009 后关系展示直接读取两张关系表，不再写旧混合关系表。
-- 银行业虚拟数据：8 家银行 + 24 家企业（含股东、金融子公司及产业客户）。

-- 全部名称、股权、业务金额和风险分类均为虚构。数据时点：2026-09-30。

-- 覆盖股份制银行、国有大型商业银行、城商行、农商行、政策性银行。

-- 依赖现有四张 bsg 表。确定性 ID + NOT EXISTS 支持重复执行，不修改已有记录。

-- 工商 24 条、业务资金 32 条、风险敞口 24 条；前端混合关系表同步 56 条。

START TRANSACTION;

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000001', 'SIM_JINLAN_HOLDING', '锦澜产业控股集团有限公司（模拟）', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.18, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-001', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"综合","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"股份制商业银行","target_region":"上海","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000001');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000002', 'SIM_YUANHENG_HOLDING', '远衡投资控股有限公司（模拟）', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.22, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-002', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"综合","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"股份制商业银行","target_region":"北京","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000002');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000003', 'SIM_YUANHENG_HOLDING', '远衡投资控股有限公司（模拟）', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.15, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-003', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"综合","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"股份制商业银行","target_region":"深圳","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000003');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000004', 'SIM_PUBLIC_CAPITAL', '启明国有资本运营有限公司（模拟）', 'SIM_GUOHENG_BANK', '国衡银行股份有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-004', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"国有资本投资运营","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"国有大型商业银行","target_region":"北京","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000004');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000005', 'SIM_PUBLIC_CAPITAL', '启明国有资本运营有限公司（模拟）', 'SIM_JIANGYUE_BANK', '江悦城市商业银行股份有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.35, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-005', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"国有资本投资运营","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"城市商业银行","target_region":"杭州","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000005');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000006', 'SIM_PUBLIC_CAPITAL', '启明国有资本运营有限公司（模拟）', 'SIM_RONGCHUAN_BANK', '蓉川城市商业银行股份有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.3, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-006', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"国有资本投资运营","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"城市商业银行","target_region":"成都","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000006');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000007', 'SIM_HEFENG_COOP', '禾丰农业产业集团有限公司（模拟）', 'SIM_HEFENG_BANK', '禾丰农村商业银行股份有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.25, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-007', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"农业","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"农村商业银行","target_region":"苏州","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000007');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000008', 'SIM_PUBLIC_CAPITAL', '启明国有资本运营有限公司（模拟）', 'SIM_HUAXING_POLICY_BANK', '华兴发展银行（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-008', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"国有资本投资运营","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"政策性银行","target_region":"北京","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000008');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000009', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_JINLAN_LEASING', '锦澜金融租赁有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-009', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000009');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000010', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_YUANHENG_WEALTH', '远衡理财有限责任公司（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-010', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000010');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000011', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_CHENGZE_CONSUMER', '承泽消费金融有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.6, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-011', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000011');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000012', 'SIM_GUOHENG_BANK', '国衡银行股份有限公司（模拟）', 'SIM_GUOHENG_INVESTMENT', '国衡金融资产投资有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-012', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"金融业","source_bank_type":"国有大型商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000012');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000013', 'SIM_XINGLAN_GROUP', '星澜制造集团有限公司（模拟）', 'SIM_XINGLAN_AUTO', '星澜汽车零部件有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.85, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-013', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"制造业","source_region":"苏州","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"汽车制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000013');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000014', 'SIM_XINGLAN_GROUP', '星澜制造集团有限公司（模拟）', 'SIM_XINGLAN_EQUIPMENT', '星澜精密装备有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-014', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"制造业","source_region":"苏州","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"专用设备制造业","target_region":"无锡","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000014');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000015', 'SIM_QINGHE_ENERGY', '清禾新能源集团有限公司（模拟）', 'SIM_QINGHE_SOLAR', '清禾光伏科技有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.8, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-015', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"新能源","source_region":"合肥","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"光伏设备制造业","target_region":"滁州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000015');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000016', 'SIM_QINGHE_ENERGY', '清禾新能源集团有限公司（模拟）', 'SIM_QINGHE_STORAGE', '清禾储能技术有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.75, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-016', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"新能源","source_region":"合肥","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"储能设备制造业","target_region":"常州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000016');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000017', 'SIM_YUNCHUAN_LOGISTICS', '云川物流集团有限公司（模拟）', 'SIM_YUNCHUAN_COLD', '云川冷链有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-017', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"运输业","source_region":"成都","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"冷链运输","target_region":"成都","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000017');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000018', 'SIM_JIANGYUE_URBAN', '江悦城市建设集团有限公司（模拟）', 'SIM_JIANGYUE_WATER', '江悦水务运营有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-018', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"基础设施建设","source_region":"杭州","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"水务","target_region":"杭州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000018');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000019', 'SIM_FENGSUI_FOOD', '丰穗食品集团有限公司（模拟）', 'SIM_FENGSUI_TRADE', '丰穗农产品贸易有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.9, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-019', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"食品制造业","source_region":"苏州","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"批发业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000019');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000020', 'SIM_JINLAN_HOLDING', '锦澜产业控股集团有限公司（模拟）', 'SIM_XINGLAN_GROUP', '星澜制造集团有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.65, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-020', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"综合","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000020');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000021', 'SIM_YUANHENG_HOLDING', '远衡投资控股有限公司（模拟）', 'SIM_QINGHE_ENERGY', '清禾新能源集团有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 0.55, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-021', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"综合","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"新能源","target_region":"合肥","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000021');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000022', 'SIM_PUBLIC_CAPITAL', '启明国有资本运营有限公司（模拟）', 'SIM_JIANGYUE_URBAN', '江悦城市建设集团有限公司（模拟）', 'EQUITY_HOLDING', 'directed', 1, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-022', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"国有资本投资运营","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"基础设施建设","target_region":"杭州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000022');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000023', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'INDUSTRY_PEER', 'directed', NULL, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-023', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"股份制商业银行","target_region":"北京","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000023');

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code, target_entity_name, relation_type, relation_direction, ownership_pct, relation_strength, risk_weight, confidence, evidence_source, evidence_ref, valid_from, valid_to, status, metadata_json
)
SELECT '31000000-0000-0000-0000-000000000024', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'INDUSTRY_PEER', 'directed', NULL, 0.85, 0.45, 0.96, 'simulation', '模拟工商登记 BANK-REG-024', '2026-01-01 00:00:00', NULL, 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"horizontal","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"股份制商业银行","target_region":"深圳","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_corporate_relation WHERE id = '31000000-0000-0000-0000-000000000024');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000001', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_XINGLAN_GROUP', '星澜制造集团有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 280000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, TRUE, 'DD-BANK-2026-001', 11, 'simulation', '模拟尽调报告 DD-BANK-2026-001 第11页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":280000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-001","report_page":11,"related_party":true,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000001');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000002', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_XINGLAN_AUTO', '星澜汽车零部件有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 90000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-002', 12, 'simulation', '模拟尽调报告 DD-BANK-2026-002 第12页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":90000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-002","report_page":12,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"汽车制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000002');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000003', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_XINGLAN_EQUIPMENT', '星澜精密装备有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 75000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-003', 13, 'simulation', '模拟尽调报告 DD-BANK-2026-003 第13页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":75000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-003","report_page":13,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"专用设备制造业","target_region":"无锡","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000003');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000004', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_QINGHE_ENERGY', '清禾新能源集团有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 360000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-004', 14, 'simulation', '模拟尽调报告 DD-BANK-2026-004 第14页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":360000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-004","report_page":14,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"新能源","target_region":"合肥","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000004');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000005', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_QINGHE_SOLAR', '清禾光伏科技有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 160000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-005', 15, 'simulation', '模拟尽调报告 DD-BANK-2026-005 第15页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":160000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-005","report_page":15,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"光伏设备制造业","target_region":"滁州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000005');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000006', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_QINGHE_STORAGE', '清禾储能技术有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 120000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-006', 16, 'simulation', '模拟尽调报告 DD-BANK-2026-006 第16页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":120000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-006","report_page":16,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"储能设备制造业","target_region":"常州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000006');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000007', 'SIM_RONGCHUAN_BANK', '蓉川城市商业银行股份有限公司（模拟）', 'SIM_YUNCHUAN_LOGISTICS', '云川物流集团有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 180000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-007', 17, 'simulation', '模拟尽调报告 DD-BANK-2026-007 第17页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":180000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-007","report_page":17,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"城市商业银行","source_region":"成都","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"运输业","target_region":"成都","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000007');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000008', 'SIM_RONGCHUAN_BANK', '蓉川城市商业银行股份有限公司（模拟）', 'SIM_YUNCHUAN_COLD', '云川冷链有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 65000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-008', 18, 'simulation', '模拟尽调报告 DD-BANK-2026-008 第18页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":65000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-008","report_page":18,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"城市商业银行","source_region":"成都","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"冷链运输","target_region":"成都","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000008');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000009', 'SIM_HUAXING_POLICY_BANK', '华兴发展银行（模拟）', 'SIM_JIANGYUE_URBAN', '江悦城市建设集团有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 520000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-009', 19, 'simulation', '模拟尽调报告 DD-BANK-2026-009 第19页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":520000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-009","report_page":19,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"政策性银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"基础设施建设","target_region":"杭州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000009');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000010', 'SIM_JIANGYUE_BANK', '江悦城市商业银行股份有限公司（模拟）', 'SIM_JIANGYUE_WATER', '江悦水务运营有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 110000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-010', 20, 'simulation', '模拟尽调报告 DD-BANK-2026-010 第20页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":110000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-010","report_page":20,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"城市商业银行","source_region":"杭州","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"水务","target_region":"杭州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000010');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000011', 'SIM_HEFENG_BANK', '禾丰农村商业银行股份有限公司（模拟）', 'SIM_FENGSUI_FOOD', '丰穗食品集团有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 85000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-011', 21, 'simulation', '模拟尽调报告 DD-BANK-2026-011 第21页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":85000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-011","report_page":21,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"农村商业银行","source_region":"苏州","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"食品制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000011');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000012', 'SIM_HEFENG_BANK', '禾丰农村商业银行股份有限公司（模拟）', 'SIM_FENGSUI_TRADE', '丰穗农产品贸易有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 40000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-012', 22, 'simulation', '模拟尽调报告 DD-BANK-2026-012 第22页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":40000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-012","report_page":22,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"农村商业银行","source_region":"苏州","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"批发业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000012');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000013', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_CHENXI_TECH', '晨曦数字科技有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 60000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-013', 23, 'simulation', '模拟尽调报告 DD-BANK-2026-013 第23页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":60000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-013","report_page":23,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"软件和信息技术服务业","target_region":"深圳","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000013');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000014', 'SIM_GUOHENG_BANK', '国衡银行股份有限公司（模拟）', 'SIM_ANLAN_PHARMA', '安澜医药有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 95000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-014', 24, 'simulation', '模拟尽调报告 DD-BANK-2026-014 第24页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":95000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-014","report_page":24,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"国有大型商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"医药制造业","target_region":"南京","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000014');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000015', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_DONGLING_PROPERTY', '东岭置业有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 210000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-015', 25, 'simulation', '模拟尽调报告 DD-BANK-2026-015 第25页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":210000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-015","report_page":25,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"房地产业","target_region":"武汉","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000015');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000016', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_HAIQIAO_TRADE', '海桥国际贸易有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 70000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-016', 26, 'simulation', '模拟尽调报告 DD-BANK-2026-016 第26页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":70000000,"transaction_type":"loan_disbursement","report_id":"DD-BANK-2026-016","report_page":26,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"批发业","target_region":"宁波","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000016');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000017', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_JIANGYUE_BANK', '江悦城市商业银行股份有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 200000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-017', 27, 'simulation', '模拟尽调报告 DD-BANK-2026-017 第27页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":200000000,"transaction_type":"interbank_lending","report_id":"DD-BANK-2026-017","report_page":27,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"城市商业银行","target_region":"杭州","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000017');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000018', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_RONGCHUAN_BANK', '蓉川城市商业银行股份有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 300000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-018', 28, 'simulation', '模拟尽调报告 DD-BANK-2026-018 第28页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":300000000,"transaction_type":"interbank_lending","report_id":"DD-BANK-2026-018","report_page":28,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"城市商业银行","target_region":"成都","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000018');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000019', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_HEFENG_BANK', '禾丰农村商业银行股份有限公司（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 400000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-019', 29, 'simulation', '模拟尽调报告 DD-BANK-2026-019 第29页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":400000000,"transaction_type":"interbank_lending","report_id":"DD-BANK-2026-019","report_page":29,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"农村商业银行","target_region":"苏州","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000019');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000020', 'SIM_GUOHENG_BANK', '国衡银行股份有限公司（模拟）', 'SIM_HUAXING_POLICY_BANK', '华兴发展银行（模拟）', 'FUNDS_TO', 'unknown', 'a_to_b', 500000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-020', 30, 'simulation', '模拟尽调报告 DD-BANK-2026-020 第30页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":500000000,"transaction_type":"interbank_lending","report_id":"DD-BANK-2026-020","report_page":30,"related_party":false,"flow_direction":"source_to_target","source_entity_type":"company","source_industry":"金融业","source_bank_type":"国有大型商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"政策性银行","target_region":"北京","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000020');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000021', 'SIM_XINGLAN_AUTO', '星澜汽车零部件有限公司（模拟）', 'SIM_XINGLAN_EQUIPMENT', '星澜精密装备有限公司（模拟）', 'SUPPLIER_TO', 'a_to_b', 'b_to_a', 4500000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, TRUE, 'DD-BANK-2026-021', 31, 'simulation', '模拟尽调报告 DD-BANK-2026-021 第31页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":4500000,"transaction_type":"trade_payment","report_id":"DD-BANK-2026-021","report_page":31,"related_party":true,"flow_direction":"target_to_source","source_entity_type":"company","source_industry":"汽车制造业","source_region":"苏州","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"专用设备制造业","target_region":"无锡","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000021');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000022', 'SIM_QINGHE_SOLAR', '清禾光伏科技有限公司（模拟）', 'SIM_QINGHE_STORAGE', '清禾储能技术有限公司（模拟）', 'SUPPLIER_TO', 'a_to_b', 'b_to_a', 9000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, TRUE, 'DD-BANK-2026-022', 32, 'simulation', '模拟尽调报告 DD-BANK-2026-022 第32页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":9000000,"transaction_type":"trade_payment","report_id":"DD-BANK-2026-022","report_page":32,"related_party":true,"flow_direction":"target_to_source","source_entity_type":"company","source_industry":"光伏设备制造业","source_region":"滁州","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"储能设备制造业","target_region":"常州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000022');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000023', 'SIM_YUNCHUAN_COLD', '云川冷链有限公司（模拟）', 'SIM_FENGSUI_FOOD', '丰穗食品集团有限公司（模拟）', 'SERVICE_PROVIDER_TO', 'a_to_b', 'b_to_a', 13500000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-023', 33, 'simulation', '模拟尽调报告 DD-BANK-2026-023 第33页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":13500000,"transaction_type":"trade_payment","report_id":"DD-BANK-2026-023","report_page":33,"related_party":false,"flow_direction":"target_to_source","source_entity_type":"company","source_industry":"冷链运输","source_region":"成都","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"食品制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000023');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000024', 'SIM_FENGSUI_TRADE', '丰穗农产品贸易有限公司（模拟）', 'SIM_FENGSUI_FOOD', '丰穗食品集团有限公司（模拟）', 'SUPPLIER_TO', 'a_to_b', 'b_to_a', 19500000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, TRUE, 'DD-BANK-2026-024', 34, 'simulation', '模拟尽调报告 DD-BANK-2026-024 第34页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":19500000,"transaction_type":"trade_payment","report_id":"DD-BANK-2026-024","report_page":34,"related_party":true,"flow_direction":"target_to_source","source_entity_type":"company","source_industry":"批发业","source_region":"苏州","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"食品制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000024');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000025', 'SIM_ANLAN_PHARMA', '安澜医药有限公司（模拟）', 'SIM_HAIQIAO_TRADE', '海桥国际贸易有限公司（模拟）', 'SUPPLIER_TO', 'a_to_b', 'b_to_a', 22500000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-025', 35, 'simulation', '模拟尽调报告 DD-BANK-2026-025 第35页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":22500000,"transaction_type":"trade_payment","report_id":"DD-BANK-2026-025","report_page":35,"related_party":false,"flow_direction":"target_to_source","source_entity_type":"company","source_industry":"医药制造业","source_region":"南京","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"批发业","target_region":"宁波","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000025');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000026', 'SIM_HAIQIAO_TRADE', '海桥国际贸易有限公司（模拟）', 'SIM_XINGLAN_AUTO', '星澜汽车零部件有限公司（模拟）', 'SUPPLIER_TO', 'a_to_b', 'b_to_a', 25500000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-026', 36, 'simulation', '模拟尽调报告 DD-BANK-2026-026 第36页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":25500000,"transaction_type":"trade_payment","report_id":"DD-BANK-2026-026","report_page":36,"related_party":false,"flow_direction":"target_to_source","source_entity_type":"company","source_industry":"批发业","source_region":"宁波","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"汽车制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000026');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000027', 'SIM_YUNCHUAN_LOGISTICS', '云川物流集团有限公司（模拟）', 'SIM_QINGHE_SOLAR', '清禾光伏科技有限公司（模拟）', 'SERVICE_PROVIDER_TO', 'a_to_b', 'b_to_a', 12000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-027', 37, 'simulation', '模拟尽调报告 DD-BANK-2026-027 第37页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":12000000,"transaction_type":"trade_payment","report_id":"DD-BANK-2026-027","report_page":37,"related_party":false,"flow_direction":"target_to_source","source_entity_type":"company","source_industry":"运输业","source_region":"成都","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"光伏设备制造业","target_region":"滁州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000027');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000028', 'SIM_CHENXI_TECH', '晨曦数字科技有限公司（模拟）', 'SIM_XINGLAN_GROUP', '星澜制造集团有限公司（模拟）', 'SERVICE_PROVIDER_TO', 'a_to_b', 'b_to_a', 21000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-028', 38, 'simulation', '模拟尽调报告 DD-BANK-2026-028 第38页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":21000000,"transaction_type":"trade_payment","report_id":"DD-BANK-2026-028","report_page":38,"related_party":false,"flow_direction":"target_to_source","source_entity_type":"company","source_industry":"软件和信息技术服务业","source_region":"深圳","source_customer_category":"企业客户","target_entity_type":"company","target_industry":"制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000028');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000029', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_XINGLAN_AUTO', '星澜汽车零部件有限公司（模拟）', 'SERVICE_PROVIDER_TO', 'a_to_b', 'unknown', 12000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-029', 39, 'simulation', '模拟尽调报告 DD-BANK-2026-029 第39页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":12000000,"transaction_type":"bank_guarantee_issuance","report_id":"DD-BANK-2026-029","report_page":39,"related_party":false,"flow_direction":"unknown","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"汽车制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000029');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000030', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_QINGHE_STORAGE', '清禾储能技术有限公司（模拟）', 'SERVICE_PROVIDER_TO', 'a_to_b', 'unknown', 24000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-030', 40, 'simulation', '模拟尽调报告 DD-BANK-2026-030 第40页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":24000000,"transaction_type":"bank_guarantee_issuance","report_id":"DD-BANK-2026-030","report_page":40,"related_party":false,"flow_direction":"unknown","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"储能设备制造业","target_region":"常州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000030');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000031', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_YUNCHUAN_COLD', '云川冷链有限公司（模拟）', 'SERVICE_PROVIDER_TO', 'a_to_b', 'unknown', 36000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-031', 41, 'simulation', '模拟尽调报告 DD-BANK-2026-031 第41页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":36000000,"transaction_type":"bank_guarantee_issuance","report_id":"DD-BANK-2026-031","report_page":41,"related_party":false,"flow_direction":"unknown","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"冷链运输","target_region":"成都","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000031');

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name, business_relation_type, goods_service_direction, fund_direction, amount, currency, period_start, period_end, relation_strength, risk_weight, confidence, related_party_flag, report_id, evidence_page, evidence_source, evidence_ref, status, metadata_json
)
SELECT '32000000-0000-0000-0000-000000000032', 'SIM_GUOHENG_BANK', '国衡银行股份有限公司（模拟）', 'SIM_FENGSUI_TRADE', '丰穗农产品贸易有限公司（模拟）', 'SERVICE_PROVIDER_TO', 'a_to_b', 'unknown', 48000000, 'CNY', '2026-01-01', '2026-09-30', 0.82, 0.55, 0.95, FALSE, 'DD-BANK-2026-032', 42, 'simulation', '模拟尽调报告 DD-BANK-2026-032 第42页', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"vertical","amount_cny":48000000,"transaction_type":"bank_guarantee_issuance","report_id":"DD-BANK-2026-032","report_page":42,"related_party":false,"flow_direction":"unknown","source_entity_type":"company","source_industry":"金融业","source_bank_type":"国有大型商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"批发业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_business_fund_relation WHERE id = '32000000-0000-0000-0000-000000000032');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000001', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_XINGLAN_GROUP', '星澜制造集团有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 350000000.0, 280000000, 168000000.0, 0, 4200000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-001', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":true,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000001');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000002', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_XINGLAN_AUTO', '星澜汽车零部件有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 112500000.0, 90000000, 54000000.0, 0, 1350000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-002', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"汽车制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000002');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000003', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_XINGLAN_EQUIPMENT', '星澜精密装备有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 93750000.0, 75000000, 45000000.0, 0, 1125000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-003', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"专用设备制造业","target_region":"无锡","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000003');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000004', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_QINGHE_ENERGY', '清禾新能源集团有限公司（模拟）', 'CREDIT', '项目贷款', 'CNY', 450000000.0, 360000000, 216000000.0, 0, 5400000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-004', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"新能源","target_region":"合肥","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000004');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000005', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_QINGHE_SOLAR', '清禾光伏科技有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 200000000.0, 160000000, 96000000.0, 0, 2400000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-005', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"光伏设备制造业","target_region":"滁州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000005');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000006', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_QINGHE_STORAGE', '清禾储能技术有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 150000000.0, 120000000, 72000000.0, 0, 3600000.0, 0, '2027-09-30', 'SPECIAL_MENTION', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-006', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"储能设备制造业","target_region":"常州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000006');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000007', 'SIM_RONGCHUAN_BANK', '蓉川城市商业银行股份有限公司（模拟）', 'SIM_YUNCHUAN_LOGISTICS', '云川物流集团有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 225000000.0, 180000000, 108000000.0, 0, 2700000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-007', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"城市商业银行","source_region":"成都","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"运输业","target_region":"成都","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000007');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000008', 'SIM_RONGCHUAN_BANK', '蓉川城市商业银行股份有限公司（模拟）', 'SIM_YUNCHUAN_COLD', '云川冷链有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 81250000.0, 65000000, 39000000.0, 0, 975000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-008', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"城市商业银行","source_region":"成都","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"冷链运输","target_region":"成都","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000008');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000009', 'SIM_HUAXING_POLICY_BANK', '华兴发展银行（模拟）', 'SIM_JIANGYUE_URBAN', '江悦城市建设集团有限公司（模拟）', 'CREDIT', '项目贷款', 'CNY', 650000000.0, 520000000, 312000000.0, 0, 7800000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-009', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"政策性银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"基础设施建设","target_region":"杭州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000009');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000010', 'SIM_JIANGYUE_BANK', '江悦城市商业银行股份有限公司（模拟）', 'SIM_JIANGYUE_WATER', '江悦水务运营有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 137500000.0, 110000000, 66000000.0, 0, 1650000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-010', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"城市商业银行","source_region":"杭州","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"水务","target_region":"杭州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000010');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000011', 'SIM_HEFENG_BANK', '禾丰农村商业银行股份有限公司（模拟）', 'SIM_FENGSUI_FOOD', '丰穗食品集团有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 106250000.0, 85000000, 51000000.0, 0, 1275000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-011', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"农村商业银行","source_region":"苏州","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"食品制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000011');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000012', 'SIM_HEFENG_BANK', '禾丰农村商业银行股份有限公司（模拟）', 'SIM_FENGSUI_TRADE', '丰穗农产品贸易有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 50000000.0, 40000000, 24000000.0, 0, 600000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-012', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"农村商业银行","source_region":"苏州","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"批发业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000012');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000013', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_CHENXI_TECH', '晨曦数字科技有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 75000000.0, 60000000, 36000000.0, 0, 900000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-013', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"软件和信息技术服务业","target_region":"深圳","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000013');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000014', 'SIM_GUOHENG_BANK', '国衡银行股份有限公司（模拟）', 'SIM_ANLAN_PHARMA', '安澜医药有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 118750000.0, 95000000, 57000000.0, 0, 1425000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-014', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"国有大型商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"医药制造业","target_region":"南京","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000014');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000015', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_DONGLING_PROPERTY', '东岭置业有限公司（模拟）', 'CREDIT', '项目贷款', 'CNY', 262500000.0, 210000000, 126000000.0, 21000000.0, 52500000.0, 120, '2027-09-30', 'SUBSTANDARD', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-015', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"房地产业","target_region":"武汉","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000015');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000016', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_HAIQIAO_TRADE', '海桥国际贸易有限公司（模拟）', 'CREDIT', '流动资金贷款', 'CNY', 87500000.0, 70000000, 42000000.0, 1400000.0, 2100000.0, 15, '2027-09-30', 'SPECIAL_MENTION', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-016', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","related_party":false,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"批发业","target_region":"宁波","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000016');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000017', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_JIANGYUE_BANK', '江悦城市商业银行股份有限公司（模拟）', 'INTERBANK', '同业拆借', 'CNY', 200000000, 200000000, 0, 0, 3000000.0, 0, '2027-09-30', 'NORMAL', '无', 0.96, 'simulation', '模拟授信台账 BANK-EXP-017', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"城市商业银行","target_region":"杭州","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000017');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000018', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_RONGCHUAN_BANK', '蓉川城市商业银行股份有限公司（模拟）', 'INTERBANK', '同业拆借', 'CNY', 300000000, 300000000, 0, 0, 4500000.0, 0, '2027-09-30', 'NORMAL', '无', 0.96, 'simulation', '模拟授信台账 BANK-EXP-018', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"城市商业银行","target_region":"成都","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000018');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000019', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_HEFENG_BANK', '禾丰农村商业银行股份有限公司（模拟）', 'INTERBANK', '同业拆借', 'CNY', 400000000, 400000000, 0, 0, 6000000.0, 0, '2027-09-30', 'NORMAL', '无', 0.96, 'simulation', '模拟授信台账 BANK-EXP-019', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"农村商业银行","target_region":"苏州","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000019');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000020', 'SIM_GUOHENG_BANK', '国衡银行股份有限公司（模拟）', 'SIM_HUAXING_POLICY_BANK', '华兴发展银行（模拟）', 'INTERBANK', '同业拆借', 'CNY', 500000000, 500000000, 0, 0, 7500000.0, 0, '2027-09-30', 'NORMAL', '无', 0.96, 'simulation', '模拟授信台账 BANK-EXP-020', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","source_entity_type":"company","source_industry":"金融业","source_bank_type":"国有大型商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"金融业","target_bank_type":"政策性银行","target_region":"北京","target_customer_category":"银行客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000020');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000021', 'SIM_JINLAN_BANK', '锦澜银行股份有限公司（模拟）', 'SIM_XINGLAN_AUTO', '星澜汽车零部件有限公司（模拟）', 'GUARANTEE', '履约保函', 'CNY', 12000000, 12000000, 2400000.0, 0, 180000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-021', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","contingent_exposure":true,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"上海","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"汽车制造业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000021');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000022', 'SIM_YUANHENG_BANK', '远衡银行股份有限公司（模拟）', 'SIM_QINGHE_STORAGE', '清禾储能技术有限公司（模拟）', 'GUARANTEE', '履约保函', 'CNY', 24000000, 24000000, 4800000.0, 0, 360000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-022', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","contingent_exposure":true,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"储能设备制造业","target_region":"常州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000022');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000023', 'SIM_CHENGZE_BANK', '承泽银行股份有限公司（模拟）', 'SIM_YUNCHUAN_COLD', '云川冷链有限公司（模拟）', 'GUARANTEE', '履约保函', 'CNY', 36000000, 36000000, 7200000.0, 0, 540000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-023', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","contingent_exposure":true,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"股份制商业银行","source_region":"深圳","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"冷链运输","target_region":"成都","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000023');

INSERT INTO bsg_customer_exposure (
    id, owner_customer_code, owner_customer_name, counterparty_customer_code, counterparty_customer_name, exposure_type, instrument_type, currency, exposure_amount, utilized_amount, secured_amount, overdue_amount, provision_amount, days_past_due, maturity_date, risk_classification, collateral_type, confidence, evidence_source, evidence_ref, as_of_date, status, metadata_json
)
SELECT '33000000-0000-0000-0000-000000000024', 'SIM_GUOHENG_BANK', '国衡银行股份有限公司（模拟）', 'SIM_FENGSUI_TRADE', '丰穗农产品贸易有限公司（模拟）', 'GUARANTEE', '履约保函', 'CNY', 48000000, 48000000, 9600000.0, 0, 720000.0, 0, '2027-09-30', 'NORMAL', '厂房抵押及应收账款质押', 0.96, 'simulation', '模拟授信台账 BANK-EXP-024', '2026-09-30', 'active', '{"dataset":"banking-demo-v1","is_simulated":true,"relation_dimension":"exposure","contingent_exposure":true,"source_entity_type":"company","source_industry":"金融业","source_bank_type":"国有大型商业银行","source_region":"北京","source_customer_category":"银行客户","target_entity_type":"company","target_industry":"批发业","target_region":"苏州","target_customer_category":"企业客户"}'
WHERE NOT EXISTS (SELECT 1 FROM bsg_customer_exposure WHERE id = '33000000-0000-0000-0000-000000000024');

COMMIT;
