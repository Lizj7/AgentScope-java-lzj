package com.agentscope.platform.mcp.business;

import com.agentscope.platform.common.constant.RelationLimits;
import com.agentscope.platform.mcp.business.BusinessFundRelationModels.BusinessFundRelation;
import com.agentscope.platform.persistence.repository.BusinessFundRelationRepository;

import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** BusinessFundRelationService 业务服务，负责业务校验与流程协调。 */
@Service
@lombok.RequiredArgsConstructor
public class BusinessFundRelationService implements BusinessFundRelationQueries {

    static final String NOTICE = "全部为模拟尽调关系数据，仅用于流程演示，" + "不代表真实上下游、交易金额或资金往来。";

    private static final Set<String> PARTNER_ROLES = Set.of("upstream", "downstream", "either");

    private static final Set<String> FLOW_DIRECTIONS = Set.of("inflow", "outflow", "either");

    private final BusinessFundRelationRepository repository;

    /** 处理 searchBusinessEntities 对应的业务逻辑。 */
    public Map<String, Object> searchBusinessEntities(String keyword, int limit) {
        Map<String, String> catalog = catalog(repository.findAllActive());
        String value = normalize(keyword);
        List<Map<String, Object>> candidates =
                catalog.entrySet().stream()
                        .filter(
                                entry ->
                                        normalize(entry.getKey()).contains(value)
                                                || normalize(entry.getValue()).contains(value))
                        .sorted(Map.Entry.comparingByValue())
                        .limit(Math.max(1, Math.min(limit, RelationLimits.MAX_DEPTH)))
                        .map(entry -> entity(entry.getKey(), entry.getValue()))
                        .toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("query", keyword);
        result.put("candidates", candidates);
        result.put("evidence_notice", NOTICE);
        return result;
    }

    /** 读取当前对象的配置或业务属性。 */
    public Map<String, Object> getBusinessPartners(
            String customer, String role, List<String> relationTypes) {
        List<BusinessFundRelation> rows = repository.findAllActive();
        Map<String, String> catalog = catalog(rows);
        String subjectCode = resolveCode(customer, catalog);
        if (subjectCode == null) {
            return notFound("未找到尽调关系主体", "partners");
        }
        String normalizedRole = PARTNER_ROLES.contains(role) ? role : "either";
        Set<String> allowed = new HashSet<>(relationTypes == null ? List.of() : relationTypes);
        List<Map<String, Object>> partners = new ArrayList<>();
        for (BusinessFundRelation row : rows) {
            boolean subjectIsA = row.partyACode().equals(subjectCode);
            if (!subjectIsA && !row.partyBCode().equals(subjectCode)) {
                continue;
            }
            if (!allowed.isEmpty() && !allowed.contains(row.relationType())) {
                continue;
            }
            String derivedRole = partnerRole(row, subjectIsA);
            if (!"either".equals(normalizedRole) && !normalizedRole.equals(derivedRole)) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put(
                    "counterparty",
                    subjectIsA
                            ? entity(row.partyBCode(), row.partyBName())
                            : entity(row.partyACode(), row.partyAName()));
            item.put("derived_role", derivedRole);
            item.put("relation", relation(row));
            partners.add(item);
        }
        Map<String, Object> result = subject(customer, subjectCode, catalog);
        result.put("role", normalizedRole);
        result.put("partners", partners.stream().limit(RelationLimits.MAX_RESULTS).toList());
        result.put("evidence_notice", NOTICE);
        return result;
    }

    /** 读取当前对象的配置或业务属性。 */
    public Map<String, Object> getFundFlows(
            String customer, String direction, List<String> relationTypes) {
        List<BusinessFundRelation> rows = repository.findAllActive();
        Map<String, String> catalog = catalog(rows);
        String subjectCode = resolveCode(customer, catalog);
        if (subjectCode == null) {
            return notFound("未找到资金关系主体", "flows");
        }
        String normalizedDirection = FLOW_DIRECTIONS.contains(direction) ? direction : "either";
        Set<String> allowed = new HashSet<>(relationTypes == null ? List.of() : relationTypes);
        List<Map<String, Object>> flows = new ArrayList<>();
        for (BusinessFundRelation row : rows) {
            boolean subjectIsA = row.partyACode().equals(subjectCode);
            if (!subjectIsA && !row.partyBCode().equals(subjectCode)) {
                continue;
            }
            if (!allowed.isEmpty() && !allowed.contains(row.relationType())) {
                continue;
            }
            String derivedDirection = fundFlowDirection(row, subjectIsA);
            if ("unknown".equals(derivedDirection)
                    || (!"either".equals(normalizedDirection)
                            && !normalizedDirection.equals(derivedDirection))) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put(
                    "counterparty",
                    subjectIsA
                            ? entity(row.partyBCode(), row.partyBName())
                            : entity(row.partyACode(), row.partyAName()));
            item.put("direction", derivedDirection);
            item.put("relation", relation(row));
            flows.add(item);
        }
        Map<String, Object> result = subject(customer, subjectCode, catalog);
        result.put("direction", normalizedDirection);
        result.put("flows", flows.stream().limit(RelationLimits.MAX_RESULTS).toList());
        result.put("evidence_notice", NOTICE);
        return result;
    }

    /** 读取当前对象的配置或业务属性。 */
    public Map<String, Object> getBusinessRelationPath(
            String sourceCustomer, String targetCustomer, int maxDepth) {
        List<BusinessFundRelation> rows = repository.findAllActive();
        Map<String, String> catalog = catalog(rows);
        String source = resolveCode(sourceCustomer, catalog);
        String target = resolveCode(targetCustomer, catalog);
        if (source == null || target == null) {
            return pathError("起点或终点不存在于尽调关系图");
        }
        Map<String, List<AdjacentRelation>> adjacency = adjacency(rows);
        Deque<PathState> queue = new ArrayDeque<>();
        queue.add(new PathState(source, List.of(source), List.of()));
        int depthLimit = Math.max(1, Math.min(maxDepth, RelationLimits.DEFAULT_MAX_DEPTH));
        while (!queue.isEmpty()) {
            PathState state = queue.removeFirst();
            if (state.edges().size() >= depthLimit) {
                continue;
            }
            for (AdjacentRelation adjacent : adjacency.getOrDefault(state.code(), List.of())) {
                if (state.codes().contains(adjacent.neighborCode())) {
                    continue;
                }
                List<String> codes = append(state.codes(), adjacent.neighborCode());
                List<Map<String, Object>> edges =
                        append(state.edges(), relation(adjacent.relation()));
                if (adjacent.neighborCode().equals(target)) {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put(
                            "path",
                            codes.stream().map(code -> entity(code, catalog.get(code))).toList());
                    result.put("edges", edges);
                    result.put("evidence_notice", NOTICE);
                    return result;
                }
                queue.addLast(new PathState(adjacent.neighborCode(), codes, edges));
            }
        }
        return pathError("限定深度内未找到尽调关系路径", "no_business_relation_path");
    }

    /** 处理 adjacency 对应的业务逻辑。 */
    private Map<String, List<AdjacentRelation>> adjacency(List<BusinessFundRelation> rows) {
        Map<String, List<AdjacentRelation>> result = new LinkedHashMap<>();
        for (BusinessFundRelation row : rows) {
            result.computeIfAbsent(row.partyACode(), ignored -> new ArrayList<>())
                    .add(new AdjacentRelation(row.partyBCode(), row));
            result.computeIfAbsent(row.partyBCode(), ignored -> new ArrayList<>())
                    .add(new AdjacentRelation(row.partyACode(), row));
        }
        return result;
    }

    /** 处理 partnerRole 对应的业务逻辑。 */
    private String partnerRole(BusinessFundRelation row, boolean subjectIsA) {
        return switch (row.goodsServiceDirection()) {
            case "a_to_b" -> subjectIsA ? "downstream" : "upstream";
            case "b_to_a" -> subjectIsA ? "upstream" : "downstream";
            default -> "funding_counterparty";
        };
    }

    /** 处理 fundFlowDirection 对应的业务逻辑。 */
    private String fundFlowDirection(BusinessFundRelation row, boolean subjectIsA) {
        return switch (row.fundDirection()) {
            case "a_to_b" -> subjectIsA ? "outflow" : "inflow";
            case "b_to_a" -> subjectIsA ? "inflow" : "outflow";
            default -> "unknown";
        };
    }

    /** 处理 relation 对应的业务逻辑。 */
    private Map<String, Object> relation(BusinessFundRelation row) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("relation_id", row.id());
        value.put("party_a_code", row.partyACode());
        value.put("party_a_name", row.partyAName());
        value.put("party_b_code", row.partyBCode());
        value.put("party_b_name", row.partyBName());
        value.put("relation_type", row.relationType());
        value.put("goods_service_direction", row.goodsServiceDirection());
        value.put("fund_direction", row.fundDirection());
        value.put("amount", row.amount());
        value.put("currency", row.currency());
        value.put("period_start", date(row.periodStart()));
        value.put("period_end", date(row.periodEnd()));
        value.put("relation_strength", row.relationStrength());
        value.put("risk_weight", row.riskWeight());
        value.put("confidence", row.confidence());
        value.put("related_party", row.relatedParty());
        value.put("report_id", row.reportId());
        value.put("evidence_page", row.evidencePage());
        value.put("evidence_source", row.evidenceSource());
        value.put("evidence_ref", row.evidenceRef());
        value.put("is_simulated", row.simulated());
        return value;
    }

    /** 处理 date 对应的业务逻辑。 */
    private String date(java.time.LocalDate value) {
        return value == null ? null : value.toString();
    }

    /** 处理 catalog 对应的业务逻辑。 */
    private Map<String, String> catalog(List<BusinessFundRelation> rows) {
        Map<String, String> result = new LinkedHashMap<>();
        for (BusinessFundRelation row : rows) {
            result.put(row.partyACode(), row.partyAName());
            result.put(row.partyBCode(), row.partyBName());
        }
        return result;
    }

    /** 解析资源或业务标识对应的内容。 */
    private String resolveCode(String query, Map<String, String> catalog) {
        String value = normalize(query);
        for (Map.Entry<String, String> entry : catalog.entrySet()) {
            if (value.equals(normalize(entry.getKey()))
                    || value.equals(normalize(entry.getValue()))) {
                return entry.getKey();
            }
        }
        return catalog.entrySet().stream()
                .filter(
                        entry ->
                                normalize(entry.getKey()).contains(value)
                                        || normalize(entry.getValue()).contains(value))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }

    /** 处理 entity 对应的业务逻辑。 */
    private Map<String, Object> entity(String code, String name) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("entity_code", code);
        value.put("entity_name", name);
        value.put("is_simulated_dataset", true);
        return value;
    }

    /** 处理 subject 对应的业务逻辑。 */
    private Map<String, Object> subject(
            String query, String subjectCode, Map<String, String> catalog) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("query", query);
        result.put("subject", entity(subjectCode, catalog.get(subjectCode)));
        return result;
    }

    /** 处理 notFound 对应的业务逻辑。 */
    private Map<String, Object> notFound(String message, String emptyField) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("subject", null);
        result.put(emptyField, List.of());
        result.put("error", message);
        return result;
    }

    /** 处理 pathError 对应的业务逻辑。 */
    private Map<String, Object> pathError(String message) {
        return pathError(message, "entity_not_found");
    }

    /** 处理 pathError 对应的业务逻辑。 */
    private Map<String, Object> pathError(String message, String code) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", null);
        result.put("query_status", "no_match");
        result.put("code", code);
        result.put("message", message);
        result.put("error", message);
        return result;
    }

    /** 归一化输入数据，保持接口与内部模型一致。 */
    private String normalize(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }

    /** 处理 append 对应的业务逻辑。 */
    private <T> List<T> append(List<T> source, T value) {
        List<T> result = new ArrayList<>(source);
        result.add(value);
        return List.copyOf(result);
    }

    /** AdjacentRelation 类型，封装当前模块的数据与行为。 */
    private record AdjacentRelation(String neighborCode, BusinessFundRelation relation) {}

    /** PathState 类型，封装当前模块的数据与行为。 */
    private record PathState(String code, List<String> codes, List<Map<String, Object>> edges) {}
}
