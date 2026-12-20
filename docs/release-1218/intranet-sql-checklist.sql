-- ============================================================================
-- docs/release-1218/intranet-sql-checklist.sql
-- 适用版本：1218 内网大版本（基线 commit 5538780）之后的运行时治理与整改升级
-- 数据库变更说明：
--   - 前置整改（上下文治理 + 第 1 步门禁 + 第 2 步沙箱路径和脚本）无 DDL 变更；
--   - 后续联调、阶段四 Service 化与排查报告新模板新增必执行 DDL 与独立种子：
--       1) jng_agent_stage_result.content_markdown 扩容为 mediumtext；
--       2) V0014（scripts/sql/migrations/V0014__async_service_job.sql）：
--          jng_agent_session.status 注释补充 waiting_async_job、jng_runtime_lock 写入
--          async_job_dispatch/async_job_recovery 哨兵、新建 jng_async_service_job 表；
--       3) V0015（scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql）：
--          bsg_news_patrol_customers 新增可空列 relation_desc varchar(255) 与 conduction_path varchar(1000)，
--          须在部署新版后端前执行；
--       4) 发版后独立可回滚种子：scripts/sql/intranet_seed_stage4_service_v2.sql（新增 v2 智能体与 v2 SKILL，原 v1 零改动）；
--     上述 DDL 与发版顺序请统一按同目录 docs/release-1218/sync-20261218-intranet.sql 执行。
--   - 本文件用于：
--       1) 只读核查内网库各已绑定 SKILL 版本的资产完整性（重点排查阶段二缺失 .py）；
--       2) 提供内网初始化漏导的阶段二 scripts/validate_output.py（sast-event-valid-py-v1）
--          补齐 SQL 与合规说明。
--   - 请先显式切换目标库（如：USE riskagent; 或 USE agentscope_platform;）后再执行。
-- ============================================================================

-- ============================================================================
-- 一、只读核查 SQL（上线前必跑，零写入）
-- ============================================================================

-- 1.1 查看内网舆情排查智能体当前绑定的 SKILL 与最新版本 ID
SELECT
    a.id AS agent_id,
    a.name AS agent_name,
    b.binding_role,
    s.id AS skill_id,
    s.name AS skill_name,
    sv.id AS skill_version_id,
    sv.version_no,
    sv.status AS version_status,
    b.enabled
FROM pmg_agent a
JOIN pmg_agent_skill_binding b ON b.agent_id = a.id
JOIN pmg_skill_version sv ON sv.id = b.skill_version_id
JOIN pmg_skill s ON s.id = sv.skill_id
WHERE a.name = 'risk-patrol-analyst'
ORDER BY b.binding_role DESC, s.name;

-- 1.2 核查上述绑定版本在 pmg_skill_asset 中的全部附件资产（重点关注 scripts/validate_output.py）
SELECT
    s.name AS skill_name,
    sv.id AS skill_version_id,
    sv.version_no,
    sa.id AS asset_id,
    sa.resource_type,
    sa.relative_path,
    sa.size_bytes,
    sa.checksum,
    sa.object_key IS NOT NULL AS in_object_storage,
    CHAR_LENGTH(sa.content) AS inline_content_chars
FROM pmg_agent a
JOIN pmg_agent_skill_binding b ON b.agent_id = a.id AND b.enabled = 1
JOIN pmg_skill_version sv ON sv.id = b.skill_version_id
JOIN pmg_skill s ON s.id = sv.skill_id
LEFT JOIN pmg_skill_asset sa ON sa.skill_version_id = sv.id
WHERE a.name = 'risk-patrol-analyst'
ORDER BY s.name, sa.resource_type, sa.relative_path;

-- 1.3 快速确认阶段二 risk-event-analyze 与阶段三 risk-transmission-analysis 是否缺 validate_output.py
SELECT
    s.name AS skill_name,
    sv.id AS skill_version_id,
    sv.version_no,
    SUM(CASE WHEN sa.relative_path = 'scripts/validate_output.py' THEN 1 ELSE 0 END) AS validate_script_count,
    COUNT(sa.id) AS total_asset_count
FROM pmg_agent a
JOIN pmg_agent_skill_binding b ON b.agent_id = a.id AND b.enabled = 1
JOIN pmg_skill_version sv ON sv.id = b.skill_version_id
JOIN pmg_skill s ON s.id = sv.skill_id
LEFT JOIN pmg_skill_asset sa ON sa.skill_version_id = sv.id
WHERE a.name = 'risk-patrol-analyst'
  AND s.name IN ('risk-event-analyze', 'risk-transmission-analysis')
GROUP BY s.name, sv.id, sv.version_no;

-- 1.4 核查已执行过的失败/慢任务是否存在 SKILL 资产或门禁拒绝记录（替换为目标 run_id）
SELECT
    sequence_no,
    event_type,
    created_at,
    payload_json
FROM jng_agent_run_event
WHERE run_id = '<替换为内网run_id>'
  AND event_type IN (
      'WORKFLOW_GATE_REJECTED',
      'SKILL_ASSET_CHECK_FAILED',
      'SANDBOX_SCRIPT_GUARD_BLOCKED',
      'WORKFLOW_GUARD_CONTINUATION',
      'ASYNC_SERVICE_DISPATCHED',
      'ASYNC_SERVICE_PROGRESS',
      'ASYNC_SERVICE_COMPLETED',
      'ASYNC_SERVICE_FAILED',
      'MODEL_CALL_END',
      'CONTEXT_COMPACTED'
  )
ORDER BY sequence_no;

-- 1.5 核查 bsg_news_patrol_customers 是否已存在 V0015 新增列（relation_desc / conduction_path）及存量行数
SELECT
    TABLE_SCHEMA,
    TABLE_NAME,
    COLUMN_NAME,
    COLUMN_TYPE,
    IS_NULLABLE,
    COLUMN_COMMENT
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'bsg_news_patrol_customers'
  AND COLUMN_NAME IN ('relation_desc', 'conduction_path');

SELECT COUNT(*) AS patrol_customers_row_count
FROM `bsg_news_patrol_customers`;

-- 1.6 核查 V0014 异步外部服务表与分布式锁哨兵是否就绪
SHOW CREATE TABLE `jng_async_service_job`;

SELECT `lock_key`, `owner_instance`, `updated_at`
FROM `jng_runtime_lock`
WHERE `lock_key` IN ('subagent_dispatch', 'expired_recovery', 'async_job_dispatch', 'async_job_recovery')
ORDER BY `lock_key`;

-- 1.7 Item 8 无新增 DDL。发版后新装或重跑 scripts/sql/intranet_seed_stage4_service_v2.sql。
-- 执行前：确认版本号 2 未被其他版本占用。事件理解与传导的版本号 1 应分别有 5、10 项原始资产。
-- 执行后：5 个版本号 2 的 ID 对照 README 第二章（十一），状态均为 published，正文校验均为 1。
-- 事件理解与传导的版本号 2 应分别有 5、10 项资产，且资产校验通过数应等于资产数。
SELECT s.name AS skill_name, v.id AS version_id, v.version_no, v.status,
       v.checksum = SHA2(v.markdown, 256) AS markdown_ok,
       (SELECT COUNT(*) FROM pmg_skill_asset a WHERE a.skill_version_id = v.id) AS asset_count,
       (SELECT COUNT(*) FROM pmg_skill_asset a WHERE a.skill_version_id = v.id
          AND a.checksum = SHA2(a.content, 256)) AS valid_assets
FROM pmg_skill s
JOIN pmg_skill_version v ON v.skill_id = s.id
WHERE s.name IN ('risk-patrol-orchestrator-v2', 'risk-news-truth-verification', 'risk-event-analyze',
                 'risk-transmission-analysis', 'risk-final-report-and-save-v2')
  AND v.version_no IN (1, 2)
ORDER BY s.name, v.version_no;

-- 执行前后对照：v1 原绑定不变，v2 五条启用绑定均为 version_no = 2，仅保留 bd_search 白名单。
SELECT
    a.id AS agent_id,
    a.name AS agent_name,
    b.binding_role,
    s.name AS skill_name,
    sv.id AS skill_version_id,
    sv.version_no
FROM pmg_agent a
JOIN pmg_agent_skill_binding b ON b.agent_id = a.id AND b.enabled = 1
JOIN pmg_skill s ON s.id = b.skill_id
JOIN pmg_skill_version sv ON sv.id = b.skill_version_id AND sv.skill_id = b.skill_id
WHERE a.id IN ('agent-risk-patrol-analyst', 'agent-risk-patrol-analyst-v2')
ORDER BY a.id, b.binding_role DESC, s.name;

SELECT
    a.id AS agent_id,
    a.name AS agent_name,
    m.name AS mcp_name,
    bm.tool_allowlist_json
FROM pmg_agent a
JOIN pmg_agent_mcp_binding bm ON bm.agent_id = a.id AND bm.enabled = 1
JOIN pmg_mcp_server m ON m.id = bm.mcp_server_id
WHERE a.id IN ('agent-risk-patrol-analyst', 'agent-risk-patrol-analyst-v2')
ORDER BY a.id, m.name;

-- 1.8 核查最近 10 条阶段四异步排查作业状态与结果指纹
SELECT
    id,
    session_id,
    tool_name,
    status,
    result_file_ref,
    result_sha256,
    started_at,
    finished_at
FROM `jng_async_service_job`
ORDER BY created_at DESC
LIMIT 10;

-- ============================================================================
-- 二、阶段二缺失 scripts/validate_output.py 资产补齐方案
-- ============================================================================
-- 背景：
--   内网排查样本（run-20261218-d1e5537178d0）中，模型在阶段二明确提示找不到
--   scripts/validate_output.py（阶段三存在），随后自行编写临时 Python 脚本校验。
--   仓库全量初始化脚本 scripts/sql/intranet_seed_agents_v1.sql 第 85 行实际包含该资产
--   （id = 'sast-event-valid-py-v1', size_bytes = 11756,
--    checksum = 'e4e96fbfdf9077d639d708d8d83573d5cc6feadcac06203dc50a64136161df02'）。
--
-- 注意（遵循 AGENTS.md 已发布 SKILL 不可变原则）：
--   - 方式 A（推荐，合规首选）：若内网已有历史任务引用了当前版本的 binding_snapshot，
--     请在 SKILL 工作台基于当前 risk-event-analyze 版本克隆新建草稿版本（先核对第 1.7 节，避免版本号冲突），
--     上传 scripts/validate_output.py（可直接使用下方 SQL 中 content 还原的文件），
--     发布新版本并将 agent-risk-patrol-analyst 的绑定切换至新版本，旧任务快照保持不可变。
--   - 方式 B（仅限初始化漏导补录）：若经 1.3 SQL 确认内网库当前绑定的是初始 v1
--     （skill_version_id = 'sver-event-anayalize-v1'），且确实漏导了该行资产、
--     无已有任务快照因新增资产校验受影响，经 DBA 审批后可执行下方 INSERT 语句补齐；
--     若实际 skill_version_id 不是 'sver-event-anayalize-v1'，请勿直接执行，须替换为
--     对应未发布草稿/新版本 ID。
--
-- 开启第 2 步严格资产预检（platform.sandbox.strict-asset-check=true）后，
-- 未补齐前阶段二所属智能体任务会在启动阶段 Fail-Fast 并抛出 SKILL_ASSET_CHECK_FAILED，
-- 避免白跑数分钟后再在阶段二失败。
-- ============================================================================

-- 补齐语句来源：scripts/sql/intranet_seed_agents_v1.sql 第 85 行（原样提取）
-- 执行前请先确认第 1.3 节查询结果中 validate_script_count = 0 且 skill_version_id 匹配！
-- 注意：为防止 DBA 批跑误执行，默认保持注释状态；确认适用方式 B 后取消注释执行。

/*
INSERT INTO `pmg_skill_asset` (`id`, `skill_version_id`, `resource_type`, `relative_path`, `content`, `media_type`, `size_bytes`, `checksum`, `created_at`, `updated_at`, `object_key`) VALUES ('sast-event-valid-py-v1', 'sver-event-anayalize-v1', 'script', 'scripts/validate_output.py', '#!/usr/bin/env python3\n"""Validate Event_anayalize_skill JSON output against its schema and invariants."""\n\nfrom __future__ import annotations\n\nimport json\nimport sys\nfrom pathlib import Path\n\n\nSKILL_DIR = Path(__file__).resolve().parent.parent\nSCHEMA_PATH = SKILL_DIR / "references" / "output-schema.json"\n\n\ndef fail(message: str) -> None:\n    print(f"ERROR: {message}", file=sys.stderr)\n\n\ndef resolve_ref(root: dict, ref: str) -> dict:\n    if not ref.startswith("#/"):\n        raise ValueError(f"Only local schema references are supported: {ref}")\n    node: object = root\n    for part in ref[2:].split("/"):\n        node = node[part.replace("~1", "/").replace("~0", "~")]  # type: ignore[index]\n    if not isinstance(node, dict):\n        raise ValueError(f"Schema reference does not resolve to an object: {ref}")\n    return node\n\n\ndef matches_type(value: object, expected: str) -> bool:\n    if expected == "null":\n        return value is None\n    if expected == "object":\n        return isinstance(value, dict)\n    if expected == "array":\n        return isinstance(value, list)\n    if expected == "string":\n        return isinstance(value, str)\n    if expected == "boolean":\n        return isinstance(value, bool)\n    if expected == "integer":\n        return isinstance(value, int) and not isinstance(value, bool)\n    if expected == "number":\n        return isinstance(value, (int, float)) and not isinstance(value, bool)\n    return True\n\n\ndef validate_schema(value: object, schema: dict, root: dict, path: str = "$") -> list[str]:\n    """Validate the JSON-Schema subset used by this skill without third-party packages."""\n    if "$ref" in schema:\n        return validate_schema(value, resolve_ref(root, schema["$ref"]), root, path)\n\n    if "anyOf" in schema:\n        branch_errors = [validate_schema(value, branch, root, path) for branch in schema["anyOf"]]\n        if all(branch_errors):\n            return [f"{path}: does not match any allowed schema"]\n        return []\n\n    expected = schema.get("type")\n    if expected is not None:\n        expected_types = expected if isinstance(expected, list) else [expected]\n        if not any(matches_type(value, item) for item in expected_types):\n            return [f"{path}: expected type {expected_types}, got {type(value).__name__}"]\n\n    errors: list[str] = []\n    if "enum" in schema and value not in schema["enum"]:\n        errors.append(f"{path}: {value!r} is not in {schema[\'enum\']!r}")\n\n    if isinstance(value, str):\n        if len(value) < schema.get("minLength", 0):\n            errors.append(f"{path}: string is shorter than minLength")\n        if "maxLength" in schema and len(value) > schema["maxLength"]:\n            errors.append(f"{path}: string is longer than maxLength")\n\n    if isinstance(value, list):\n        if len(value) < schema.get("minItems", 0):\n            errors.append(f"{path}: array has fewer than minItems")\n        if "maxItems" in schema and len(value) > schema["maxItems"]:\n            errors.append(f"{path}: array has more than maxItems")\n        item_schema = schema.get("items")\n        if isinstance(item_schema, dict):\n            for index, item in enumerate(value):\n                errors.extend(validate_schema(item, item_schema, root, f"{path}[{index}]"))\n\n    if isinstance(value, dict):\n        properties = schema.get("properties", {})\n        for required_key in schema.get("required", []):\n            if required_key not in value:\n                errors.append(f"{path}: missing required property {required_key!r}")\n        if schema.get("additionalProperties") is False:\n            for key in value:\n                if key not in properties:\n                    errors.append(f"{path}: unexpected property {key!r}")\n        for key, child_schema in properties.items():\n            if key in value:\n                errors.extend(validate_schema(value[key], child_schema, root, f"{path}.{key}"))\n\n    if isinstance(value, (int, float)) and not isinstance(value, bool):\n        if "minimum" in schema and value < schema["minimum"]:\n            errors.append(f"{path}: number is below minimum")\n\n    return errors\n\n\ndef main() -> int:\n    if len(sys.argv) != 2:\n        print("Usage: validate_output.py <output.json>", file=sys.stderr)\n        return 2\n\n    output_path = Path(sys.argv[1])\n    try:\n        payload = json.loads(output_path.read_text(encoding="utf-8"))\n        schema = json.loads(SCHEMA_PATH.read_text(encoding="utf-8"))\n    except (OSError, json.JSONDecodeError) as exc:\n        fail(str(exc))\n        return 1\n\n    errors = validate_schema(payload, schema, schema)\n    for error in errors:\n        fail(error)\n\n    invariant_errors: list[str] = []\n    status = payload.get("parse_status")\n    mode = payload.get("analysis_mode")\n    cards = payload.get("event_cards", [])\n    scenarios = payload.get("scenario_cards", [])\n    signal = payload.get("signal_record")\n    gate_results = payload.get("gate_results", {})\n    claim_gate = gate_results.get("claim_gate", {})\n\n    if status == "信号" and (cards or signal is None):\n        invariant_errors.append("parse_status=信号 requires empty event_cards and a signal_record")\n    if status == "事件" and (not cards or scenarios or signal is not None):\n        invariant_errors.append(\n            "parse_status=事件 requires event_cards, empty scenario_cards, and signal_record=null"\n        )\n    if status == "混合" and (not cards or not scenarios or signal is None):\n        invariant_errors.append(\n            "parse_status=混合 requires event_cards, scenario_cards, and signal_record"\n        )\n    if claim_gate.get("is_event") is False and cards:\n        invariant_errors.append("claim_gate.is_event=false requires empty event_cards")\n\n    if mode == "事实事件分析" and (status != "事件" or not cards or scenarios):\n        invariant_errors.append("事实事件分析 requires event-only output")\n    if mode == "假设情景分析" and (status != "信号" or not scenarios or signal is None):\n        invariant_errors.append("假设情景分析 requires signal_record and scenario_cards")\n    if mode == "事实与情景并行" and (status != "混合" or not cards or not scenarios):\n        invariant_errors.append("事实与情景并行 requires both event_cards and scenario_cards")\n    if mode == "仅登记信号" and (status != "信号" or scenarios or signal is None):\n        invariant_errors.append("仅登记信号 requires signal_record and empty scenario_cards")\n\n    split_gate = gate_results.get("multi_subject_gate", {})\n    if split_gate.get("requires_split") and len(cards) + len(scenarios) < 2:\n        invariant_errors.append(\n            "requires_split=true requires at least two event/scenario cards"\n        )\n\n    resolution_gate = gate_results.get("entity_resolution_gate", {})\n    if resolution_gate.get("status") in {"未消解", "部分消解"}:\n        if not resolution_gate.get("unresolved_entities"):\n            invariant_errors.append("unresolved resolution status requires unresolved_entities")\n\n    for index, card in enumerate(cards):\n        anchor_type = card.get("anchor", {}).get("type")\n        template = card.get("transmission_inputs", {}).get("template")\n        if anchor_type != template:\n            invariant_errors.append(\n                f"event_cards[{index}] anchor.type must equal transmission_inputs.template"\n            )\n        if anchor_type == "企业" and not any(\n            entity.get("role") == "core" for entity in card.get("entities", [])\n        ):\n            invariant_errors.append(\n                f"event_cards[{index}] enterprise anchor requires at least one core entity"\n            )\n        transmission = card.get("transmission_inputs", {})\n        if transmission.get("analysis_basis") != "事实":\n            invariant_errors.append(\n                f"event_cards[{index}] transmission_inputs.analysis_basis must be 事实"\n            )\n        if transmission.get("factor_status_ceiling") != "不限制":\n            invariant_errors.append(\n                f"event_cards[{index}] factor_status_ceiling must be 不限制"\n            )\n        if transmission.get("confidence_ceiling") != "不限制":\n            invariant_errors.append(\n                f"event_cards[{index}] confidence_ceiling must be 不限制"\n            )\n\n        sources = card.get("evidence", {}).get("sources", [])\n        for source_index, source in enumerate(sources):\n            if source.get("verdict") in {"证实", "证伪", "冲突"}:\n                if not source.get("url") or not source.get("date"):\n                    invariant_errors.append(\n                        f"event_cards[{index}].evidence.sources[{source_index}] "\n                        "requires url and date for 证实/证伪/冲突"\n                    )\n\n    scenario_ids: set[str] = set()\n    for index, scenario in enumerate(scenarios):\n        scenario_id = scenario.get("scenario_id")\n        if scenario_id in scenario_ids:\n            invariant_errors.append(f"duplicate scenario_id: {scenario_id}")\n        if isinstance(scenario_id, str):\n            scenario_ids.add(scenario_id)\n\n        anchor_type = scenario.get("anchor_if_realized", {}).get("type")\n        transmission = scenario.get("transmission_inputs", {})\n        if anchor_type != transmission.get("template"):\n            invariant_errors.append(\n                f"scenario_cards[{index}] anchor_if_realized.type must equal "\n                "transmission_inputs.template"\n            )\n        if scenario.get("factuality") != "非事实情景":\n            invariant_errors.append(f"scenario_cards[{index}] must remain a non-factual scenario")\n        if scenario.get("formal_screening_allowed") is not False:\n            invariant_errors.append(\n                f"scenario_cards[{index}] formal_screening_allowed must be false"\n            )\n        if transmission.get("analysis_basis") != "假设":\n            invariant_errors.append(\n                f"scenario_cards[{index}] transmission_inputs.analysis_basis must be 假设"\n            )\n        if transmission.get("factor_status_ceiling") != "潜在":\n            invariant_errors.append(\n                f"scenario_cards[{index}] factor_status_ceiling must be 潜在"\n            )\n        if transmission.get("confidence_ceiling") != "中":\n            invariant_errors.append(\n                f"scenario_cards[{index}] confidence_ceiling must be 中"\n            )\n\n        sources = scenario.get("evidence", {}).get("sources", [])\n        for source_index, source in enumerate(sources):\n            if source.get("verdict") in {"证实", "证伪", "冲突"}:\n                if not source.get("url") or not source.get("date"):\n                    invariant_errors.append(\n                        f"scenario_cards[{index}].evidence.sources[{source_index}] "\n                        "requires url and date for 证实/证伪/冲突"\n                    )\n\n    if signal is not None:\n        linked_ids = set(signal.get("linked_scenario_ids", []))\n        if signal.get("handling") == "情景分析" and not scenarios:\n            invariant_errors.append("signal_record.handling=情景分析 requires scenario_cards")\n        if signal.get("handling") == "仅登记关注" and scenarios:\n            invariant_errors.append("signal_record.handling=仅登记关注 requires no scenario_cards")\n        if linked_ids != scenario_ids:\n            invariant_errors.append(\n                "signal_record.linked_scenario_ids must exactly match scenario_cards ids"\n            )\n\n    for error in invariant_errors:\n        fail(error)\n\n    if errors or invariant_errors:\n        return 1\n\n    print(f"OK: {output_path}")\n    return 0\n\n\nif __name__ == "__main__":\n    raise SystemExit(main())\n', 'text/x-python', 11756, 'e4e96fbfdf9077d639d708d8d83573d5cc6feadcac06203dc50a64136161df02', '2026-12-08 16:15:00', '2026-12-08 16:15:00', NULL);
*/

-- 执行后复核（预期返回 1 行，size_bytes = 11756）：
SELECT id, skill_version_id, resource_type, relative_path, size_bytes, checksum, object_key
FROM pmg_skill_asset
WHERE skill_version_id = 'sver-event-anayalize-v1'
  AND relative_path = 'scripts/validate_output.py';
