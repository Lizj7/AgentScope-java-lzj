-- 完全虚构的杭州银行客户与授信台账，仅用于验证流程，不能解释为真实银行业务。
-- 重复运行不覆盖同主键的现有记录，模拟批次明确标记为范围不完整。
INSERT IGNORE INTO bsg_bank_customer
(id, bank_code, bank_customer_id, entity_code, customer_name, customer_status, valid_from, valid_to,
 source_system, source_ref, simulated, synced_at)
VALUES
('54000000-0000-0000-0000-000000000001', 'HANGZHOU_BANK', 'SIM_HZ_001', 'SIM_XINGLAN_AUTO',
 '星澜汽车零部件有限公司（模拟）', 'active', '2026-01-01', NULL, 'simulation', 'HZ-DEMO-CUSTOMER-001', TRUE, UTC_TIMESTAMP()),
('54000000-0000-0000-0000-000000000002', 'HANGZHOU_BANK', 'SIM_HZ_002', 'SIM_XINGLAN_GROUP',
 '星澜制造集团有限公司（模拟）', 'active', '2026-01-01', NULL, 'simulation', 'HZ-DEMO-CUSTOMER-002', TRUE, UTC_TIMESTAMP()),
('54000000-0000-0000-0000-000000000003', 'HANGZHOU_BANK', 'SIM_HZ_003', 'SIM_XINGLAN_EQUIPMENT',
 '星澜精密装备有限公司（模拟）', 'active', '2026-01-01', NULL, 'simulation', 'HZ-DEMO-CUSTOMER-003', TRUE, UTC_TIMESTAMP()),
('54000000-0000-0000-0000-000000000004', 'HANGZHOU_BANK', 'SIM_HZ_004', 'SIM_HZ_SETTLEMENT_ONLY',
 '杭州结算客户（模拟）', 'active', '2026-01-01', NULL, 'simulation', 'HZ-DEMO-CUSTOMER-004', TRUE, UTC_TIMESTAMP());

INSERT IGNORE INTO bsg_bank_credit_snapshot_batch
(id, bank_code, as_of_date, batch_status, customer_data_complete, credit_data_complete,
 source_system, source_ref, simulated, synced_at)
VALUES ('55000000-0000-0000-0000-000000000001', 'HANGZHOU_BANK', '2026-09-30', 'completed', FALSE, FALSE,
 'simulation', 'HZ-DEMO-BATCH-20260930，只有演示样本，不代表全行覆盖', TRUE, UTC_TIMESTAMP());

INSERT IGNORE INTO bsg_bank_credit_facility_snapshot
(id, batch_id, customer_id, facility_id, facility_status, product_type, currency, granted_limit,
 drawn_balance, undrawn_amount, off_balance_amount, maturity_date, source_system, source_ref, simulated, synced_at)
VALUES
('56000000-0000-0000-0000-000000000001', '55000000-0000-0000-0000-000000000001',
 '54000000-0000-0000-0000-000000000001', 'SIM_HZ_AUTO_LOAN', 'active', '流动资金贷款', 'CNY',
 31250000, 25000000, 6250000, 0, '2027-09-30', 'simulation', 'HZ-DEMO-FACILITY-001', TRUE, UTC_TIMESTAMP()),
('56000000-0000-0000-0000-000000000002', '55000000-0000-0000-0000-000000000001',
 '54000000-0000-0000-0000-000000000001', 'SIM_HZ_AUTO_GUARANTEE', 'active', '履约保函', 'CNY',
 3750000, 0, 0, 3750000, '2027-09-30', 'simulation', 'HZ-DEMO-FACILITY-002', TRUE, UTC_TIMESTAMP()),
('56000000-0000-0000-0000-000000000003', '55000000-0000-0000-0000-000000000001',
 '54000000-0000-0000-0000-000000000002', 'SIM_HZ_GROUP_UNDRAWN', 'active', '未提款授信', 'CNY',
 12000000, 0, 12000000, 0, '2027-09-30', 'simulation', 'HZ-DEMO-FACILITY-003', TRUE, UTC_TIMESTAMP()),
('56000000-0000-0000-0000-000000000004', '55000000-0000-0000-0000-000000000001',
 '54000000-0000-0000-0000-000000000003', 'SIM_HZ_EQUIPMENT_GUARANTEE', 'active', '履约保函', 'CNY',
 5000000, 0, 0, 5000000, '2027-09-30', 'simulation', 'HZ-DEMO-FACILITY-004', TRUE, UTC_TIMESTAMP());
