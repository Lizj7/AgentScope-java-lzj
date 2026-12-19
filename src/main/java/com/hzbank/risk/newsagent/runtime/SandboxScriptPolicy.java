package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.service.sandbox.opensandbox.SandboxWorkspacePathResolver;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.state.AgentState;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.hzbank.risk.newsagent.runtime.ToolBatchSupport.argument;

/** 从 SDK 文件参数和常见 Shell 操作识别写入目标、替代校验和真实脚本调用。 */
final class SandboxScriptPolicy {
    private static final Pattern EXIT = Pattern.compile("(?m)^Exit code:\\s*(-?\\d+)\\b");
    private static final Pattern SUBSTITUTE = Pattern.compile(
            "(?i).*(?:validate|check_output|verify_output|schema_check).*\\.py");
    private static final Pattern PYTHON = Pattern.compile("python(?:[23](?:\\.\\d+)?)?");
    private static final Pattern INLINE = Pattern.compile(
            "(?i)\\bpython[\\d.]*\\s+(?:-\\w+\\s+)*(?:-c\\b|-?\\s*<<)");
    private static final Pattern SCHEMA = Pattern.compile("(?i)validate|schema");
    private static final Pattern SKILL_READ = Pattern.compile(
            "(?:open|Path)\\(\\s*['\"](?:[^'\"]*/)?skills/[^'\"]+['\"]\\s*(?:,\\s*['\"]r[b]?['\"])?\\s*\\)");
    private static final Pattern PYTHON_WRITE = Pattern.compile(
            "(?:\\bopen\\(\\s*['\"]([^'\"]+)['\"]\\s*,\\s*(?:mode\\s*=\\s*)?['\"][^'\"]*[wax+]"
                    + "|\\bPath\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)\\.(?:write_text|write_bytes|unlink|touch)\\()");
    private static final Pattern TOKEN = Pattern.compile(
            "'[^']*'|\"[^\"]*\"|\\d*>&\\d+|&&|>>|[;\\n|&>]|[^\\s'\";|&>]+");
    private static final Set<String> SEPARATORS = Set.of(";", "\n", "|", "&", "&&");
    private static final Set<String> AUXILIARY_OPTIONS = Set.of("-o", "--output", "--out", "--report",
            "--schema", "--config", "--log");
    private static final Set<String> MUTATORS = Set.of("tee", "rm", "rmdir", "mv", "chmod", "chown",
            "touch", "mkdir", "truncate", "unlink");
    private final Path root;
    private final Map<String, List<String>> bySkill = new LinkedHashMap<>();
    private final Set<String> official = new LinkedHashSet<>();

    /** 仅保存从绑定包计算的容器绝对路径，不依赖业务阶段或脚本参数。 */
    SandboxScriptPolicy(String workspaceRoot, Map<String, List<String>> scripts) {
        root = Path.of(SandboxWorkspacePathResolver.normalizeWorkspaceRoot(workspaceRoot)).normalize();
        scripts.forEach((skill, paths) -> {
            List<String> absolute = paths.stream()
                    .map(path -> root.resolve("skills").resolve(skill).resolve(path).toString()).toList();
            bySkill.put(skill, absolute);
            official.addAll(absolute);
        });
    }

    /** 同时识别平台展示名和 SDK 的名称加数据库来源标识。 */
    List<String> forSkill(String id) {
        int source = id.indexOf("_database:");
        return bySkill.getOrDefault(source < 0 ? id : id.substring(0, source), List.of());
    }

    /** 拒绝提示按绑定顺序列出本任务的正式脚本。 */
    List<String> officialScripts() {
        return List.copyOf(official);
    }

    /** 先映射旧路径，再归一化相对路径和父目录跳转。 */
    private Path resolve(Path directory, String path) {
        String mapped = SandboxWorkspacePathResolver.remapLegacyWorkspacePath(path, root.toString());
        Path file = directory.resolve(mapped).normalize();
        if (!file.startsWith(root) && file.startsWith(SandboxWorkspacePathResolver.LEGACY_WORKSPACE_ROOT)) {
            return Path.of(SandboxWorkspacePathResolver.remapLegacyWorkspacePath(file.toString(), root.toString()));
        }
        return file;
    }

    /** 门禁和文件加载使用同一规则，非法引用留给发布工具报告。 */
    String resolveWorkJsonRelative(String rawPath) {
        return StageArtifactResolver.normalizeRef(root.toString(), rawPath);
    }

    /** 写工具可能使用带父目录跳转的别名，按归一化后的实际目标使校验失效。 */
    private String writtenJson(ToolUseBlock call) {
        String raw = argument(call, "path");
        String ref = resolveWorkJsonRelative(raw);
        return ref != null ? ref : resolveWorkJsonRelative(resolve(root, raw).toString());
    }

    /** SDK 仅有这两类文件写工具。 */
    private boolean isFileWrite(ToolUseBlock call) {
        return "write_file".equals(call.getName()) || "edit_file".equals(call.getName());
    }

    /** 命令中的写入风险与执行证据分开记录，不能把参数、注释或回显当成脚本调用。 */
    record Inspection(boolean readOnlyViolation, boolean substitute, Set<String> executed,
            Map<String, Set<String>> validatedTargets) {}

    /** 对文件写入和命令执行使用相同的路径判定。 */
    Inspection inspect(ToolUseBlock call) {
        if (isFileWrite(call)) {
            Path file = resolve(root, argument(call, "path"));
            return new Inspection(file.startsWith(root.resolve("skills")), substitute(file), Set.of(), Map.of());
        }
        if (!"execute".equals(call.getName())) {
            return new Inspection(false, false, Set.of(), Map.of());
        }
        String command = argument(call, "command");
        Path directory = resolve(root, argument(call, "working_directory"));
        Map<String, Set<String>> targets = new LinkedHashMap<>();
        boolean writes = false;
        boolean alternate = false;
        boolean reliableExit = !command.contains("#") && !command.contains("<<");
        List<String> words = new ArrayList<>();
        var tokens = TOKEN.matcher(command.strip() + "\n");
        while (tokens.find()) {
            String token = tokens.group();
            if (!SEPARATORS.contains(token)) {
                words.add(unquote(token));
                continue;
            }
            // 管道、分号和非短路组合会掩盖脚本退出码，不能算作发布证据。
            if (tokens.end() < tokens.regionEnd() && !"&&".equals(token)) {
                reliableExit = false;
            }
            if (words.isEmpty()) {
                continue;
            }
            // 重定向不属于程序参数，先剥离，以免把日志文件当成 cp 的目标。
            for (int i = 0; i + 1 < words.size();) {
                if (">".equals(words.get(i)) || ">>".equals(words.get(i))) {
                    Path file = resolve(directory, words.get(i + 1));
                    writes |= file.startsWith(root.resolve("skills"));
                    alternate |= substitute(file);
                    words.subList(i, i + 2).clear();
                } else {
                    i++;
                }
            }
            if (words.isEmpty()) {
                continue;
            }
            String program = basename(words.get(0));
            boolean mutates = MUTATORS.contains(program) || ("sed".equals(program)
                    && words.stream().anyMatch(word -> word.startsWith("-i") || word.startsWith("--in-place")));
            for (int i = 1; i < words.size(); i++) {
                String previous = words.get(i - 1);
                boolean copyTarget = ("cp".equals(program) || "install".equals(program) || "ln".equals(program))
                        && (i == words.size() - 1 || "-t".equals(previous));
                if (mutates || copyTarget) {
                    Path file = resolve(directory, words.get(i));
                    writes |= file.startsWith(root.resolve("skills"));
                    alternate |= substitute(file);
                }
            }
            if ("cd".equals(program) && words.size() > 1) {
                directory = resolve(directory, words.get(1));
            }
            String script = scriptOperand(words, program);
            if (script != null) {
                Path file = resolve(directory, script);
                if (official.contains(file.toString())) {
                    // 只采信明确的工作根路径或从 skills/ 开始的调用，避免借工作目录推断脚本身份。
                    String exact = SandboxWorkspacePathResolver.remapLegacyWorkspacePath(script, root.toString());
                    if (exact.equals(file.toString()) || exact.equals(root.relativize(file).toString())) {
                        var files = targets.computeIfAbsent(file.toString(), key -> new LinkedHashSet<>());
                        collectTargets(words, words.indexOf(script) + 1, directory, files);
                    }
                } else {
                    alternate |= substitute(file);
                }
            }
            words.clear();
        }
        var python = PYTHON_WRITE.matcher(command);
        while (python.find()) {
            String target = python.group(1) == null ? python.group(2) : python.group(1);
            Path file = resolve(directory, target);
            writes |= file.startsWith(root.resolve("skills"));
            alternate |= substitute(file);
        }
        alternate |= !official.isEmpty() && targets.isEmpty() && INLINE.matcher(command).find()
                && SCHEMA.matcher(SKILL_READ.matcher(command).replaceAll("")).find();
        return reliableExit ? new Inspection(writes, alternate, targets.keySet(), targets)
                : new Inspection(writes, alternate, Set.of(), Map.of());
    }

    /** 仅取脚本操作数之后的 JSON 路径，兼容位置参数、独立选项值和 --input= 等写法。 */
    private void collectTargets(List<String> words, int start, Path directory, Set<String> files) {
        for (int i = start; i < words.size(); i++) {
            String raw = words.get(i);
            // 输出文件、配置和模式文件即便也是 JSON，也不能充当已校验的输入。
            int equals = raw.indexOf('=');
            String option = equals < 0 ? raw : raw.substring(0, equals);
            if (AUXILIARY_OPTIONS.contains(option)) {
                if (equals < 0 || equals == raw.length() - 1) {
                    i++;
                }
                continue;
            }
            if (raw.startsWith("-") && equals >= 0) {
                raw = raw.substring(equals + 1);
            }
            if (!raw.endsWith(".json") || raw.contains("\0") || raw.contains("..")) {
                continue;
            }
            String ref = resolveWorkJsonRelative(directory.equals(root) ? raw : resolve(directory, raw).toString());
            if (ref != null) {
                files.add(ref);
            }
        }
    }

    /** 仅识别直接执行或作为 Python 脚本操作数的路径，排除内联代码和模块参数。 */
    private String scriptOperand(List<String> words, String program) {
        if (!PYTHON.matcher(program).matches()) {
            return program.matches("(?i).*\\.py") ? words.get(0) : null;
        }
        for (int i = 1; i < words.size(); i++) {
            String arg = words.get(i);
            if (arg.startsWith("-c") || arg.startsWith("-m") || arg.startsWith("<<") || "-".equals(arg)) {
                return null;
            }
            if (!arg.startsWith("-")) {
                return arg;
            }
        }
        return null;
    }

    /** 自动关联须对各脚本所有仍有效的历史目标求交集，不能只看最后一次执行。 */
    static Optional<String> findUniqueValidatedWorkJson(String workspaceRoot, Map<String, List<String>> scripts,
            AgentState state, int stageBoundary) {
        var policy = new SandboxScriptPolicy(workspaceRoot, scripts);
        return policy.evidence(state, stageBoundary, List.of(), "").uniqueTarget();
    }

    /** 只使用本阶段配对成功的历史，并保守处理尚未返回的同批写入和技能加载。 */
    ValidationEvidence evidence(AgentState state, int boundary, List<ToolUseBlock> batch, String stage) {
        var evidence = new ValidationEvidence();
        for (var success : ToolBatchSupport.successes(state, boundary)) {
            var call = success.call();
            if ("execute".equals(call.getName()) && exitedNormally(success.result())) {
                inspect(call).validatedTargets().forEach((script, targets) ->
                        evidence.passed(script, targets, success.index()));
            } else if (!isFileWrite(call) || !output(success.result()).startsWith("Error:")) {
                recordRequirementOrWrite(evidence, call, success.index());
            }
        }
        for (var call : batch) {
            if ("UpdateStage".equals(call.getName()) && !stage.equals(argument(call, "stage_code"))) {
                break;
            }
            recordRequirementOrWrite(evidence, call, Integer.MAX_VALUE);
        }
        evidence.filterExpired();
        return evidence;
    }

    /** 未返回的写入按最晚索引计入，禁止同批修改后沿用旧证据。 */
    private void recordRequirementOrWrite(ValidationEvidence evidence, ToolUseBlock call, int index) {
        if (LoadPinnedSkillTool.TOOL_NAME.equals(call.getName())) {
            evidence.required.addAll(forSkill(argument(call, "skillId")));
        } else if (isFileWrite(call)) {
            String ref = writtenJson(call);
            if (ref != null) {
                evidence.lastWriteByFile.put(ref, index);
                evidence.lastWrite = index;
            }
        }
    }

    /** 每次从 SDK 历史重建，避免检查点恢复或阶段切换时复用进程内缓存。 */
    static final class ValidationEvidence {
        private final Set<String> required = new LinkedHashSet<>();
        private final Map<String, Integer> lastWriteByFile = new HashMap<>();
        private final Map<String, Integer> untargeted = new HashMap<>();
        private final Map<String, Map<String, Integer>> byTarget = new HashMap<>();
        private final Map<String, Set<String>> latestTargets = new HashMap<>();
        private int lastWrite = -1;

        /** 单独保存无法确定目标的执行，已知目标则按脚本、文件记录最后成功索引。 */
        private void passed(String script, Set<String> targets, int index) {
            if (targets.isEmpty()) {
                untargeted.put(script, index);
            } else {
                var files = byTarget.computeIfAbsent(script, key -> new HashMap<>());
                targets.forEach(ref -> files.put(ref, index));
            }
        }

        /** 先按文件失效，再找最近仍有效的一次执行。没有目标的命令沿用整体写入边界。 */
        private void filterExpired() {
            for (String script : required) {
                var files = byTarget.computeIfAbsent(script, key -> new HashMap<>());
                files.entrySet().removeIf(e -> e.getValue() <= lastWriteByFile.getOrDefault(e.getKey(), -1));
                int latest = files.values().stream().mapToInt(Integer::intValue).max().orElse(-1);
                int unknown = untargeted.getOrDefault(script, -1);
                if (unknown > lastWrite && unknown > latest) {
                    latestTargets.put(script, Set.of());
                } else if (latest >= 0) {
                    latestTargets.put(script, files.entrySet().stream().filter(e -> e.getValue() == latest)
                            .map(Map.Entry::getKey).collect(Collectors.toSet()));
                }
            }
        }

        /** 未通过校验，或通过后证据均已过期的脚本必须补跑。 */
        List<String> missingScripts() {
            return required.stream().filter(script -> !latestTargets.containsKey(script)).toList();
        }

        /** 只有所有必需脚本均能识别目标时才进行显式文件一致性检查。 */
        List<String> mismatchedScripts(String ref) {
            if (ref == null || required.stream().anyMatch(s -> latestTargets.getOrDefault(s, Set.of()).isEmpty())) {
                return List.of();
            }
            return required.stream().filter(s -> !latestTargets.get(s).contains(ref)).toList();
        }

        /** 所有必需脚本仍有效的校验目标取交集，不能只看各自最后一次调用。 */
        private Optional<String> uniqueTarget() {
            if (required.isEmpty()) {
                return Optional.empty();
            }
            Set<String> common = new LinkedHashSet<>(byTarget.get(required.iterator().next()).keySet());
            for (String script : required) {
                common.retainAll(byTarget.get(script).keySet());
            }
            return common.size() == 1 ? common.stream().findFirst() : Optional.empty();
        }
    }

    /** SDK 将退出码置于输出前部，只采信首个退出码，不能用脚本打印的第二个退出码覆盖失败。 */
    private boolean exitedNormally(ToolResultBlock result) {
        String text = output(result);
        var exit = EXIT.matcher(text);
        return !text.startsWith("Error:") && exit.find() && "0".equals(exit.group(1));
    }

    /** 合并并解包 SDK 文本回执，识别以成功状态携带的工具错误。 */
    private String output(ToolResultBlock result) {
        return ToolBatchSupport.decodeToolOutput(result).stripLeading();
    }

    /** 无正式脚本时不限制用户的自编校验。 */
    private boolean substitute(Path path) {
        return !official.isEmpty() && !official.contains(path.toString())
                && SUBSTITUTE.matcher(basename(path.toString())).matches();
    }

    /** 只按最后一段匹配程序或文件名。 */
    private static String basename(String value) {
        return value.substring(value.lastIndexOf('/') + 1);
    }

    /** 去除单个路径外层的 Shell 引号。 */
    private static String unquote(String token) {
        return token.startsWith("'") || token.startsWith("\"") ? token.substring(1, token.length() - 1) : token;
    }
}
