-- 将旧的混合关系表拆分为横向工商关系表和纵向尽调业务/资金关系表，
-- 并注册第二个关系 MCP。脚本可重复执行。

CREATE TABLE IF NOT EXISTS bsg_corporate_relation (
    id VARCHAR(36) NOT NULL,
    source_entity_code VARCHAR(64) NOT NULL,
    source_entity_name VARCHAR(200) NOT NULL,
    target_entity_code VARCHAR(64) NOT NULL,
    target_entity_name VARCHAR(200) NOT NULL,
    relation_type VARCHAR(40) NOT NULL,
    relation_direction VARCHAR(20) NOT NULL DEFAULT 'directed',
    ownership_pct DECIMAL(8,4) DEFAULT NULL,
    relation_strength FLOAT NOT NULL,
    risk_weight FLOAT NOT NULL,
    confidence FLOAT NOT NULL,
    evidence_source VARCHAR(100) NOT NULL,
    evidence_ref VARCHAR(500) NOT NULL DEFAULT '',
    valid_from DATETIME DEFAULT NULL,
    valid_to DATETIME DEFAULT NULL,
    status VARCHAR(20) NOT NULL,
    metadata_json JSON NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_bsg_corporate_relation_edge (
        source_entity_code, target_entity_code, relation_type
    ),
    KEY ix_bsg_corporate_relation_source (source_entity_code),
    KEY ix_bsg_corporate_relation_target (target_entity_code),
    KEY ix_bsg_corporate_relation_type (relation_type)
);

CREATE TABLE IF NOT EXISTS bsg_business_fund_relation (
    id VARCHAR(36) NOT NULL,
    party_a_code VARCHAR(64) NOT NULL,
    party_a_name VARCHAR(200) NOT NULL,
    party_b_code VARCHAR(64) NOT NULL,
    party_b_name VARCHAR(200) NOT NULL,
    business_relation_type VARCHAR(40) NOT NULL,
    goods_service_direction VARCHAR(20) NOT NULL DEFAULT 'unknown',
    fund_direction VARCHAR(20) NOT NULL DEFAULT 'unknown',
    amount DECIMAL(20,2) DEFAULT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'CNY',
    period_start DATE DEFAULT NULL,
    period_end DATE DEFAULT NULL,
    relation_strength FLOAT NOT NULL,
    risk_weight FLOAT NOT NULL,
    confidence FLOAT NOT NULL,
    related_party_flag BOOLEAN NOT NULL DEFAULT FALSE,
    report_id VARCHAR(100) NOT NULL DEFAULT '',
    evidence_page INT DEFAULT NULL,
    evidence_source VARCHAR(100) NOT NULL,
    evidence_ref VARCHAR(500) NOT NULL DEFAULT '',
    status VARCHAR(20) NOT NULL,
    metadata_json JSON NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_bsg_business_fund_relation_edge (
        party_a_code, party_b_code, business_relation_type, report_id
    ),
    KEY ix_bsg_business_fund_party_a (party_a_code),
    KEY ix_bsg_business_fund_party_b (party_b_code),
    KEY ix_bsg_business_fund_type (business_relation_type),
    KEY ix_bsg_business_fund_report (report_id)
);

INSERT INTO bsg_corporate_relation (
    id, source_entity_code, source_entity_name, target_entity_code,
    target_entity_name, relation_type, relation_direction, ownership_pct,
    relation_strength, risk_weight, confidence, evidence_source, evidence_ref,
    valid_from, valid_to, status, metadata_json, created_at, updated_at
)
SELECT id, source_customer_code, source_customer_name, target_customer_code,
       target_customer_name, relation_type, relation_direction, ownership_pct,
       relation_strength, risk_weight, confidence, evidence_source, evidence_ref,
       valid_from, valid_to, status, metadata_json, created_at, updated_at
FROM bsg_customer_relation
WHERE JSON_UNQUOTE(JSON_EXTRACT(metadata_json, '$.relation_dimension')) = 'horizontal'
   OR relation_type IN (
       'ACTUAL_CONTROLLER', 'EQUITY_HOLDING', 'CONTROLS',
       'HISTORICAL_EQUITY', 'INDUSTRY_PEER'
   )
ON DUPLICATE KEY UPDATE
    source_entity_name = VALUES(source_entity_name),
    target_entity_name = VALUES(target_entity_name),
    ownership_pct = VALUES(ownership_pct),
    relation_strength = VALUES(relation_strength),
    risk_weight = VALUES(risk_weight),
    confidence = VALUES(confidence),
    evidence_source = VALUES(evidence_source),
    evidence_ref = VALUES(evidence_ref),
    valid_from = VALUES(valid_from),
    valid_to = VALUES(valid_to),
    status = VALUES(status),
    metadata_json = VALUES(metadata_json),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO bsg_business_fund_relation (
    id, party_a_code, party_a_name, party_b_code, party_b_name,
    business_relation_type, goods_service_direction, fund_direction,
    amount, currency, period_start, period_end, relation_strength, risk_weight,
    confidence, related_party_flag, report_id, evidence_page, evidence_source,
    evidence_ref, status, metadata_json, created_at, updated_at
)
SELECT id, source_customer_code, source_customer_name, target_customer_code,
       target_customer_name, relation_type,
       CASE
           WHEN relation_type IN ('SUPPLIER_TO', 'CONTRACTOR_TO', 'SERVICE_PROVIDER_TO')
               THEN 'a_to_b'
           ELSE 'unknown'
       END,
       CASE
           WHEN relation_type IN ('FUNDS_TO', 'FINANCES', 'CREDITOR_OF')
               THEN 'a_to_b'
           WHEN relation_type IN ('SUPPLIER_TO', 'CONTRACTOR_TO', 'SERVICE_PROVIDER_TO')
               THEN 'b_to_a'
           ELSE 'unknown'
       END,
       CAST(JSON_UNQUOTE(JSON_EXTRACT(metadata_json, '$.amount_cny')) AS DECIMAL(20,2)),
       'CNY', DATE(valid_from), DATE(valid_to), relation_strength, risk_weight,
       confidence,
       CASE
           WHEN JSON_EXTRACT(metadata_json, '$.related_party') = TRUE THEN TRUE
           ELSE FALSE
       END,
       COALESCE(
           JSON_UNQUOTE(JSON_EXTRACT(metadata_json, '$.report_id')),
           CONCAT('legacy-', JSON_UNQUOTE(JSON_EXTRACT(metadata_json, '$.dataset')))
       ),
       CAST(JSON_UNQUOTE(JSON_EXTRACT(metadata_json, '$.report_page')) AS SIGNED),
       evidence_source, evidence_ref, status, metadata_json, created_at, updated_at
FROM bsg_customer_relation
WHERE JSON_UNQUOTE(JSON_EXTRACT(metadata_json, '$.relation_dimension')) = 'vertical'
   OR relation_type IN (
       'SUPPLIER_TO', 'CONTRACTOR_TO', 'SERVICE_PROVIDER_TO',
       'FUNDS_TO', 'FINANCES', 'CREDITOR_OF'
   )
ON DUPLICATE KEY UPDATE
    party_a_name = VALUES(party_a_name),
    party_b_name = VALUES(party_b_name),
    goods_service_direction = VALUES(goods_service_direction),
    fund_direction = VALUES(fund_direction),
    amount = VALUES(amount),
    period_start = VALUES(period_start),
    period_end = VALUES(period_end),
    relation_strength = VALUES(relation_strength),
    risk_weight = VALUES(risk_weight),
    confidence = VALUES(confidence),
    related_party_flag = VALUES(related_party_flag),
    evidence_page = VALUES(evidence_page),
    evidence_source = VALUES(evidence_source),
    evidence_ref = VALUES(evidence_ref),
    status = VALUES(status),
    metadata_json = VALUES(metadata_json),
    updated_at = CURRENT_TIMESTAMP;

UPDATE pmg_mcp_server
SET display_name = '工商关联关系 MCP',
    description = '查询股权、实际控制人、集团成员和工商关系路径；当前为模拟数据。',
    updated_at = CURRENT_TIMESTAMP
WHERE id = '40000000-0000-0000-0000-000000000001';

INSERT INTO pmg_mcp_server (
    id, name, display_name, description, transport, command, args_json, url, cwd,
    env_refs_json, header_env_refs_json, tool_allowlist_json, execution_timeout,
    status
)
SELECT '40000000-0000-0000-0000-000000000003',
       'business_fund_relations',
       '业务资金关系 MCP',
       '查询尽调报告中的上下游、交易对手、资金流向和纵向关系路径；当前为模拟数据。',
       transport,
       command,
       JSON_ARRAY(
           '-jar', '{application_jar}',
           '--platform.mcp-server=business-fund-relations'
       ),
       url,
       cwd,
       env_refs_json,
       header_env_refs_json,
       JSON_ARRAY(
           'search_business_entities',
           'get_business_partners',
           'get_fund_flows',
           'get_business_relation_path'
       ),
       execution_timeout,
       'active'
FROM pmg_mcp_server
WHERE id = '40000000-0000-0000-0000-000000000001'
ON DUPLICATE KEY UPDATE
    display_name = VALUES(display_name),
    description = VALUES(description),
    transport = VALUES(transport),
    command = VALUES(command),
    args_json = VALUES(args_json),
    url = VALUES(url),
    cwd = VALUES(cwd),
    env_refs_json = VALUES(env_refs_json),
    header_env_refs_json = VALUES(header_env_refs_json),
    tool_allowlist_json = VALUES(tool_allowlist_json),
    execution_timeout = VALUES(execution_timeout),
    status = VALUES(status),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO pmg_agent_mcp_binding (
    id, agent_id, mcp_server_id, enabled, tool_allowlist_json
)
SELECT UUID(), agent_id, '40000000-0000-0000-0000-000000000003', TRUE,
       JSON_ARRAY(
           'search_business_entities',
           'get_business_partners',
           'get_fund_flows',
           'get_business_relation_path'
       )
FROM pmg_agent_mcp_binding
WHERE mcp_server_id = '40000000-0000-0000-0000-000000000001'
  AND enabled = TRUE
ON DUPLICATE KEY UPDATE
    enabled = VALUES(enabled),
    tool_allowlist_json = VALUES(tool_allowlist_json),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO pmg_skill_mcp_requirement (
    id, skill_id, mcp_server_id, required_tools_json, required
)
SELECT UUID(), skill_id, '40000000-0000-0000-0000-000000000003',
       JSON_ARRAY(
           'search_business_entities',
           'get_business_partners',
           'get_fund_flows',
           'get_business_relation_path'
       ),
       required
FROM pmg_skill_mcp_requirement
WHERE mcp_server_id = '40000000-0000-0000-0000-000000000001'
ON DUPLICATE KEY UPDATE
    required_tools_json = VALUES(required_tools_json),
    required = VALUES(required),
    updated_at = CURRENT_TIMESTAMP;
