package com.hzbank.risk.newsagent.workflow.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.common.platform.exception.WorkflowDefinitionException;

import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** WorkflowManifestValidator 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class WorkflowManifestValidator {

    private static final Pattern FRONTMATTER =
            Pattern.compile("^---\\s*\\R(.*?)\\R---\\s*(?:\\R|$)", Pattern.DOTALL);

    private static final Pattern STAGE_CODE = Pattern.compile("[a-z][a-z0-9_]{0,127}");

    private static final Set<String> WORKFLOW_FIELDS = Set.of("version", "initial", "stages");

    private static final Set<String> STAGE_FIELDS = Set.of("next", "terminal", "exit_requires");

    private static final Set<String> REQUIREMENT_FIELDS =
            Set.of("tools", "human_interactions", "stage_output");

    private final Yaml yaml = createYaml();

    /** 创建业务对象并返回处理结果。 */
    private static Yaml createYaml() {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(RuntimeLimits.MAX_WORKFLOW_STAGES);
        return new Yaml(new SafeConstructor(options));
    }

    /** 校验输入内容与业务约束。 */
    public void validateForPublication(String markdown, String skillType, boolean published) {
        if (!published || !SkillTypes.ORCHESTRATOR.equals(skillType)) {
            return;
        }
        if (!hasWorkflowManifest(markdown)) {
            return;   // 自由 orchestrator：发布期不强制 workflow manifest
        }
        parse(markdown);   // 受控 orchestrator：原逻辑不变
    }

    /**
     * 探测 orchestrator SKILL.md 是否声明了 workflow manifest。
     *
     * <p>无 frontmatter 或 root map 不含 "workflow" 键 → false（自由模式）；
     * YAML 解析异常保守返回 true，走原强校验路径避免漏拦。
     */
    public boolean hasWorkflowManifest(String markdown) {
        if (markdown == null) {
            return false;
        }
        Matcher matcher = FRONTMATTER.matcher(markdown.strip());
        if (!matcher.find()) {
            return false;
        }
        try {
            Object loaded = yaml.load(matcher.group(1));
            return loaded instanceof Map<?, ?> root && root.containsKey("workflow");
        } catch (YAMLException exception) {
            return true;
        }
    }

    /** 解析输入数据并校验格式。 */
    public WorkflowSpec parse(String markdown) {
        Matcher matcher = FRONTMATTER.matcher(markdown == null ? "" : markdown.strip());
        if (!matcher.find()) {
            throw error("frontmatter", ErrorMessages.YAML_FRONTMATTER_IS_REQUIRED, "missing");
        }
        Object frontmatter;
        try {
            frontmatter = yaml.load(matcher.group(1));
        } catch (YAMLException exception) {
            throw error("frontmatter", ErrorMessages.INVALID_YAML + exception.getMessage(), "yaml");
        }
        Map<String, Object> root = stringMap(frontmatter, "frontmatter");
        Object workflowValue = root.get("workflow");
        if (workflowValue == null) {
            throw error(
                    "workflow",
                    ErrorMessages.ORCHESTRATOR_SKILL_MUST_DEFINE_A_WORKFLOW_MANIFEST,
                    "missing");
        }
        Map<String, Object> workflow = stringMap(workflowValue, "workflow");
        rejectUnknown(workflow, WORKFLOW_FIELDS, "workflow");
        int version = integer(workflow.getOrDefault("version", 1), "workflow.version");
        if (version < 1) {
            throw error("workflow.version", ErrorMessages.VERSION_MUST_BE_AT_LEAST_1, "value");
        }
        String initial = requiredString(workflow.get("initial"), "workflow.initial");
        Map<String, Object> stageValues = stringMap(workflow.get("stages"), "workflow.stages");
        if (stageValues.isEmpty()) {
            throw error(
                    "workflow.stages",
                    ErrorMessages.WORKFLOW_MUST_DEFINE_AT_LEAST_ONE_STAGE,
                    "value");
        }
        Map<String, WorkflowStage> stages = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : stageValues.entrySet()) {
            String code = entry.getKey();
            if (!STAGE_CODE.matcher(code).matches()) {
                throw error(
                        "workflow.stages." + code,
                        ErrorMessages.STAGE_CODES_MUST_USE_LOWERCASE_LETTERS_DIGITS_AND_UNDERSCORES,
                        "value");
            }
            stages.put(code, stage(entry.getValue(), "workflow.stages." + code));
        }
        validateGraph(initial, stages);
        return new WorkflowSpec(version, initial, Map.copyOf(stages));
    }

    /** 处理 stage 对应的业务逻辑。 */
    private WorkflowStage stage(Object value, String path) {
        Map<String, Object> stage = stringMap(value, path);
        rejectUnknown(stage, STAGE_FIELDS, path);
        List<String> next = stringList(stage.getOrDefault("next", List.of()), path + ".next");
        requireUnique(next, path + ".next", ErrorMessages.NEXT_STAGE_TARGETS_MUST_BE_UNIQUE);
        boolean terminal = bool(stage.getOrDefault("terminal", false), path + ".terminal");
        Map<String, Object> requirementValues =
                stage.containsKey("exit_requires")
                        ? stringMap(stage.get("exit_requires"), path + ".exit_requires")
                        : Map.of();
        rejectUnknown(requirementValues, REQUIREMENT_FIELDS, path + ".exit_requires");
        List<String> tools =
                trimmedNames(
                        requirementValues.getOrDefault("tools", List.of()),
                        path + ".exit_requires.tools");
        List<String> interactions =
                trimmedNames(
                        requirementValues.getOrDefault("human_interactions", List.of()),
                        path + ".exit_requires.human_interactions");
        boolean stageOutput =
                bool(
                        requirementValues.getOrDefault("stage_output", false),
                        path + ".exit_requires.stage_output");
        return new WorkflowStage(
                List.copyOf(next),
                terminal,
                new WorkflowExitRequirements(
                        List.copyOf(tools), List.copyOf(interactions), stageOutput));
    }

    /** 校验输入内容与业务约束。 */
    private void validateGraph(String initial, Map<String, WorkflowStage> stages) {
        if (!stages.containsKey(initial)) {
            throw error(
                    "workflow.initial",
                    ErrorMessages.INITIAL_STAGE + initial + ErrorMessages.IS_NOT_DEFINED,
                    "value");
        }
        Set<String> terminals = new HashSet<>();
        for (Map.Entry<String, WorkflowStage> entry : stages.entrySet()) {
            String code = entry.getKey();
            WorkflowStage stage = entry.getValue();
            if (stage.terminal()) {
                terminals.add(code);
            }
            List<String> missing =
                    stage.next().stream().filter(target -> !stages.containsKey(target)).toList();
            if (!missing.isEmpty()) {
                throw error(
                        "workflow.stages." + code + ".next",
                        ErrorMessages.STAGE
                                + code
                                + ErrorMessages.REFERENCES_UNDEFINED_NEXT_STAGES
                                + String.join(", ", missing),
                        "value");
            }
            if (stage.terminal() && !stage.next().isEmpty()) {
                throw error(
                        "workflow.stages." + code,
                        ErrorMessages.TERMINAL_STAGE
                                + code
                                + ErrorMessages.CANNOT_DEFINE_NEXT_STAGES,
                        "value");
            }
            if (!stage.terminal() && stage.next().isEmpty()) {
                throw error(
                        "workflow.stages." + code,
                        ErrorMessages.NON_TERMINAL_STAGE
                                + code
                                + ErrorMessages.MUST_DEFINE_A_NEXT_STAGE,
                        "value");
            }
        }
        if (terminals.isEmpty()) {
            throw error(
                    "workflow.stages",
                    ErrorMessages.WORKFLOW_MUST_DEFINE_AT_LEAST_ONE_TERMINAL_STAGE,
                    "value");
        }
        Set<String> reachable = new LinkedHashSet<>();
        Deque<String> pending = new ArrayDeque<>();
        reachable.add(initial);
        pending.add(initial);
        while (!pending.isEmpty()) {
            String current = pending.removeFirst();
            for (String target : stages.get(current).next()) {
                if (reachable.add(target)) {
                    pending.addLast(target);
                }
            }
        }
        List<String> unreachable =
                stages.keySet().stream()
                        .filter(code -> !reachable.contains(code))
                        .sorted()
                        .toList();
        if (!unreachable.isEmpty()) {
            throw error(
                    "workflow.stages",
                    ErrorMessages.WORKFLOW_CONTAINS_UNREACHABLE_STAGES
                            + String.join(", ", unreachable),
                    "value");
        }
    }

    /** 处理 trimmedNames 对应的业务逻辑。 */
    private List<String> trimmedNames(Object value, String path) {
        List<String> names = new ArrayList<>();
        for (String item : stringList(value, path)) {
            String cleaned = item.strip();
            if (cleaned.isEmpty()) {
                throw error(path, ErrorMessages.REQUIREMENT_NAMES_CANNOT_BE_EMPTY, "value");
            }
            names.add(cleaned);
        }
        requireUnique(names, path, ErrorMessages.REQUIREMENT_NAMES_MUST_BE_UNIQUE);
        return names;
    }

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    private void requireUnique(List<String> values, String path, String message) {
        if (new LinkedHashSet<>(values).size() != values.size()) {
            throw error(path, message, "value");
        }
    }

    /** 处理 rejectUnknown 对应的业务逻辑。 */
    private void rejectUnknown(Map<String, Object> value, Set<String> allowed, String path) {
        List<String> unknown =
                value.keySet().stream().filter(key -> !allowed.contains(key)).sorted().toList();
        if (!unknown.isEmpty()) {
            throw error(
                    path,
                    ErrorMessages.UNKNOWN_FIELDS + String.join(", ", unknown),
                    "extra_forbidden");
        }
    }

    /** 处理 stringMap 对应的业务逻辑。 */
    private Map<String, Object> stringMap(Object value, String path) {
        if (!(value instanceof Map<?, ?> input)) {
            throw error(path, ErrorMessages.MUST_BE_AN_OBJECT, "type");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : input.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw error(path, ErrorMessages.OBJECT_KEYS_MUST_BE_STRINGS, "type");
            }
            result.put(key, entry.getValue());
        }
        return result;
    }

    /** 处理 stringList 对应的业务逻辑。 */
    private List<String> stringList(Object value, String path) {
        if (!(value instanceof List<?> input)) {
            throw error(path, ErrorMessages.MUST_BE_AN_ARRAY, "type");
        }
        List<String> result = new ArrayList<>();
        for (Object item : input) {
            if (!(item instanceof String text)) {
                throw error(path, ErrorMessages.ARRAY_VALUES_MUST_BE_STRINGS, "type");
            }
            result.add(text);
        }
        return result;
    }

    /** 处理 requiredString 对应的业务逻辑。 */
    private String requiredString(Object value, String path) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw error(path, ErrorMessages.MUST_BE_A_NON_EMPTY_STRING, "type");
        }
        return text;
    }

    /** 处理 integer 对应的业务逻辑。 */
    private int integer(Object value, String path) {
        if (!(value instanceof Integer number)) {
            throw error(path, ErrorMessages.MUST_BE_AN_INTEGER_89, "type");
        }
        return number;
    }

    /** 处理 bool 对应的业务逻辑。 */
    private boolean bool(Object value, String path) {
        if (!(value instanceof Boolean result)) {
            throw error(path, ErrorMessages.MUST_BE_A_BOOLEAN, "type");
        }
        return result;
    }

    /** 处理 error 对应的业务逻辑。 */
    private WorkflowDefinitionException error(String path, String message, String type) {
        return new WorkflowDefinitionException(
                List.of(
                        Map.of(
                                "path", path,
                                "message", message,
                                "type", type)));
    }

    /** WorkflowSpec 类型，封装当前模块的数据与行为。 */
    public record WorkflowSpec(int version, String initial, Map<String, WorkflowStage> stages) {}

    /** WorkflowStage 类型，封装当前模块的数据与行为。 */
    public record WorkflowStage(
            List<String> next, boolean terminal, WorkflowExitRequirements exitRequires) {}

    /** WorkflowExitRequirements 类型，封装当前模块的数据与行为。 */
    public record WorkflowExitRequirements(
            List<String> tools, List<String> humanInteractions, boolean stageOutput) {}
}
