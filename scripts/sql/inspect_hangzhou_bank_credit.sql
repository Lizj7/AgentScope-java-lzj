-- 只读核查客户身份和授信快照，不运行智能体任务。
-- 所有本轮新增业务为模拟数据；日期需与快照相同，名称不用于自动匹配。
SELECT id, bank_code, bank_customer_id, entity_code, customer_name, customer_status,
       valid_from, valid_to, source_system, source_ref, simulated, synced_at
FROM bsg_bank_customer
WHERE bank_code = 'HANGZHOU_BANK'
ORDER BY entity_code, valid_from;

SELECT id, bank_code, as_of_date, batch_status, customer_data_complete, credit_data_complete,
       source_system, source_ref, simulated, synced_at
FROM bsg_bank_credit_snapshot_batch
WHERE bank_code = 'HANGZHOU_BANK'
ORDER BY as_of_date;

SELECT c.bank_customer_id, c.entity_code, c.customer_name, b.as_of_date,
       f.facility_id, f.facility_status, f.product_type, f.currency,
       f.granted_limit, f.drawn_balance, f.undrawn_amount, f.off_balance_amount,
       f.source_system, f.source_ref, f.simulated
FROM bsg_bank_credit_facility_snapshot f
JOIN bsg_bank_credit_snapshot_batch b ON b.id = f.batch_id
JOIN bsg_bank_customer c ON c.id = f.customer_id AND c.bank_code = b.bank_code
WHERE b.bank_code = 'HANGZHOU_BANK' AND b.as_of_date = '2026-09-30'
  AND b.batch_status = 'completed' AND c.customer_status = 'active'
  AND c.valid_from <= b.as_of_date AND (c.valid_to IS NULL OR c.valid_to > b.as_of_date)
ORDER BY c.entity_code, f.facility_id;
