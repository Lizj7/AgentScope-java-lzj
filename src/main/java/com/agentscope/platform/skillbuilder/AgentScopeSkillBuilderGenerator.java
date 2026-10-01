package com.agentscope.platform.skillbuilder;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderAsset;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderContext;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderMessage;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.agentscope.platform.workflow.WorkflowDefinitionException;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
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
import io.agentscope.extensions.model.openai.compat.deepseek.DeepSeekFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class AgentScopeSkillBuilderGenerator implements SkillBuilderGenerator {

    private static final Pattern SKILL_NAME = Pattern.compile("[a-z0-9][a-z0-9-]{1,127}");

    private final PlatformProperties properties;

    private final ObjectMapper objectMapper;

    private final WorkflowManifestValidator workflowValidator;

    public AgentScopeSkillBuilderGenerator(
            PlatformProperties properties,
            ObjectMapper objectMapper,
            WorkflowManifestValidator workflowValidator) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.workflowValidator = workflowValidator;
    }

    @Override
    public BuilderTurn generate(BuilderContext context) {
        if (!properties.isDeepseekConfigured()) {
            throw new SkillBuilderModelException("DEEPSEEK_API_KEY is not configured", true);
        }
        List<Msg> messages = new ArrayList<>();
        messages.add(message(MsgRole.SYSTEM, "system", systemPrompt(context)));
        context.messages().stream()
                .skip(Math.max(0, context.messages().size() - 20L))
                .forEach(item -> messages.add(message(
                        "assistant".equals(item.role()) ? MsgRole.ASSISTANT : MsgRole.USER,
                        "assistant".equals(item.role()) ? "skill-creator" : "user",
                        item.content())));
        try {
            OpenAIChatModel model = OpenAIChatModel.builder()
                    .apiKey(properties.getDeepseekApiKey())
                    .baseUrl(properties.getDeepseekBaseUrl())
                    .modelName(properties.getDeepseekModel())
                    .formatter(new DeepSeekFormatter())
                    .stream(false)
                    .generateOptions(GenerateOptions.builder()
                            .temperature(0.2)
                            .stream(false)
                            .build())
                    .build();
            List<ChatResponse> responses = model.stream(
                            messages,
                            List.of(),
                            GenerateOptions.builder().temperature(0.2).stream(false).build())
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
            throw new SkillBuilderModelException("SKILL creator model call failed", false, exception);
        }
    }

    private BuilderTurn parse(String response, BuilderContext current) {
        JsonNode root = parseObject(response);
        String assistantMessage = requiredText(root, "assistant_message");
        String suggestedName = requiredText(root, "suggested_name");
        if (!SKILL_NAME.matcher(suggestedName).matches()) {
            throw invalidResponse("suggested_name is invalid");
        }
        String displayName = requiredText(root, "suggested_display_name");
        String description = requiredText(root, "suggested_description");
        String skillType = requiredText(root, "suggested_skill_type");
        if (!List.of("orchestrator", "capability").contains(skillType)) {
            throw invalidResponse("suggested_skill_type is invalid");
        }
        JsonNode readinessNode = root.get("readiness");
        if (readinessNode == null || !readinessNode.canConvertToInt()) {
            throw invalidResponse("readiness must be an integer");
        }
        int readiness = readinessNode.intValue();
        if (readiness < 0 || readiness > 100) {
            throw invalidResponse("readiness must be between 0 and 100");
        }
        List<String> missing = stringList(root.get("missing_information"), "missing_information")
                .stream().limit(10).toList();
        ArrayNode resources = objectArray(
                root.get("suggested_resource_structure"),
                "suggested_resource_structure");
        String draft = SkillMarkdownSupport.canonicalMarkdown(
                suggestedName,
                description,
                requiredText(root, "draft_markdown"),
                objectMapper);
        if ("orchestrator".equals(skillType)) {
            try {
                workflowValidator.parse(draft);
            } catch (WorkflowDefinitionException exception) {
                missing = new ArrayList<>(missing);
                missing.add("主控工作流需要完整且合法的 workflow YAML 定义");
                missing = missing.stream().distinct().limit(10).toList();
                readiness = Math.min(readiness, 85);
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

    private JsonNode parseObject(String response) {
        String cleaned = response == null ? "" : response.strip();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```(?:json)?\\s*", "")
                    .replaceFirst("\\s*```$", "");
        }
        int first = cleaned.indexOf('{');
        int last = cleaned.lastIndexOf('}');
        if (first < 0 || last < first) {
            throw invalidResponse("response is not a JSON object");
        }
        try {
            JsonNode value = objectMapper.readTree(cleaned.substring(first, last + 1));
            if (!value.isObject()) {
                throw invalidResponse("response is not a JSON object");
            }
            return value;
        } catch (JsonProcessingException exception) {
            throw new SkillBuilderModelException(
                    "SKILL creator returned invalid JSON", false, exception);
        }
    }

    private List<String> stringList(JsonNode node, String field) {
        if (node == null || !node.isArray()) {
            throw invalidResponse(field + " must be an array");
        }
        List<String> result = new ArrayList<>();
        for (JsonNode item : node) {
            if (!item.isTextual()) {
                throw invalidResponse(field + " must contain strings");
            }
            result.add(item.textValue());
        }
        return result;
    }

    private ArrayNode objectArray(JsonNode node, String field) {
        if (!(node instanceof ArrayNode array)) {
            throw invalidResponse(field + " must be an array");
        }
        ArrayNode result = objectMapper.createArrayNode();
        for (JsonNode item : array) {
            if (item.isObject() && result.size() < 20) {
                result.add(item.deepCopy());
            }
        }
        return result;
    }

    private String requiredText(JsonNode root, String field) {
        JsonNode value = root.get(field);
        if (value == null || !value.isTextual() || value.textValue().isBlank()) {
            throw invalidResponse(field + " must be a non-empty string");
        }
        return value.textValue();
    }

    private SkillBuilderModelException invalidResponse(String message) {
        return new SkillBuilderModelException("Invalid SKILL creator response: " + message, false);
    }

    private Msg message(MsgRole role, String name, String content) {
        return Msg.builder().role(role).name(name).textContent(content).build();
    }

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
                """.formatted(
                context.draftMarkdown().isBlank() ? "尚未生成。" : context.draftMarkdown(),
                assetContext(context.assets()));
    }

    private String assetContext(List<BuilderAsset> assets) {
        if (assets.isEmpty()) {
            return "暂无附件。";
        }
        int remaining = 12_000;
        StringBuilder result = new StringBuilder();
        for (BuilderAsset asset : assets) {
            int length = Math.min(Math.min(asset.content().length(), 4_000), remaining);
            result.append("### ").append(asset.relativePath())
                    .append(" (").append(asset.resourceType()).append(", ")
                    .append(asset.sizeBytes()).append(" bytes)\n")
                    .append(asset.content(), 0, length).append("\n\n");
            remaining -= length;
            if (remaining <= 0) {
                result.append("其余附件内容未加载；可依据文件名规划引用方式。");
                break;
            }
        }
        return result.toString();
    }

    public static class SkillBuilderModelException extends RuntimeException {

        private final boolean configurationMissing;

        public SkillBuilderModelException(String message, boolean configurationMissing) {
            super(message);
            this.configurationMissing = configurationMissing;
        }

        public SkillBuilderModelException(
                String message,
                boolean configurationMissing,
                Throwable cause) {
            super(message, cause);
            this.configurationMissing = configurationMissing;
        }

        public boolean isConfigurationMissing() {
            return configurationMissing;
        }
    }
}
