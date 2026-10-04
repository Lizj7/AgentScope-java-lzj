-- V0009 后两张关系表已为正式数据源，不再迁移或读取旧混合关系表。
-- 空库先执行 tidb_schema.sql，此脚本仅同步 MCP 注册与绑定。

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
