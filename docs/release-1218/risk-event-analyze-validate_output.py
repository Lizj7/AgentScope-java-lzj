#!/usr/bin/env python3
"""Validate Event_anayalize_skill JSON output against its schema and invariants."""

from __future__ import annotations

import json
import sys
from pathlib import Path


SKILL_DIR = Path(__file__).resolve().parent.parent
SCHEMA_PATH = SKILL_DIR / "references" / "output-schema.json"


def fail(message: str) -> None:
    print(f"ERROR: {message}", file=sys.stderr)


def resolve_ref(root: dict, ref: str) -> dict:
    if not ref.startswith("#/"):
        raise ValueError(f"Only local schema references are supported: {ref}")
    node: object = root
    for part in ref[2:].split("/"):
        node = node[part.replace("~1", "/").replace("~0", "~")]  # type: ignore[index]
    if not isinstance(node, dict):
        raise ValueError(f"Schema reference does not resolve to an object: {ref}")
    return node


def matches_type(value: object, expected: str) -> bool:
    if expected == "null":
        return value is None
    if expected == "object":
        return isinstance(value, dict)
    if expected == "array":
        return isinstance(value, list)
    if expected == "string":
        return isinstance(value, str)
    if expected == "boolean":
        return isinstance(value, bool)
    if expected == "integer":
        return isinstance(value, int) and not isinstance(value, bool)
    if expected == "number":
        return isinstance(value, (int, float)) and not isinstance(value, bool)
    return True


def validate_schema(value: object, schema: dict, root: dict, path: str = "$") -> list[str]:
    """Validate the JSON-Schema subset used by this skill without third-party packages."""
    if "$ref" in schema:
        return validate_schema(value, resolve_ref(root, schema["$ref"]), root, path)

    if "anyOf" in schema:
        branch_errors = [validate_schema(value, branch, root, path) for branch in schema["anyOf"]]
        if all(branch_errors):
            return [f"{path}: does not match any allowed schema"]
        return []

    expected = schema.get("type")
    if expected is not None:
        expected_types = expected if isinstance(expected, list) else [expected]
        if not any(matches_type(value, item) for item in expected_types):
            return [f"{path}: expected type {expected_types}, got {type(value).__name__}"]

    errors: list[str] = []
    if "enum" in schema and value not in schema["enum"]:
        errors.append(f"{path}: {value!r} is not in {schema['enum']!r}")

    if isinstance(value, str):
        if len(value) < schema.get("minLength", 0):
            errors.append(f"{path}: string is shorter than minLength")
        if "maxLength" in schema and len(value) > schema["maxLength"]:
            errors.append(f"{path}: string is longer than maxLength")

    if isinstance(value, list):
        if len(value) < schema.get("minItems", 0):
            errors.append(f"{path}: array has fewer than minItems")
        if "maxItems" in schema and len(value) > schema["maxItems"]:
            errors.append(f"{path}: array has more than maxItems")
        item_schema = schema.get("items")
        if isinstance(item_schema, dict):
            for index, item in enumerate(value):
                errors.extend(validate_schema(item, item_schema, root, f"{path}[{index}]"))

    if isinstance(value, dict):
        properties = schema.get("properties", {})
        for required_key in schema.get("required", []):
            if required_key not in value:
                errors.append(f"{path}: missing required property {required_key!r}")
        if schema.get("additionalProperties") is False:
            for key in value:
                if key not in properties:
                    errors.append(f"{path}: unexpected property {key!r}")
        for key, child_schema in properties.items():
            if key in value:
                errors.extend(validate_schema(value[key], child_schema, root, f"{path}.{key}"))

    if isinstance(value, (int, float)) and not isinstance(value, bool):
        if "minimum" in schema and value < schema["minimum"]:
            errors.append(f"{path}: number is below minimum")

    return errors


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: validate_output.py <output.json>", file=sys.stderr)
        return 2

    output_path = Path(sys.argv[1])
    try:
        payload = json.loads(output_path.read_text(encoding="utf-8"))
        schema = json.loads(SCHEMA_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        fail(str(exc))
        return 1

    errors = validate_schema(payload, schema, schema)
    for error in errors:
        fail(error)

    invariant_errors: list[str] = []
    status = payload.get("parse_status")
    mode = payload.get("analysis_mode")
    cards = payload.get("event_cards", [])
    scenarios = payload.get("scenario_cards", [])
    signal = payload.get("signal_record")
    gate_results = payload.get("gate_results", {})
    claim_gate = gate_results.get("claim_gate", {})

    if status == "信号" and (cards or signal is None):
        invariant_errors.append("parse_status=信号 requires empty event_cards and a signal_record")
    if status == "事件" and (not cards or scenarios or signal is not None):
        invariant_errors.append(
            "parse_status=事件 requires event_cards, empty scenario_cards, and signal_record=null"
        )
    if status == "混合" and (not cards or not scenarios or signal is None):
        invariant_errors.append(
            "parse_status=混合 requires event_cards, scenario_cards, and signal_record"
        )
    if claim_gate.get("is_event") is False and cards:
        invariant_errors.append("claim_gate.is_event=false requires empty event_cards")

    if mode == "事实事件分析" and (status != "事件" or not cards or scenarios):
        invariant_errors.append("事实事件分析 requires event-only output")
    if mode == "假设情景分析" and (status != "信号" or not scenarios or signal is None):
        invariant_errors.append("假设情景分析 requires signal_record and scenario_cards")
    if mode == "事实与情景并行" and (status != "混合" or not cards or not scenarios):
        invariant_errors.append("事实与情景并行 requires both event_cards and scenario_cards")
    if mode == "仅登记信号" and (status != "信号" or scenarios or signal is None):
        invariant_errors.append("仅登记信号 requires signal_record and empty scenario_cards")

    split_gate = gate_results.get("multi_subject_gate", {})
    if split_gate.get("requires_split") and len(cards) + len(scenarios) < 2:
        invariant_errors.append(
            "requires_split=true requires at least two event/scenario cards"
        )

    resolution_gate = gate_results.get("entity_resolution_gate", {})
    if resolution_gate.get("status") in {"未消解", "部分消解"}:
        if not resolution_gate.get("unresolved_entities"):
            invariant_errors.append("unresolved resolution status requires unresolved_entities")

    for index, card in enumerate(cards):
        anchor_type = card.get("anchor", {}).get("type")
        template = card.get("transmission_inputs", {}).get("template")
        if anchor_type != template:
            invariant_errors.append(
                f"event_cards[{index}] anchor.type must equal transmission_inputs.template"
            )
        if anchor_type == "企业" and not any(
            entity.get("role") == "core" for entity in card.get("entities", [])
        ):
            invariant_errors.append(
                f"event_cards[{index}] enterprise anchor requires at least one core entity"
            )
        transmission = card.get("transmission_inputs", {})
        if transmission.get("analysis_basis") != "事实":
            invariant_errors.append(
                f"event_cards[{index}] transmission_inputs.analysis_basis must be 事实"
            )
        if transmission.get("factor_status_ceiling") != "不限制":
            invariant_errors.append(
                f"event_cards[{index}] factor_status_ceiling must be 不限制"
            )
        if transmission.get("confidence_ceiling") != "不限制":
            invariant_errors.append(
                f"event_cards[{index}] confidence_ceiling must be 不限制"
            )

        sources = card.get("evidence", {}).get("sources", [])
        for source_index, source in enumerate(sources):
            if source.get("verdict") in {"证实", "证伪", "冲突"}:
                if not source.get("url") or not source.get("date"):
                    invariant_errors.append(
                        f"event_cards[{index}].evidence.sources[{source_index}] "
                        "requires url and date for 证实/证伪/冲突"
                    )

    scenario_ids: set[str] = set()
    for index, scenario in enumerate(scenarios):
        scenario_id = scenario.get("scenario_id")
        if scenario_id in scenario_ids:
            invariant_errors.append(f"duplicate scenario_id: {scenario_id}")
        if isinstance(scenario_id, str):
            scenario_ids.add(scenario_id)

        anchor_type = scenario.get("anchor_if_realized", {}).get("type")
        transmission = scenario.get("transmission_inputs", {})
        if anchor_type != transmission.get("template"):
            invariant_errors.append(
                f"scenario_cards[{index}] anchor_if_realized.type must equal "
                "transmission_inputs.template"
            )
        if scenario.get("factuality") != "非事实情景":
            invariant_errors.append(f"scenario_cards[{index}] must remain a non-factual scenario")
        if scenario.get("formal_screening_allowed") is not False:
            invariant_errors.append(
                f"scenario_cards[{index}] formal_screening_allowed must be false"
            )
        if transmission.get("analysis_basis") != "假设":
            invariant_errors.append(
                f"scenario_cards[{index}] transmission_inputs.analysis_basis must be 假设"
            )
        if transmission.get("factor_status_ceiling") != "潜在":
            invariant_errors.append(
                f"scenario_cards[{index}] factor_status_ceiling must be 潜在"
            )
        if transmission.get("confidence_ceiling") != "中":
            invariant_errors.append(
                f"scenario_cards[{index}] confidence_ceiling must be 中"
            )

        sources = scenario.get("evidence", {}).get("sources", [])
        for source_index, source in enumerate(sources):
            if source.get("verdict") in {"证实", "证伪", "冲突"}:
                if not source.get("url") or not source.get("date"):
                    invariant_errors.append(
                        f"scenario_cards[{index}].evidence.sources[{source_index}] "
                        "requires url and date for 证实/证伪/冲突"
                    )

    if signal is not None:
        linked_ids = set(signal.get("linked_scenario_ids", []))
        if signal.get("handling") == "情景分析" and not scenarios:
            invariant_errors.append("signal_record.handling=情景分析 requires scenario_cards")
        if signal.get("handling") == "仅登记关注" and scenarios:
            invariant_errors.append("signal_record.handling=仅登记关注 requires no scenario_cards")
        if linked_ids != scenario_ids:
            invariant_errors.append(
                "signal_record.linked_scenario_ids must exactly match scenario_cards ids"
            )

    for error in invariant_errors:
        fail(error)

    if errors or invariant_errors:
        return 1

    print(f"OK: {output_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
