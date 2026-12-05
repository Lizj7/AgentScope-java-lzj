package com.hzbank.risk.newsagent.service.skillbuilder;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.ResourceLimits;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.common.platform.exception.SkillBuilderModelException;
import com.hzbank.risk.newsagent.common.platform.exception.WorkflowDefinitionException;
import com.hzbank.risk.newsagent.config.platform.OpenAIModelFactory;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderAsset;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderContext;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.extensions.model.openai.OpenAIChatModel;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** AgentScopeSkillBuilderGenerator 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class AgentScopeSkillBuilderGenerator implements SkillBuilderGenerator {

    private static final Pattern SKILL_NAME = Pattern.compile("[a-z0-9][a-z0-9-]{1,127}");

    private final PlatformProperties properties;

    private final ObjectMapper objectMapper;

    private final WorkflowManifestValidator workflowValidator;

    /** 处理 generate 对应的业务逻辑。 */
    @Override
    public BuilderTurn generate(BuilderContext context) {
        if (!properties.isModelConfigured()) {
            throw new SkillBuilderModelException(
                    ErrorMessages.LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED, true);
        }
        List<Msg> messages = new ArrayList<>();
        messages.add(message(MsgRole.SYSTEM, MessageRoles.SYSTEM, systemPrompt(context)));
        context.messages().stream()
                .skip(
                        Math.max(
                                0,
                                context.messages().size()
                                        - RuntimeLimits.MIN_MODEL_TIMEOUT_SECONDS))
                .forEach(
                        item ->
                                messages.add(
                                        message(
                                                MessageRoles.ASSISTANT.equals(item.role())
                                                        ? MsgRole.ASSISTANT
                                                        : MsgRole.USER,
                                                MessageRoles.ASSISTANT.equals(item.role())
                                                        ? "skill-creator"
                                                        : MessageRoles.USER,
                                                item.content())));
        try {
            OpenAIChatModel model =
                    OpenAIModelFactory.create(
                            properties,
                            properties.getLlmModel(),
                            RuntimeLimits.BUILDER_TEMPERATURE,
                            false,
                            null);
            List<ChatResponse> responses =
                    model.stream(
                                    messages,
                                    List.of(),
                                    GenerateOptions.builder()
                                            .temperature(RuntimeLimits.BUILDER_TEMPERATURE)
                                            .stream(false)
                                            .build())
                            .collectList()
                            .block();
            StringBuilder output = new StringBuilder();
            for (ChatResponse response : responses == null ? List.<ChatResponse>of() : responses) {
                response.getContent().stream()
                        .filter(TextBlock.class::isInstance)
                        .map(TextBlock.class::cast)
                        .map(TextBlock::getText)
                        .forEach(output::append);
            }
            return parse(output.toString(), context);
        } catch (SkillBuilderModelException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new SkillBuilderModelException(
                    ErrorMessages.SKILL_CREATOR_MODEL_CALL_FAILED, false, exception);
        }
    }

    /** 解析输入数据并校验格式。 */
    private BuilderTurn parse(String response, BuilderContext current) {
        JsonNode root = parseObject(response);
        String assistantMessage = requiredText(root, "assistant_message");
        String suggestedName = requiredText(root, "suggested_name");
        if (!SKILL_NAME.matcher(suggestedName).matches()) {
            throw invalidResponse(ErrorMessages.SUGGESTED_NAME_IS_INVALID);
        }
        String displayName = requiredText(root, "suggested_display_name");
        String description = requiredText(root, "suggested_description");
        String skillType = requiredText(root, "suggested_skill_type");
        if (!List.of(SkillTypes.ORCHESTRATOR, SkillTypes.CAPABILITY).contains(skillType)) {
            throw invalidResponse(ErrorMessages.SUGGESTED_SKILL_TYPE_IS_INVALID);
        }
        JsonNode readinessNode = root.get("readiness");
        if (readinessNode == null || !readinessNode.canConvertToInt()) {
            throw invalidResponse(ErrorMessages.READINESS_MUST_BE_AN_INTEGER);
        }
        int readiness = readinessNode.intValue();
        if (readiness < 0 || readiness > RuntimeLimits.MAX_READINESS_PERCENT) {
            throw invalidResponse(ErrorMessages.READINESS_MUST_BE_BETWEEN_0_AND_100);
        }
        List<String> missing =
                stringList(root.get("missing_information"), "missing_information").stream()
                        .limit(RuntimeLimits.MIN_BUILDER_ITERATIONS)
                        .toList();
        ArrayNode resources =
                objectArray(
                        root.get("suggested_resource_structure"), "suggested_resource_structure");
        String draft =
                SkillMarkdownSupport.canonicalMarkdown(
                        suggestedName,
                        description,
                        requiredText(root, "draft_markdown"),
                        objectMapper);
        if (SkillTypes.ORCHESTRATOR.equals(skillType)) {
            try {
                workflowValidator.parse(draft);
            } catch (WorkflowDefinitionException exception) {
                missing = new ArrayList<>(missing);
                missing.add("主控工作流需要完整且合法的 workflow YAML 定义");
                missing =
                        missing.stream()
                                .distinct()
                                .limit(RuntimeLimits.MIN_BUILDER_ITERATIONS)
                                .toList();
                readiness = Math.min(readiness, RuntimeLimits.DRAFT_READY_PERCENT);
            }
        }
        return new BuilderTurn(
                assistantMessage,
                draft,
                suggestedName,
                displayName,
                description,
                skillType,
                readiness,
                List.copyOf(missing),
                resources);
    }

    /** 解析输入数据并校验格式。 */
    private JsonNode parseObject(String response) {
        String cleaned = response == null ? "" : response.strip();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "");
        }
        int first = cleaned.indexOf('{');
        int last = cleaned.lastIndexOf('}');
        if (first < 0 || last < first) {
            throw invalidResponse(ErrorMessages.RESPONSE_IS_NOT_A_JSON_OBJECT);
        }
        try {
            JsonNode value = objectMapper.readTree(cleaned.substring(first, last + 1));
            if (!value.isObject()) {
                throw invalidResponse(ErrorMessages.RESPONSE_IS_NOT_A_JSON_OBJECT);
            }
            return value;
        } catch (JsonProcessingException exception) {
            throw new SkillBuilderModelException(
                    ErrorMessages.SKILL_CREATOR_RETURNED_INVALID_JSON, false, exception);
        }
    }

    /** 处理 stringList 对应的业务逻辑。 */
    private List<String> stringList(JsonNode node, String field) {
        if (node == null || !node.isArray()) {
            throw invalidResponse(field + ErrorMessages.MUST_BE_AN_ARRAY_98);
        }
        List<String> result = new ArrayList<>();
        for (JsonNode item : node) {
            if (!item.isTextual()) {
                throw invalidResponse(field + ErrorMessages.MUST_CONTAIN_STRINGS);
            }
            result.add(item.textValue());
        }
        return result;
    }

    /** 处理 objectArray 对应的业务逻辑。 */
    private ArrayNode objectArray(JsonNode node, String field) {
        if (!(node instanceof ArrayNode array)) {
            throw invalidResponse(field + ErrorMessages.MUST_BE_AN_ARRAY_100);
        }
        ArrayNode result = objectMapper.createArrayNode();
        for (JsonNode item : array) {
            if (item.isObject() && result.size() < RuntimeLimits.DEFAULT_BUILDER_ITERATIONS) {
                result.add(item.deepCopy());
            }
        }
        return result;
    }

    /** 处理 requiredText 对应的业务逻辑。 */
    private String requiredText(JsonNode root, String field) {
        JsonNode value = root.get(field);
        if (value == null || !value.isTextual() || value.textValue().isBlank()) {
            throw invalidResponse(field + ErrorMessages.MUST_BE_A_NON_EMPTY_STRING_101);
        }
        return value.textValue();
    }

    /** 处理 invalidResponse 对应的业务逻辑。 */
    private SkillBuilderModelException invalidResponse(String message) {
        return new SkillBuilderModelException(
                ErrorMessages.INVALID_SKILL_CREATOR_RESPONSE + message, false);
    }

    /** 处理 message 对应的业务逻辑。 */
    private Msg message(MsgRole role, String name, String content) {
        return Msg.builder().role(role).name(name).textContent(content).build();
    }

    /** 处理 systemPrompt 对应的业务逻辑。 */
    private String systemPrompt(BuilderContext context) {
        return """
        你是一个对话式 SKILL 创建器。通过简短、自然的中文对话，把用户模糊的需求逐步沉淀为可发布的
        SKILL.md。只追问会实质影响行为的信息；需求明确时直接更新完整草稿。SKILL.md 必须有 name 与
        description YAML frontmatter，name 只能使用小写字母、数字和连字符。判断类型为 orchestrator 或
        capability；orchestrator 必须自动生成合法的 workflow，包含 version、initial、stages、next 和终态。
        可复用确定性逻辑放 scripts/，详细资料放 references/，输出素材放 assets/；正文说明何时读取资源。
        不发明未授权的外部操作，也不声称已执行附件脚本。

        当前草稿：
        <current-draft>
        %s
        </current-draft>

        当前附件：
        <resources>
        %s
        </resources>

        只返回一个 JSON 对象，不要使用 Markdown 代码围栏。字段必须为 assistant_message、draft_markdown、
        suggested_name、suggested_display_name、suggested_description、suggested_skill_type、readiness、
        missing_information、suggested_resource_structure。readiness 是 0 到 100 的整数；最后两个字段为数组。
        """
                .formatted(
                        context.draftMarkdown().isBlank() ? "尚未生成。" : context.draftMarkdown(),
                        assetContext(context.assets()));
    }

    /** 处理 assetContext 对应的业务逻辑。 */
    private String assetContext(List<BuilderAsset> assets) {
        if (assets.isEmpty()) {
            return "暂无附件。";
        }
        int remaining = ResourceLimits.MAX_BUILDER_ASSET_CONTEXT;
        StringBuilder result = new StringBuilder();
        for (BuilderAsset asset : assets) {
            int length =
                    Math.min(
                            Math.min(
                                    asset.content().length(),
                                    ResourceLimits.MAX_ASSET_PREVIEW_CHARACTERS),
                            remaining);
            result.append("### ")
                    .append(asset.relativePath())
                    .append(" (")
                    .append(asset.resourceType())
                    .append(", ")
                    .append(asset.sizeBytes())
                    .append(" bytes)\n")
                    .append(asset.content(), 0, length)
                    .append("\n\n");
            remaining -= length;
            if (remaining <= 0) {
                result.append("其余附件内容未加载；可依据文件名规划引用方式。");
                break;
            }
        }
        return result.toString();
    }
}
