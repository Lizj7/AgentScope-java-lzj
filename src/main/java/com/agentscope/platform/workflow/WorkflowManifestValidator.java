package com.agentscope.platform.workflow;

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
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

@Component
public class WorkflowManifestValidator {

    private static final Pattern FRONTMATTER = Pattern.compile(
            "^---\\s*\\R(.*?)\\R---\\s*(?:\\R|$)",
            Pattern.DOTALL);

    private static final Pattern STAGE_CODE = Pattern.compile("[a-z][a-z0-9_]{0,127}");

    private static final Set<String> WORKFLOW_FIELDS = Set.of("version", "initial", "stages");

    private static final Set<String> STAGE_FIELDS = Set.of("next", "terminal", "exit_requires");

    private static final Set<String> REQUIREMENT_FIELDS = Set.of(
            "tools", "human_interactions", "stage_output");

    private final Yaml yaml;

    public WorkflowManifestValidator() {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(50);
        this.yaml = new Yaml(new SafeConstructor(options));
    }

    public void validateForPublication(String markdown, String skillType, boolean published) {
        if (!published || !"orchestrator".equals(skillType)) {
            return;
        }
        parse(markdown);
    }

    public WorkflowSpec parse(String markdown) {
        Matcher matcher = FRONTMATTER.matcher(markdown == null ? "" : markdown.strip());
        if (!matcher.find()) {
            throw error("frontmatter", "YAML frontmatter is required", "missing");
        }
        Object frontmatter;
        try {
            frontmatter = yaml.load(matcher.group(1));
        } catch (YAMLException exception) {
            throw error("frontmatter", "Invalid YAML: " + exception.getMessage(), "yaml");
        }
        Map<String, Object> root = stringMap(frontmatter, "frontmatter");
        Object workflowValue = root.get("workflow");
        if (workflowValue == null) {
            throw error(
                    "workflow",
                    "orchestrator SKILL must define a workflow manifest",
                    "missing");
        }
        Map<String, Object> workflow = stringMap(workflowValue, "workflow");
        rejectUnknown(workflow, WORKFLOW_FIELDS, "workflow");
        int version = integer(workflow.getOrDefault("version", 1), "workflow.version");
        if (version < 1) {
            throw error("workflow.version", "version must be at least 1", "value");
        }
        String initial = requiredString(workflow.get("initial"), "workflow.initial");
        Map<String, Object> stageValues = stringMap(workflow.get("stages"), "workflow.stages");
        if (stageValues.isEmpty()) {
            throw error("workflow.stages", "workflow must define at least one stage", "value");
        }
        Map<String, WorkflowStage> stages = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : stageValues.entrySet()) {
            String code = entry.getKey();
            if (!STAGE_CODE.matcher(code).matches()) {
                throw error(
                        "workflow.stages." + code,
                        "stage codes must use lowercase letters, digits and underscores",
                        "value");
            }
            stages.put(code, stage(entry.getValue(), "workflow.stages." + code));
        }
        validateGraph(initial, stages);
        return new WorkflowSpec(version, initial, Map.copyOf(stages));
    }

    private WorkflowStage stage(Object value, String path) {
        Map<String, Object> stage = stringMap(value, path);
        rejectUnknown(stage, STAGE_FIELDS, path);
        List<String> next = stringList(stage.getOrDefault("next", List.of()), path + ".next");
        requireUnique(next, path + ".next", "next stage targets must be unique");
        boolean terminal = bool(stage.getOrDefault("terminal", false), path + ".terminal");
        Map<String, Object> requirementValues = stage.containsKey("exit_requires")
                ? stringMap(stage.get("exit_requires"), path + ".exit_requires") : Map.of();
        rejectUnknown(requirementValues, REQUIREMENT_FIELDS, path + ".exit_requires");
        List<String> tools = trimmedNames(
                requirementValues.getOrDefault("tools", List.of()),
                path + ".exit_requires.tools");
        List<String> interactions = trimmedNames(
                requirementValues.getOrDefault("human_interactions", List.of()),
                path + ".exit_requires.human_interactions");
        boolean stageOutput = bool(
                requirementValues.getOrDefault("stage_output", false),
                path + ".exit_requires.stage_output");
        return new WorkflowStage(
                List.copyOf(next),
                terminal,
                new WorkflowExitRequirements(
                        List.copyOf(tools), List.copyOf(interactions), stageOutput));
    }

    private void validateGraph(String initial, Map<String, WorkflowStage> stages) {
        if (!stages.containsKey(initial)) {
            throw error(
                    "workflow.initial",
                    "initial stage '" + initial + "' is not defined",
                    "value");
        }
        Set<String> terminals = new HashSet<>();
        for (Map.Entry<String, WorkflowStage> entry : stages.entrySet()) {
            String code = entry.getKey();
            WorkflowStage stage = entry.getValue();
            if (stage.terminal()) {
                terminals.add(code);
            }
            List<String> missing = stage.next().stream()
                    .filter(target -> !stages.containsKey(target))
                    .toList();
            if (!missing.isEmpty()) {
                throw error(
                        "workflow.stages." + code + ".next",
                        "stage '" + code + "' references undefined next stages: "
                                + String.join(", ", missing),
                        "value");
            }
            if (stage.terminal() && !stage.next().isEmpty()) {
                throw error(
                        "workflow.stages." + code,
                        "terminal stage '" + code + "' cannot define next stages",
                        "value");
            }
            if (!stage.terminal() && stage.next().isEmpty()) {
                throw error(
                        "workflow.stages." + code,
                        "non-terminal stage '" + code + "' must define a next stage",
                        "value");
            }
        }
        if (terminals.isEmpty()) {
            throw error(
                    "workflow.stages",
                    "workflow must define at least one terminal stage",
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
        List<String> unreachable = stages.keySet().stream()
                .filter(code -> !reachable.contains(code))
                .sorted()
                .toList();
        if (!unreachable.isEmpty()) {
            throw error(
                    "workflow.stages",
                    "workflow contains unreachable stages: " + String.join(", ", unreachable),
                    "value");
        }
    }

    private List<String> trimmedNames(Object value, String path) {
        List<String> names = new ArrayList<>();
        for (String item : stringList(value, path)) {
            String cleaned = item.strip();
            if (cleaned.isEmpty()) {
                throw error(path, "requirement names cannot be empty", "value");
            }
            names.add(cleaned);
        }
        requireUnique(names, path, "requirement names must be unique");
        return names;
    }

    private void requireUnique(List<String> values, String path, String message) {
        if (new LinkedHashSet<>(values).size() != values.size()) {
            throw error(path, message, "value");
        }
    }

    private void rejectUnknown(Map<String, Object> value, Set<String> allowed, String path) {
        List<String> unknown = value.keySet().stream()
                .filter(key -> !allowed.contains(key))
                .sorted()
                .toList();
        if (!unknown.isEmpty()) {
            throw error(path, "unknown fields: " + String.join(", ", unknown), "extra_forbidden");
        }
    }

    private Map<String, Object> stringMap(Object value, String path) {
        if (!(value instanceof Map<?, ?> input)) {
            throw error(path, "must be an object", "type");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : input.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw error(path, "object keys must be strings", "type");
            }
            result.put(key, entry.getValue());
        }
        return result;
    }

    private List<String> stringList(Object value, String path) {
        if (!(value instanceof List<?> input)) {
            throw error(path, "must be an array", "type");
        }
        List<String> result = new ArrayList<>();
        for (Object item : input) {
            if (!(item instanceof String text)) {
                throw error(path, "array values must be strings", "type");
            }
            result.add(text);
        }
        return result;
    }

    private String requiredString(Object value, String path) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw error(path, "must be a non-empty string", "type");
        }
        return text;
    }

    private int integer(Object value, String path) {
        if (!(value instanceof Integer number)) {
            throw error(path, "must be an integer", "type");
        }
        return number;
    }

    private boolean bool(Object value, String path) {
        if (!(value instanceof Boolean result)) {
            throw error(path, "must be a boolean", "type");
        }
        return result;
    }

    private WorkflowDefinitionException error(String path, String message, String type) {
        return new WorkflowDefinitionException(List.of(Map.of(
                "path", path,
                "message", message,
                "type", type)));
    }

    public record WorkflowSpec(int version, String initial, Map<String, WorkflowStage> stages) {
    }

    public record WorkflowStage(
            List<String> next,
            boolean terminal,
            WorkflowExitRequirements exitRequires) {
    }

    public record WorkflowExitRequirements(
            List<String> tools,
            List<String> humanInteractions,
            boolean stageOutput) {
    }
}
