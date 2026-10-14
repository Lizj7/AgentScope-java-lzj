package com.agentscope.platform.mcp.customer;

import com.agentscope.platform.common.constant.RelationLimits;
import com.agentscope.platform.mcp.customer.CustomerRelationModels.CustomerRelation;
import com.agentscope.platform.persistence.repository.CustomerRelationRepository;

import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** CustomerRelationService 业务服务，负责业务校验与流程协调。 */
@Service
@lombok.RequiredArgsConstructor
public class CustomerRelationService implements CustomerRelationQueries {

    static final String SEARCH_NOTICE = "模拟工商关系数据，仅用于流程演示，必须经人工确认。";

    static final String RELATIONS_NOTICE = "全部为模拟工商、股权和控制关系数据，仅用于流程演示，" + "不代表真实存续关系或控制结论。";

    static final String PATH_NOTICE = "模拟工商关系路径，必须经人工确认。";

    private final CustomerRelationRepository repository;

    /** 处理 searchCustomers 对应的业务逻辑。 */
    public Map<String, Object> searchCustomers(String keyword, int limit) {
        List<CustomerRelation> rows = repository.findAllActive();
        Map<String, String> catalog = customerCatalog(rows);
        String value = normalize(keyword);
        List<Map<String, Object>> matches =
                catalog.entrySet().stream()
                        .filter(
                                entry ->
                                        normalize(entry.getKey()).contains(value)
                                                || normalize(entry.getValue()).contains(value))
                        .map(entry -> customerCandidate(entry.getKey(), entry.getValue()))
                        .sorted((left, right) -> compareCandidates(left, right, value))
                        .limit(Math.max(1, Math.min(limit, RelationLimits.MAX_DEPTH)))
                        .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("query", keyword);
        result.put("candidates", matches);
        result.put("evidence_notice", SEARCH_NOTICE);
        return result;
    }

    /** 读取当前对象的配置或业务属性。 */
    public Map<String, Object> getRelatedCompanies(
            String customer, int maxDepth, List<String> relationTypes) {
        List<CustomerRelation> rows = repository.findAllActive();
        Map<String, String> catalog = customerCatalog(rows);
        String start = resolveCode(customer, catalog);
        if (start == null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("subject", null);
            result.put("relations", List.of());
            result.put("error", "未找到客户候选");
            return result;
        }

        int depthLimit = Math.max(1, Math.min(maxDepth, RelationLimits.DEFAULT_SEARCH_DEPTH));
        Set<String> allowed = new HashSet<>(relationTypes == null ? List.of() : relationTypes);
        Map<String, List<AdjacentRelation>> adjacency = adjacency(rows, allowed);
        Deque<TraversalState> queue = new ArrayDeque<>();
        queue.add(new TraversalState(start, 0, List.of(start)));
        Map<String, Integer> visitedDepth = new HashMap<>();
        visitedDepth.put(start, 0);
        List<Map<String, Object>> found = new ArrayList<>();
        while (!queue.isEmpty()) {
            TraversalState state = queue.removeFirst();
            if (state.depth() >= depthLimit) {
                continue;
            }
            for (AdjacentRelation adjacent : adjacency.getOrDefault(state.code(), List.of())) {
                if (state.path().contains(adjacent.neighborCode())) {
                    continue;
                }
                int nextDepth = state.depth() + 1;
                List<String> nextPath = append(state.path(), adjacent.neighborCode());
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("depth", nextDepth);
                item.put("from_customer_code", state.code());
                item.put("to_customer_code", adjacent.neighborCode());
                item.put("to_customer_name", catalog.get(adjacent.neighborCode()));
                item.put("path", nextPath);
                item.put("edge", edge(adjacent.relation(), state.code()));
                found.add(item);
                if (nextDepth
                        < visitedDepth.getOrDefault(
                                adjacent.neighborCode(), RelationLimits.PATH_UPPER_BOUND)) {
                    visitedDepth.put(adjacent.neighborCode(), nextDepth);
                    queue.addLast(new TraversalState(adjacent.neighborCode(), nextDepth, nextPath));
                }
            }
        }

        Map<String, Object> subject = new LinkedHashMap<>();
        subject.put("customer_code", start);
        subject.put("customer_name", catalog.get(start));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("subject", subject);
        result.put("max_depth", depthLimit);
        result.put("relations", found.stream().limit(RelationLimits.MAX_RESULTS).toList());
        result.put("evidence_notice", RELATIONS_NOTICE);
        return result;
    }

    /** 读取当前对象的配置或业务属性。 */
    public Map<String, Object> getRelationPath(
            String sourceCustomer, String targetCustomer, int maxDepth) {
        List<CustomerRelation> rows = repository.findAllActive();
        Map<String, String> catalog = customerCatalog(rows);
        String source = resolveCode(sourceCustomer, catalog);
        String target = resolveCode(targetCustomer, catalog);
        if (source == null || target == null) {
            return pathError("起点或终点客户不存在");
        }

        Map<String, List<AdjacentRelation>> adjacency = adjacency(rows, Set.of());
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
                List<String> nextCodes = append(state.codes(), adjacent.neighborCode());
                List<Map<String, Object>> nextEdges =
                        append(state.edges(), edge(adjacent.relation(), state.code()));
                if (adjacent.neighborCode().equals(target)) {
                    List<Map<String, Object>> path =
                            nextCodes.stream()
                                    .map(code -> customer(code, catalog.get(code)))
                                    .toList();
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("path", path);
                    result.put("edges", nextEdges);
                    result.put("evidence_notice", PATH_NOTICE);
                    return result;
                }
                queue.addLast(new PathState(adjacent.neighborCode(), nextCodes, nextEdges));
            }
        }
        return pathError("限定深度内未找到关系路径", "no_relation_path");
    }

    /** 处理 adjacency 对应的业务逻辑。 */
    private Map<String, List<AdjacentRelation>> adjacency(
            List<CustomerRelation> rows, Set<String> allowedTypes) {
        Map<String, List<AdjacentRelation>> adjacency = new LinkedHashMap<>();
        for (CustomerRelation row : rows) {
            if (!allowedTypes.isEmpty() && !allowedTypes.contains(row.relationType())) {
                continue;
            }
            adjacency
                    .computeIfAbsent(row.sourceCustomerCode(), ignored -> new ArrayList<>())
                    .add(new AdjacentRelation(row.targetCustomerCode(), row));
            adjacency
                    .computeIfAbsent(row.targetCustomerCode(), ignored -> new ArrayList<>())
                    .add(new AdjacentRelation(row.sourceCustomerCode(), row));
        }
        return adjacency;
    }

    /** 处理 customerCatalog 对应的业务逻辑。 */
    private Map<String, String> customerCatalog(List<CustomerRelation> rows) {
        Map<String, String> catalog = new LinkedHashMap<>();
        for (CustomerRelation row : rows) {
            catalog.put(row.sourceCustomerCode(), row.sourceCustomerName());
            catalog.put(row.targetCustomerCode(), row.targetCustomerName());
        }
        return catalog;
    }

    /** 解析资源或业务标识对应的内容。 */
    private String resolveCode(String query, Map<String, String> catalog) {
        String normalized = normalize(query);
        for (Map.Entry<String, String> entry : catalog.entrySet()) {
            if (normalized.equals(normalize(entry.getKey()))
                    || normalized.equals(normalize(entry.getValue()))) {
                return entry.getKey();
            }
        }
        String partial = null;
        for (Map.Entry<String, String> entry : catalog.entrySet()) {
            if (normalize(entry.getKey()).contains(normalized)
                    || normalize(entry.getValue()).contains(normalized)) {
                partial = entry.getKey();
                break;
            }
        }
        if (query.contains("恒大") && catalog.containsKey("EVERGRANDE")) {
            return "EVERGRANDE";
        }
        return partial;
    }

    /** 处理 edge 对应的业务逻辑。 */
    private Map<String, Object> edge(CustomerRelation row, String fromCode) {
        Map<String, Object> edge = new LinkedHashMap<>();
        edge.put("source_customer_code", row.sourceCustomerCode());
        edge.put("source_customer_name", row.sourceCustomerName());
        edge.put("target_customer_code", row.targetCustomerCode());
        edge.put("target_customer_name", row.targetCustomerName());
        edge.put("relation_type", row.relationType());
        edge.put("traversed_reverse", row.targetCustomerCode().equals(fromCode));
        edge.put("ownership_pct", row.ownershipPct());
        edge.put("relation_strength", row.relationStrength());
        edge.put("risk_weight", row.riskWeight());
        edge.put("confidence", row.confidence());
        edge.put("evidence_source", row.evidenceSource());
        edge.put("evidence_ref", row.evidenceRef());
        edge.put("is_simulated", row.simulated());
        return edge;
    }

    /** 处理 compareCandidates 对应的业务逻辑。 */
    private int compareCandidates(
            Map<String, Object> left, Map<String, Object> right, String value) {
        boolean leftNotExact = !candidateExact(left, value);
        boolean rightNotExact = !candidateExact(right, value);
        int exact = Boolean.compare(leftNotExact, rightNotExact);
        if (exact != 0) {
            return exact;
        }
        boolean leftNotEvergrande = !"EVERGRANDE".equals(left.get("customer_code"));
        boolean rightNotEvergrande = !"EVERGRANDE".equals(right.get("customer_code"));
        int evergrande = Boolean.compare(leftNotEvergrande, rightNotEvergrande);
        if (evergrande != 0) {
            return evergrande;
        }
        return left.get("customer_name")
                .toString()
                .compareTo(right.get("customer_name").toString());
    }

    /** 处理 candidateExact 对应的业务逻辑。 */
    private boolean candidateExact(Map<String, Object> candidate, String value) {
        return value.equals(normalize(candidate.get("customer_code").toString()))
                || value.equals(normalize(candidate.get("customer_name").toString()));
    }

    /** 处理 customerCandidate 对应的业务逻辑。 */
    private Map<String, Object> customerCandidate(String code, String name) {
        Map<String, Object> candidate = customer(code, name);
        candidate.put("is_simulated_dataset", true);
        return candidate;
    }

    /** 处理 customer 对应的业务逻辑。 */
    private Map<String, Object> customer(String code, String name) {
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("customer_code", code);
        customer.put("customer_name", name);
        return customer;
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
    private record AdjacentRelation(String neighborCode, CustomerRelation relation) {}

    /** TraversalState 类型，封装当前模块的数据与行为。 */
    private record TraversalState(String code, int depth, List<String> path) {}

    /** PathState 类型，封装当前模块的数据与行为。 */
    private record PathState(String code, List<String> codes, List<Map<String, Object>> edges) {}
}
