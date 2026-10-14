package com.agentscope.platform.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.common.exception.HumanInteractionContractException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

class HumanInteractionContractServiceTest {

    private ObjectMapper objectMapper;

    private HumanInteractionContractService service;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new HumanInteractionContractService(objectMapper);
    }

    @Test
    void shouldNormalizeModelSpecificCandidateGroupsToVersionedContract() {
        Map<String, Object> normalized =
                service.normalizeForPersistence(
                        Map.of(
                                "interaction_type", "customer_relation_confirmation",
                                "title", "确认关系",
                                "instruction", "确认主体及关联企业",
                                "data",
                                        Map.of(
                                                "evergrande_candidates",
                                                        List.of(
                                                                Map.of(
                                                                        "customer_code",
                                                                                "EVERGRANDE",
                                                                        "customer_name", "中国恒大集团",
                                                                        "type", "集团顶层")),
                                                "industry_peers",
                                                        List.of(
                                                                Map.of(
                                                                        "customer_code", "VANKE",
                                                                        "customer_name",
                                                                                "万科企业股份有限公司")),
                                                "target_institution_search",
                                                        Map.of(
                                                                "queries",
                                                                        List.of(
                                                                                "宁波银行",
                                                                                "Bank of Ningbo"),
                                                                "result", "全部 0 条候选",
                                                                "relation_path_result",
                                                                        "起点或终点客户不存在"),
                                                "evidence_notice", "全部为模拟数据")));

        assertThat(normalized).containsEntry("schema_version", 1);
        assertThat(normalized).containsEntry("interaction_type", "customer_relation_confirmation");
        Map<String, Object> data = stringObjectMap(normalized.get("data"));
        assertThat((List<?>) data.get("subject_candidates"))
                .singleElement()
                .satisfies(
                        value ->
                                assertThat(stringObjectMap(value))
                                        .containsEntry("customer_name", "宁波银行")
                                        .containsEntry("candidate_type", "subject"));
        List<String> candidateTypes =
                ((List<?>) data.get("related_companies"))
                        .stream()
                                .map(
                                        value ->
                                                String.valueOf(
                                                        stringObjectMap(value)
                                                                .get("candidate_type")))
                                .toList();
        assertThat(candidateTypes).containsExactly("集团顶层", "industry_peer");
        assertThat(data).doesNotContainKeys("evergrande_candidates", "industry_peers");
        assertThat(stringObjectMap(normalized.get("response_schema")))
                .containsEntry("additionalProperties", false);
    }

    @Test
    void shouldNormalizeLegacySubjectAndCandidates() {
        ObjectNode request =
                objectMapper.valueToTree(
                        Map.of(
                                "interaction_type", "customer_relation_confirmation",
                                "title", "确认关系",
                                "instruction", "请审核",
                                "data",
                                        Map.of(
                                                "subject",
                                                        Map.of(
                                                                "code",
                                                                "A",
                                                                "name",
                                                                "主体",
                                                                "is_simulated",
                                                                true),
                                                "candidates",
                                                        List.of(
                                                                Map.of(
                                                                        "code", "B", "name",
                                                                        "关联企业")),
                                                "relation_candidates",
                                                        List.of(
                                                                Map.of(
                                                                        "customer_code", "B",
                                                                        "customer_name", "关联企业",
                                                                        "direction", "B→A",
                                                                        "relation_type",
                                                                                "SUPPLIER_TO",
                                                                        "risk_weight", 0.8)),
                                                "relation_paths",
                                                        List.of(
                                                                Map.of(
                                                                        "path", "B → A",
                                                                        "types",
                                                                                List.of(
                                                                                        "SUPPLIER_TO"),
                                                                        "note", "供应链路径")))));

        ObjectNode normalized = service.normalizeForRead(request);

        assertThat(normalized.path("schema_version").asInt()).isEqualTo(1);
        assertThat(normalized.path("data").path("subject_candidates")).hasSize(1);
        assertThat(normalized.path("data").path("related_companies")).hasSize(1);
        assertThat(
                        normalized
                                .path("data")
                                .path("relation_candidates")
                                .path(0)
                                .path("risk_weight")
                                .asDouble())
                .isEqualTo(0.8);
        assertThat(normalized.path("data").path("relation_paths").path(0).path("path").asText())
                .isEqualTo("B → A");
        assertThat(normalized.path("data").path("is_simulated").asBoolean()).isTrue();
    }

    @Test
    void shouldEmitStableResponseAndIgnoreLegacyExtraFields() {
        ObjectNode request =
                objectMapper.valueToTree(
                        Map.of(
                                "interaction_type", "customer_relation_confirmation",
                                "title", "确认关系",
                                "instruction", "请审核",
                                "data",
                                        Map.of(
                                                "subject_candidates",
                                                        List.of(
                                                                Map.of(
                                                                        "customer_code",
                                                                        "A",
                                                                        "customer_name",
                                                                        "主体")),
                                                "related_companies",
                                                        List.of(
                                                                Map.of(
                                                                        "customer_code", "B",
                                                                        "customer_name", "同业",
                                                                        "candidate_type",
                                                                                "industry_peer")))));
        ObjectNode submitted =
                objectMapper.valueToTree(
                        Map.of(
                                "action", "amended",
                                "comment", "已核对",
                                "confirmed_data",
                                        Map.of(
                                                "confirmed_subject",
                                                        Map.of(
                                                                "customer_code",
                                                                "A",
                                                                "customer_name",
                                                                "主体"),
                                                "related_companies",
                                                        List.of(
                                                                Map.of(
                                                                        "customer_code", "B",
                                                                        "customer_name", "同业",
                                                                        "candidate_type",
                                                                                "industry_peer")),
                                                "prompt", "不应回传的展示字段")));

        ObjectNode normalized = service.normalizeResponse(request, submitted);

        assertThat(normalized.path("schema_version").asInt()).isEqualTo(1);
        assertThat(normalized.path("confirmed_data").path("include_industry_peers").asBoolean())
                .isTrue();
        assertThat(normalized.path("confirmed_data").has("prompt")).isFalse();
        assertThat(normalized.path("confirmed_data").path("confirmed_customers")).hasSize(2);
    }

    @Test
    void shouldPreserveFrontendExclusionsFromSharedV1Fixture() throws Exception {
        var fixture =
                objectMapper.readTree(
                        Path.of("web/src/test/fixtures/customer-relation-v1.json").toFile());
        ObjectNode normalized =
                service.normalizeResponse(
                        fixture.path("request"), (ObjectNode) fixture.path("response"));

        assertThat(normalized).isEqualTo(fixture.path("response"));
        assertThat(normalized.path("confirmed_data").path("related_companies")).isEmpty();
        assertThat(normalized.path("confirmed_data").path("confirmed_relations")).isEmpty();
    }

    @Test
    void shouldFallbackOnlyForOmittedArraysAndEmitMinimalRetry() throws Exception {
        var fixture =
                objectMapper.readTree(
                        Path.of("web/src/test/fixtures/customer-relation-v1.json").toFile());
        ObjectNode submitted = ((ObjectNode) fixture.path("response")).deepCopy();
        ObjectNode data = (ObjectNode) submitted.path("confirmed_data");
        data.remove("related_companies");
        data.remove("confirmed_relations");
        ObjectNode normalized = service.normalizeResponse(fixture.path("request"), submitted);
        assertThat(normalized.path("confirmed_data").path("related_companies")).hasSize(1);
        assertThat(normalized.path("confirmed_data").path("confirmed_relations")).hasSize(1);

        submitted.put("action", "retry");
        ObjectNode retry = service.normalizeResponse(fixture.path("request"), submitted);
        assertThat(retry.has("confirmed_data")).isFalse();
        assertThat(retry.path("schema_version").asInt()).isEqualTo(1);
    }

    @Test
    void shouldRejectMissingConfirmedDataAndOversizedComments() throws Exception {
        var fixture =
                objectMapper.readTree(
                        Path.of("web/src/test/fixtures/customer-relation-v1.json").toFile());
        ObjectNode submitted = ((ObjectNode) fixture.path("response")).deepCopy();
        submitted.remove("confirmed_data");
        assertThatThrownBy(() -> service.normalizeResponse(fixture.path("request"), submitted))
                .isInstanceOf(HumanInteractionContractException.class)
                .hasMessageContaining("confirmed_data 必须是对象");
        submitted.put("comment", "x".repeat(2001));
        assertThatThrownBy(() -> service.normalizeResponse(fixture.path("request"), submitted))
                .isInstanceOf(HumanInteractionContractException.class)
                .hasMessageContaining("不能超过 2000");
    }

    @Test
    void shouldRejectInvalidResponseAction() {
        ObjectNode request =
                objectMapper.valueToTree(
                        Map.of(
                                "interaction_type", "customer_relation_confirmation",
                                "title", "确认关系",
                                "instruction", "请审核",
                                "data", Map.of("subject", Map.of("code", "A", "name", "主体"))));
        ObjectNode response =
                objectMapper.valueToTree(
                        Map.of("action", "approve_anything", "confirmed_data", Map.of()));

        assertThatThrownBy(() -> service.normalizeResponse(request, response))
                .isInstanceOf(HumanInteractionContractException.class)
                .hasMessageContaining("response.action");
    }

    @Test
    void toolSchemaShouldDisallowArbitraryModelFields() {
        Map<String, Object> schema = HumanInteractionContractService.requestToolInputSchema();
        Map<String, Object> properties = stringObjectMap(schema.get("properties"));
        Map<String, Object> data = stringObjectMap(properties.get("data"));

        assertThat(schema).containsEntry("additionalProperties", false);
        assertThat(data).containsEntry("additionalProperties", false);
        assertThat(stringObjectMap(data.get("properties")))
                .containsKeys("subject_candidates", "related_companies")
                .doesNotContainKeys("evergrande_candidates", "industry_peers");
    }

    @Test
    void shouldValidatePublishedSkillExamplesAgainstActualToolSchema() throws Exception {
        for (String path :
                List.of(
                        "docs/skills/opinion-risk-investigation-v6.md",
                        "docs/skills/customer-entity-resolution.md")) {
            String markdown = java.nio.file.Files.readString(Path.of(path));
            int start = markdown.indexOf("```json") + "```json".length();
            int end = markdown.indexOf("```", start);
            String example = markdown.substring(start, end).strip();
            assertThat(
                            io.agentscope.core.tool.ToolValidator.validateInput(
                                    example, new RequestHumanInputTool().getParameters()))
                    .as(path)
                    .isNull();
            assertThat(
                            service.normalizeForRead(objectMapper.readTree(example))
                                    .path("data")
                                    .path("subject_candidates"))
                    .hasSize(1);
        }
    }

    @Test
    void shouldValidateCanonicalReviewExampleAndRejectInventedCandidateFields() throws Exception {
        ObjectNode request =
                objectMapper.valueToTree(
                        Map.of(
                                "schema_version",
                                1,
                                "interaction_type",
                                "customer_relation_confirmation",
                                "title",
                                "确认",
                                "instruction",
                                "请审核",
                                "data",
                                Map.of(
                                        "subject_candidates",
                                        List.of(
                                                Map.of(
                                                        "customer_code",
                                                        "",
                                                        "customer_name",
                                                        "未解析主体",
                                                        "candidate_type",
                                                        "subject",
                                                        "description",
                                                        "编码待核实")),
                                        "related_companies",
                                        List.of(
                                                Map.of(
                                                        "customer_code",
                                                        "ENTITY-1",
                                                        "customer_name",
                                                        "关联企业",
                                                        "candidate_type",
                                                        "related",
                                                        "description",
                                                        "待核实")))));
        Map<String, Object> schema = new RequestHumanInputTool().getParameters();
        assertThat(io.agentscope.core.tool.ToolValidator.validateInput(request.toString(), schema))
                .isNull();
        ObjectNode normalized = service.normalizeForRead(request);
        assertThat(
                        normalized
                                .path("data")
                                .path("subject_candidates")
                                .path(0)
                                .path("customer_code")
                                .asText())
                .isEmpty();
        ObjectNode candidate = (ObjectNode) request.path("data").path("related_companies").path(0);
        candidate.put("candidate_name", "关联企业");
        assertThat(io.agentscope.core.tool.ToolValidator.validateInput(request.toString(), schema))
                .contains("candidate_name");
        candidate.remove("candidate_name");
        candidate.put("candidate_code", "ENTITY-1");
        assertThat(io.agentscope.core.tool.ToolValidator.validateInput(request.toString(), schema))
                .contains("candidate_code");
        candidate.remove("candidate_code");
        candidate.put("customer_name", 123);
        assertThat(io.agentscope.core.tool.ToolValidator.validateInput(request.toString(), schema))
                .isNotNull();
    }

    @Test
    void shouldMoveLegacyEmptyPathResultsToDataGapsAndClearTheirBlock() {
        ObjectNode request =
                reviewWithIssues(
                        List.of(
                                Map.of(
                                        "tool",
                                        "get_relation_path",
                                        "message",
                                        "HANGZHOU_BANK -> EVERGRANDE 深度4内未找到关系路径")));
        ObjectNode normalized = service.normalizeForRead(request);
        assertThat(normalized.path("data").path("stage_blocked").asBoolean()).isFalse();
        assertThat(normalized.path("data").path("tool_errors")).isEmpty();
        assertThat(normalized.path("data").path("data_gaps")).hasSize(1);
        assertThat(service.normalizeForRead(normalized)).isEqualTo(normalized);
    }

    @Test
    void shouldKeepTimeoutsUnknownFailuresAndIndependentBlocks() {
        ObjectNode request =
                reviewWithIssues(
                        List.of(
                                Map.of(
                                        "tool",
                                        "get_relation_path",
                                        "code",
                                        "no_relation_path",
                                        "message",
                                        "无匹配"),
                                Map.of(
                                        "tool",
                                        "get_relation_path",
                                        "code",
                                        "timeout",
                                        "message",
                                        "深度4内未找到关系路径"),
                                Map.of("tool", "lookup", "message", "未知失败")));
        ObjectNode data = (ObjectNode) service.normalizeForRead(request).path("data");
        assertThat(data.path("stage_blocked").asBoolean()).isTrue();
        assertThat(data.path("tool_errors")).hasSize(2);
        assertThat(data.path("data_gaps")).hasSize(1);
        ObjectNode independent = reviewWithIssues(List.of());
        assertThat(
                        service.normalizeForRead(independent)
                                .path("data")
                                .path("stage_blocked")
                                .asBoolean())
                .isTrue();
    }

    private ObjectNode reviewWithIssues(List<Map<String, String>> issues) {
        return objectMapper.valueToTree(
                Map.of(
                        "interaction_type",
                        "customer_relation_confirmation",
                        "title",
                        "确认",
                        "instruction",
                        "请审核",
                        "data",
                        Map.of(
                                "subject",
                                Map.of("code", "EVENT", "name", "舆情主体"),
                                "stage_blocked",
                                true,
                                "tool_errors",
                                issues)));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> stringObjectMap(Object value) {
        return (Map<String, Object>) value;
    }
}
