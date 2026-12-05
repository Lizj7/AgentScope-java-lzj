package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.ValidationLimits;
import com.hzbank.risk.newsagent.common.platform.exception.HumanInteractionContractException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** HumanInteractionContractService 业务服务，负责业务校验与流程协调。 */
@Component
@lombok.RequiredArgsConstructor
public class HumanInteractionContractService {

    public static final int CUSTOMER_RELATION_SCHEMA_VERSION = 1;

    public static final String CUSTOMER_RELATION_CONFIRMATION = "customer_relation_confirmation";

    private static final Set<String> RESPONSE_ACTIONS =
            Set.of("confirmed", "amended", "excluded", "retry");

    private static final TypeReference<LinkedHashMap<String, Object>> OBJECT_MAP =
            new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    /** 归一化输入数据，保持接口与内部模型一致。 */
    public Map<String, Object> normalizeForPersistence(Map<String, Object> request) {
        ObjectNode normalized = normalizeRequest(objectMapper.valueToTree(request));
        return objectMapper.convertValue(normalized, OBJECT_MAP);
    }

    /** 归一化输入数据，保持接口与内部模型一致。 */
    public ObjectNode normalizeForRead(JsonNode request) {
        if (!request.isObject()) {
            return objectMapper.createObjectNode();
        }
        String interactionType = text(request, "interaction_type");
        if (!CUSTOMER_RELATION_CONFIRMATION.equals(interactionType)) {
            return ((ObjectNode) request).deepCopy();
        }
        try {
            return normalizeRequest(request);
        } catch (HumanInteractionContractException exception) {
            return ((ObjectNode) request).deepCopy();
        }
    }

    /** 归一化输入数据，保持接口与内部模型一致。 */
    public ObjectNode normalizeResponse(JsonNode request, ObjectNode response) {
        ObjectNode normalizedRequest = normalizeRequest(request);
        String action = text(response, "action");
        if (!RESPONSE_ACTIONS.contains(action)) {
            throw invalid(
                    ErrorMessages.RESPONSE_ACTION_MUST_BE_CONFIRMED_AMENDED_EXCLUDED_OR_RETRY);
        }
        String comment = text(response, "comment");
        if (comment.length() > ValidationLimits.MAX_REVIEW_COMMENT_LENGTH) {
            throw invalid(ErrorMessages.RESPONSE_COMMENT_MUST_NOT_EXCEED_2000_CHARACTERS);
        }
        ObjectNode result = objectMapper.createObjectNode();
        result.put("schema_version", CUSTOMER_RELATION_SCHEMA_VERSION);
        result.put("action", action);
        result.put("comment", comment);
        if ("retry".equals(action)) {
            return result;
        }

        JsonNode submitted = response.get("confirmed_data");
        if (submitted == null || !submitted.isObject()) {
            throw invalid(ErrorMessages.RESPONSE_CONFIRMED_DATA_MUST_BE_AN_OBJECT);
        }
        ObjectNode source = (ObjectNode) submitted;
        ObjectNode requestData = (ObjectNode) normalizedRequest.get("data");
        ObjectNode confirmedData = objectMapper.createObjectNode();
        ObjectNode subject = confirmedSubject(source, requestData);
        ArrayNode related =
                candidatesFromResponse(
                        source,
                        requestData,
                        List.of("related_companies", "evergrande_scope"),
                        "related");
        ArrayNode excluded =
                candidatesFromResponse(
                        source,
                        objectMapper.createObjectNode(),
                        List.of("excluded_companies", "excluded_entities"),
                        "excluded");
        JsonNode submittedRelations =
                firstResponseArray(
                        source, List.of("confirmed_relations", "relation_candidates", "relations"));
        ArrayNode relations =
                relations(
                        submittedRelations.isMissingNode()
                                ? requestData.path("relation_candidates")
                                : submittedRelations);

        confirmedData.set("confirmed_subject", subject);
        confirmedData.set("subject_candidates", requestData.path("subject_candidates").deepCopy());
        confirmedData.set("related_companies", related);
        confirmedData.set("excluded_companies", excluded);
        confirmedData.set("confirmed_relations", relations);
        confirmedData.set("confirmed_customers", confirmedCustomers(subject, related));
        confirmedData.put("confirmed", true);
        confirmedData.put(
                "include_creditor_banks", booleanValue(source, "include_creditor_banks", false));
        confirmedData.put(
                "include_industry_peers",
                booleanValue(
                        source,
                        "include_industry_peers",
                        containsCandidateType(related, "industry_peer")));
        confirmedData.put(
                "accept_simulated_data",
                booleanValue(
                        source,
                        "accept_simulated_data",
                        requestData.path("is_simulated").asBoolean()));
        confirmedData.put("notes", firstText(source, List.of("notes"), comment));
        result.set("confirmed_data", confirmedData);
        return result;
    }

    /** 处理 requestToolInputSchema 对应的业务逻辑。 */
    public static Map<String, Object> requestToolInputSchema() {
        Map<String, Object> candidate =
                objectSchema(
                        Map.of(
                                "customer_code", stringSchema(),
                                "customer_name", stringSchema(),
                                "candidate_type", stringSchema(),
                                "description", stringSchema()));
        Map<String, Object> relation = relationSchema();
        Map<String, Object> relationPath =
                objectSchema(
                        Map.of(
                                "path", stringSchema(),
                                "types", arraySchema(stringSchema()),
                                "note", stringSchema()));
        Map<String, Object> targetSearch =
                objectSchema(
                        Map.of(
                                "queries", arraySchema(stringSchema()),
                                "result", stringSchema(),
                                "relation_path_result", stringSchema()));
        Map<String, Object> toolError =
                objectSchema(
                        Map.of(
                                MessageRoles.TOOL,
                                stringSchema(),
                                "code",
                                stringSchema(),
                                "message",
                                stringSchema()));
        Map<String, Object> data =
                objectSchema(
                        Map.ofEntries(
                                Map.entry("prompt", stringSchema()),
                                Map.entry("subject_candidates", arraySchema(candidate)),
                                Map.entry("related_companies", arraySchema(candidate)),
                                Map.entry("relation_candidates", arraySchema(relation)),
                                Map.entry("relation_paths", arraySchema(relationPath)),
                                Map.entry("questions", arraySchema(stringSchema())),
                                Map.entry("target_institution_search", targetSearch),
                                Map.entry("evidence_notice", stringSchema()),
                                Map.entry("tool_errors", arraySchema(toolError)),
                                Map.entry("data_gaps", arraySchema(toolError)),
                                Map.entry("stage_blocked", Map.of("type", "boolean")),
                                Map.entry("is_simulated", Map.of("type", "boolean"))));
        return Map.of(
                "type",
                "object",
                "additionalProperties",
                false,
                "properties",
                Map.of(
                        "schema_version", Map.of("type", "integer", "enum", List.of(1)),
                        "interaction_type",
                                Map.of(
                                        "type",
                                        "string",
                                        "enum",
                                        List.of(CUSTOMER_RELATION_CONFIRMATION)),
                        "title", stringSchema(),
                        "instruction", stringSchema(),
                        "data", data),
                "required",
                List.of("interaction_type", "title", "instruction", "data"));
    }

    /** 处理 relationSchema 对应的业务逻辑。 */
    private static Map<String, Object> relationSchema() {
        return objectSchema(
                Map.ofEntries(
                        Map.entry("source_customer_code", stringSchema()),
                        Map.entry("source_customer_name", stringSchema()),
                        Map.entry("target_customer_code", stringSchema()),
                        Map.entry("target_customer_name", stringSchema()),
                        Map.entry("relation_type", stringSchema()),
                        Map.entry("evidence", stringSchema()),
                        Map.entry("customer_code", stringSchema()),
                        Map.entry("customer_name", stringSchema()),
                        Map.entry("direction", stringSchema()),
                        Map.entry("risk_weight", Map.of("type", "number")),
                        Map.entry("confidence", Map.of("type", "number"))));
    }

    /** 归一化输入数据，保持接口与内部模型一致。 */
    private ObjectNode normalizeRequest(JsonNode request) {
        if (!request.isObject()) {
            throw invalid(ErrorMessages.HUMAN_INTERACTION_REQUEST_MUST_BE_AN_OBJECT);
        }
        String interactionType = text(request, "interaction_type");
        if (!CUSTOMER_RELATION_CONFIRMATION.equals(interactionType)) {
            throw invalid(ErrorMessages.UNSUPPORTED_INTERACTION_TYPE + interactionType);
        }
        JsonNode rawData = request.get("data");
        if (rawData == null || !rawData.isObject()) {
            throw invalid(ErrorMessages.HUMAN_INTERACTION_DATA_MUST_BE_AN_OBJECT);
        }
        ObjectNode data = (ObjectNode) rawData;
        String title = requiredText(request, "title");
        String instruction = requiredText(request, "instruction");

        ArrayNode subjects =
                firstCandidates(
                        data,
                        List.of(
                                "subject_candidates",
                                "primary_subject_candidates",
                                "primary_subjects",
                                "subject_entities"),
                        "subject");
        if (subjects.isEmpty() && data.path("subject").isObject()) {
            addCandidate(subjects, data.path("subject"), "subject");
        }
        ObjectNode targetSearch = targetSearch(data.path("target_institution_search"));
        if (subjects.isEmpty() && !targetSearch.path("queries").isEmpty()) {
            ObjectNode fallback = objectMapper.createObjectNode();
            fallback.put("customer_name", targetSearch.path("queries").path(0).asText());
            fallback.put("customer_code", "");
            fallback.put("candidate_type", "subject");
            fallback.put("description", "由目标机构检索条件生成，客户编码待人工确认");
            subjects.add(fallback);
        }

        ArrayNode companies =
                firstCandidates(
                        data,
                        List.of(
                                "related_companies",
                                "related_candidates",
                                "related_customer_candidates",
                                "related_entity_candidates",
                                "company_candidates"),
                        "related");
        if (companies.isEmpty()) {
            appendCandidates(companies, data.path("candidates"), "related");
        }
        appendCandidates(companies, data.path("evergrande_candidates"), "scope");
        appendCandidates(companies, data.path("industry_peers"), "industry_peer");
        companies = deduplicateCandidates(companies);

        ArrayNode reportedErrors = toolErrors(data.path("tool_errors"));
        ArrayNode toolErrors = objectMapper.createArrayNode();
        ArrayNode dataGaps = toolErrors(data.path("data_gaps"));
        for (JsonNode issue : reportedErrors) {
            if (ReviewIssueClassifier.isNoMatch(
                    text(issue, MessageRoles.TOOL), text(issue, "code"), text(issue, "message"))) {
                dataGaps.add(issue);
            } else {
                toolErrors.add(issue);
            }
        }
        boolean explicitBlock =
                data.path("stage_blocked").asBoolean()
                        || "stage_blocked".equals(text(data, "status"));
        // Clear the legacy block only when all reported errors are positively identified empty
        // lookups.
        boolean emptyLookupsOnly = !reportedErrors.isEmpty() && toolErrors.isEmpty();
        boolean stageBlocked = !toolErrors.isEmpty() || (explicitBlock && !emptyLookupsOnly);
        if (subjects.isEmpty() && companies.isEmpty() && !stageBlocked && dataGaps.isEmpty()) {
            throw invalid(ErrorMessages.CUSTOMER_RELATION_REVIEW_REQUIRES_AT_LEAST_ONE_CANDIDATE);
        }

        ObjectNode canonicalData = objectMapper.createObjectNode();
        canonicalData.put(
                "prompt",
                firstText(data, List.of("prompt", "message", "description"), instruction));
        canonicalData.set("subject_candidates", subjects);
        canonicalData.set("related_companies", companies);
        canonicalData.set(
                "relation_candidates",
                relations(
                        firstArray(
                                data,
                                List.of(
                                        "relation_candidates",
                                        "relations",
                                        "relationship_candidates"))));
        canonicalData.set(
                "relation_paths",
                relationPaths(
                        firstArray(
                                data, List.of("relation_paths", "relationship_paths", "paths"))));
        canonicalData.set("questions", stringArray(data.path("questions")));
        canonicalData.set("target_institution_search", targetSearch);
        canonicalData.put(
                "evidence_notice",
                firstText(data, List.of("evidence_notice", "dataset_notice"), ""));
        canonicalData.set("tool_errors", toolErrors);
        canonicalData.set("data_gaps", dataGaps);
        canonicalData.put("stage_blocked", stageBlocked);
        canonicalData.put("is_simulated", isSimulated(data));

        ObjectNode normalized = objectMapper.createObjectNode();
        normalized.put("schema_version", CUSTOMER_RELATION_SCHEMA_VERSION);
        normalized.put("interaction_type", interactionType);
        normalized.put("title", title);
        normalized.put("instruction", instruction);
        normalized.set("data", canonicalData);
        normalized.set("response_schema", responseSchema());
        return normalized;
    }

    /** 处理 candidatesFromResponse 对应的业务逻辑。 */
    private ArrayNode candidatesFromResponse(
            ObjectNode source, ObjectNode fallback, List<String> keys, String defaultType) {
        JsonNode values = firstResponseArray(source, keys);
        if (values.isMissingNode() || !values.isArray()) {
            values = firstArray(fallback, keys);
        }
        ArrayNode result = objectMapper.createArrayNode();
        appendCandidates(result, values, defaultType);
        return deduplicateCandidates(result);
    }

    /** 处理 confirmedSubject 对应的业务逻辑。 */
    private ObjectNode confirmedSubject(ObjectNode source, ObjectNode requestData) {
        JsonNode submitted = source.get("confirmed_subject");
        if (submitted != null && (submitted.isObject() || submitted.isTextual())) {
            return candidate(submitted, "subject");
        }
        String legacyName = text(source, "target_institution_confirmed");
        if (!legacyName.isBlank()) {
            ObjectNode legacy = objectMapper.createObjectNode();
            legacy.put("customer_name", legacyName);
            legacy.put("customer_code", text(source, "target_institution_code"));
            return candidate(legacy, "subject");
        }
        JsonNode candidates = requestData.path("subject_candidates");
        if (candidates.isArray() && !candidates.isEmpty()) {
            return candidate(candidates.path(0), "subject");
        }
        throw invalid(ErrorMessages.RESPONSE_CONFIRMED_DATA_CONFIRMED_SUBJECT_IS_REQUIRED);
    }

    /** 处理 confirmedCustomers 对应的业务逻辑。 */
    private ArrayNode confirmedCustomers(ObjectNode subject, ArrayNode related) {
        ArrayNode values = objectMapper.createArrayNode();
        addCustomerToken(values, subject);
        for (JsonNode candidate : related) {
            addCustomerToken(values, candidate);
        }
        return values;
    }

    /** 处理 addCustomerToken 对应的业务逻辑。 */
    private void addCustomerToken(ArrayNode values, JsonNode candidate) {
        String code = text(candidate, "customer_code");
        values.add(code.isBlank() ? text(candidate, "customer_name") : code);
    }

    /** 处理 firstCandidates 对应的业务逻辑。 */
    private ArrayNode firstCandidates(ObjectNode data, List<String> keys, String defaultType) {
        ArrayNode result = objectMapper.createArrayNode();
        appendCandidates(result, firstArray(data, keys), defaultType);
        return result;
    }

    /** 处理 appendCandidates 对应的业务逻辑。 */
    private void appendCandidates(ArrayNode target, JsonNode source, String defaultType) {
        if (!source.isArray()) {
            return;
        }
        for (JsonNode value : source) {
            if (value.isObject() || value.isTextual()) {
                addCandidate(target, value, defaultType);
            }
        }
    }

    /** 处理 addCandidate 对应的业务逻辑。 */
    private void addCandidate(ArrayNode target, JsonNode source, String defaultType) {
        ObjectNode value = candidate(source, defaultType);
        if (!text(value, "customer_code").isBlank() || !text(value, "customer_name").isBlank()) {
            target.add(value);
        }
    }

    /** 处理 candidate 对应的业务逻辑。 */
    private ObjectNode candidate(JsonNode source, String defaultType) {
        ObjectNode result = objectMapper.createObjectNode();
        if (source.isTextual()) {
            result.put("customer_code", "");
            result.put("customer_name", source.asText());
            result.put("candidate_type", defaultType);
            result.put("description", "");
            return result;
        }
        result.put("customer_code", firstText(source, List.of("customer_code", "code", "id"), ""));
        result.put(
                "customer_name",
                firstText(source, List.of("customer_name", "name", "entity_name"), ""));
        result.put(
                "candidate_type",
                firstText(source, List.of("candidate_type", "type"), defaultType));
        result.put(
                "description",
                firstText(source, List.of("description", "reason", "evidence", "role"), ""));
        return result;
    }

    /** 处理 deduplicateCandidates 对应的业务逻辑。 */
    private ArrayNode deduplicateCandidates(ArrayNode values) {
        Set<String> seen = new LinkedHashSet<>();
        ArrayNode result = objectMapper.createArrayNode();
        for (JsonNode value : values) {
            String key = text(value, "customer_code");
            if (key.isBlank()) {
                key = text(value, "customer_name");
            }
            if (!key.isBlank() && seen.add(key)) {
                result.add(value);
            }
        }
        return result;
    }

    /** 处理 relations 对应的业务逻辑。 */
    private ArrayNode relations(JsonNode values) {
        ArrayNode result = objectMapper.createArrayNode();
        if (!values.isArray()) {
            return result;
        }
        for (JsonNode value : values) {
            if (!value.isObject()) {
                continue;
            }
            ObjectNode relation = objectMapper.createObjectNode();
            JsonNode from = value.path("from");
            JsonNode to = value.path("to");
            relation.put(
                    "source_customer_code",
                    firstText(
                            value,
                            List.of("source_customer_code", "source_code"),
                            text(from, "code")));
            relation.put(
                    "source_customer_name",
                    firstText(
                            value,
                            List.of("source_customer_name", "source_name", "source"),
                            endpointName(from)));
            relation.put(
                    "target_customer_code",
                    firstText(
                            value,
                            List.of("target_customer_code", "target_code"),
                            text(to, "code")));
            relation.put(
                    "target_customer_name",
                    firstText(
                            value,
                            List.of("target_customer_name", "target_name", "target"),
                            endpointName(to)));
            relation.put("relation_type", firstText(value, List.of("relation_type", "type"), ""));
            relation.put("evidence", firstText(value, List.of("evidence", "description"), ""));
            relation.put("customer_code", text(value, "customer_code"));
            relation.put("customer_name", text(value, "customer_name"));
            relation.put("direction", text(value, "direction"));
            relation.put("risk_weight", numberValue(value, "risk_weight"));
            relation.put("confidence", numberValue(value, "confidence"));
            result.add(relation);
        }
        return result;
    }

    /** 处理 relationPaths 对应的业务逻辑。 */
    private ArrayNode relationPaths(JsonNode values) {
        ArrayNode result = objectMapper.createArrayNode();
        if (!values.isArray()) {
            return result;
        }
        for (JsonNode value : values) {
            if (!value.isObject()) {
                continue;
            }
            ObjectNode path = objectMapper.createObjectNode();
            path.put("path", text(value, "path"));
            path.set("types", stringArray(value.path("types")));
            path.put("note", firstText(value, List.of("note", "description"), ""));
            result.add(path);
        }
        return result;
    }

    /** 处理 endpointName 对应的业务逻辑。 */
    private String endpointName(JsonNode endpoint) {
        if (endpoint.isTextual()) {
            return endpoint.asText();
        }
        return firstText(endpoint, List.of("customer_name", "name"), "");
    }

    /** 处理 targetSearch 对应的业务逻辑。 */
    private ObjectNode targetSearch(JsonNode value) {
        ObjectNode result = objectMapper.createObjectNode();
        result.set("queries", stringArray(value.path("queries")));
        result.put("result", text(value, "result"));
        result.put("relation_path_result", text(value, "relation_path_result"));
        return result;
    }

    /** 处理 toolErrors 对应的业务逻辑。 */
    private ArrayNode toolErrors(JsonNode values) {
        ArrayNode result = objectMapper.createArrayNode();
        if (!values.isArray()) {
            return result;
        }
        for (JsonNode value : values) {
            if (!value.isObject()) {
                continue;
            }
            ObjectNode error = objectMapper.createObjectNode();
            error.put(MessageRoles.TOOL, firstText(value, List.of(MessageRoles.TOOL, "name"), ""));
            error.put("code", text(value, "code"));
            error.put("message", firstText(value, List.of("message", "error"), ""));
            result.add(error);
        }
        return result;
    }

    /** 处理 stringArray 对应的业务逻辑。 */
    private ArrayNode stringArray(JsonNode values) {
        ArrayNode result = objectMapper.createArrayNode();
        if (!values.isArray()) {
            return result;
        }
        for (JsonNode value : values) {
            if (value.isValueNode()) {
                result.add(value.asText());
            }
        }
        return result;
    }

    /** 处理 firstResponseArray 对应的业务逻辑。 */
    private JsonNode firstResponseArray(ObjectNode source, List<String> keys) {
        for (String key : keys) {
            JsonNode value = source.get(key);
            if (value != null && value.isArray()) {
                return value;
            }
        }
        return objectMapper.getNodeFactory().missingNode();
    }

    /** 处理 firstArray 对应的业务逻辑。 */
    private JsonNode firstArray(ObjectNode source, List<String> keys) {
        for (String key : keys) {
            JsonNode value = source.get(key);
            if (value != null && value.isArray() && !value.isEmpty()) {
                return value;
            }
        }
        return objectMapper.getNodeFactory().missingNode();
    }

    /** 处理 containsCandidateType 对应的业务逻辑。 */
    private boolean containsCandidateType(ArrayNode candidates, String type) {
        for (JsonNode candidate : candidates) {
            if (type.equals(text(candidate, "candidate_type"))) {
                return true;
            }
        }
        return false;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    private boolean isSimulated(ObjectNode data) {
        if (data.path("is_simulated").asBoolean()) {
            return true;
        }
        String notice = firstText(data, List.of("evidence_notice", "dataset_notice"), "");
        if (notice.contains("模拟")) {
            return true;
        }
        Iterator<JsonNode> values = data.findValues("is_simulated").iterator();
        while (values.hasNext()) {
            if (values.next().asBoolean()) {
                return true;
            }
        }
        return false;
    }

    /** 处理 responseSchema 对应的业务逻辑。 */
    private ObjectNode responseSchema() {
        Map<String, Object> candidate =
                objectSchema(
                        Map.of(
                                "customer_code", stringSchema(),
                                "customer_name", stringSchema(),
                                "candidate_type", stringSchema(),
                                "description", stringSchema()));
        Map<String, Object> confirmedData =
                objectSchema(
                        Map.ofEntries(
                                Map.entry("confirmed_subject", candidate),
                                Map.entry("subject_candidates", arraySchema(candidate)),
                                Map.entry("related_companies", arraySchema(candidate)),
                                Map.entry("excluded_companies", arraySchema(candidate)),
                                Map.entry("confirmed_relations", arraySchema(relationSchema())),
                                Map.entry("confirmed_customers", arraySchema(stringSchema())),
                                Map.entry("confirmed", Map.of("type", "boolean")),
                                Map.entry("include_creditor_banks", Map.of("type", "boolean")),
                                Map.entry("include_industry_peers", Map.of("type", "boolean")),
                                Map.entry("accept_simulated_data", Map.of("type", "boolean")),
                                Map.entry("notes", stringSchema())));
        return objectMapper.valueToTree(
                Map.of(
                        "type",
                        "object",
                        "additionalProperties",
                        false,
                        "required",
                        List.of("schema_version", "action", "comment"),
                        "properties",
                        Map.of(
                                "schema_version", Map.of("type", "integer", "enum", List.of(1)),
                                "action",
                                        Map.of(
                                                "type",
                                                "string",
                                                "enum",
                                                RESPONSE_ACTIONS.stream().sorted().toList()),
                                "confirmed_data", confirmedData,
                                "comment",
                                        Map.of(
                                                "type",
                                                "string",
                                                "maxLength",
                                                ValidationLimits.MAX_REVIEW_COMMENT_LENGTH))));
    }

    /** 处理 objectSchema 对应的业务逻辑。 */
    private static Map<String, Object> objectSchema(Map<String, Object> properties) {
        return Map.of("type", "object", "additionalProperties", false, "properties", properties);
    }

    /** 处理 arraySchema 对应的业务逻辑。 */
    private static Map<String, Object> arraySchema(Map<String, Object> items) {
        return Map.of("type", "array", "items", items);
    }

    /** 处理 stringSchema 对应的业务逻辑。 */
    private static Map<String, Object> stringSchema() {
        return Map.of("type", "string");
    }

    /** 处理 booleanValue 对应的业务逻辑。 */
    private boolean booleanValue(ObjectNode value, String key, boolean fallback) {
        JsonNode field = value.get(key);
        return field != null && field.isBoolean() ? field.asBoolean() : fallback;
    }

    /** 处理 numberValue 对应的业务逻辑。 */
    private double numberValue(JsonNode value, String key) {
        JsonNode field = value.get(key);
        return field != null && field.isNumber() ? field.asDouble() : 0.0;
    }

    /** 处理 requiredText 对应的业务逻辑。 */
    private String requiredText(JsonNode value, String key) {
        String result = text(value, key);
        if (result.isBlank()) {
            throw invalid(ErrorMessages.HUMAN_INTERACTION_FIELD + key + ErrorMessages.IS_REQUIRED);
        }
        return result;
    }

    /** 处理 firstText 对应的业务逻辑。 */
    private String firstText(JsonNode value, List<String> keys, String fallback) {
        for (String key : keys) {
            String result = text(value, key);
            if (!result.isBlank()) {
                return result;
            }
        }
        return fallback;
    }

    /** 处理 text 对应的业务逻辑。 */
    private String text(JsonNode value, String key) {
        if (value == null || !value.isObject()) {
            return "";
        }
        JsonNode field = value.get(key);
        if (field == null || field.isNull() || field.isContainerNode()) {
            return "";
        }
        return field.asText("").strip();
    }

    /** 处理 invalid 对应的业务逻辑。 */
    private HumanInteractionContractException invalid(String message) {
        return new HumanInteractionContractException(message);
    }
}
