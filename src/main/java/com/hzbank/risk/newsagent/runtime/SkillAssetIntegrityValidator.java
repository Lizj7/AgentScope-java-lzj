package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillAsset;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.SandboxWorkspacePathResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 从绑定快照解析静态资源引用，核对包内容和任务目录，并生成容器探针清单。 */
public final class SkillAssetIntegrityValidator {
    private static final String ASSET = "((?:scripts|references|assets)/[A-Za-z0-9._/*{}<>-]+)";
    private static final Pattern LOCAL = Pattern.compile("(?:^|[\\s(`\"'\\[])" + ASSET);
    private static final Pattern CHECK_NAME = Pattern.compile("(?i).*(?:check|verify|lint|schema).*");

    /** 无状态工具类。 */
    private SkillAssetIntegrityValidator() {}

    /** 一条引用由目标包名和包内相对路径唯一标识。 */
    private record Reference(String skill, String path) {}

    /** 汇总全部错误后一次性阻断启动。 */
    public static void validateOrThrow(List<SkillPackage> skills, Path materializedSkillsDir,
            String effectiveWorkspaceRoot) {
        List<String> errors = validate(skills, materializedSkillsDir, effectiveWorkspaceRoot);
        if (!errors.isEmpty()) {
            throw new IllegalStateException("SKILL 资产完整性检查失败：\n" + String.join("\n", errors));
        }
    }

    /** 返回所有引用缺项；未提供宿主机目录时仅检查绑定快照。 */
    public static List<String> validate(List<SkillPackage> skills, Path materializedSkillsDir,
            String effectiveWorkspaceRoot) {
        String root = SandboxWorkspacePathResolver.normalizeWorkspaceRoot(effectiveWorkspaceRoot);
        Pattern absolute = Pattern.compile("(?:/workspace|" + Pattern.quote("/".equals(root) ? "" : root)
                + ")/skills/([A-Za-z0-9][A-Za-z0-9._-]{0,127})/" + ASSET);
        Map<String, Map<String, SkillAsset>> packages = new LinkedHashMap<>();
        for (SkillPackage skill : skills) {
            Map<String, SkillAsset> assets = new LinkedHashMap<>();
            skill.assets().forEach(asset -> assets.put(asset.relativePath(), asset));
            packages.put(skill.name(), assets);
        }
        Set<Reference> references = new LinkedHashSet<>();
        for (SkillPackage skill : skills) {
            collectReferences(skill, absolute, packages, references);
        }
        List<String> errors = new ArrayList<>();
        for (Reference ref : references) {
            Map<String, SkillAsset> assets = packages.get(ref.skill());
            String label = ref.skill() + " -> " + ref.path() + "：";
            if (assets == null) {
                errors.add(label + "当前任务未绑定此 SKILL");
            } else if (!assets.containsKey(ref.path())) {
                errors.add(label + "绑定包缺少资产");
            } else if (assets.get(ref.path()).bytes().length == 0) {
                errors.add(label + "绑定包资产为空");
            } else if (materializedSkillsDir != null && !hasFile(materializedSkillsDir, ref)) {
                errors.add(label + "宿主机文件缺失、非普通文件、不可读或为空");
            }
        }
        return List.copyOf(errors);
    }

    /** 绝对路径直接指定目标。总控在介绍子包时也会用相对路径简写同一份资源。 */
    private static void collectReferences(SkillPackage skill, Pattern absolute,
            Map<String, Map<String, SkillAsset>> packages, Set<Reference> references) {
        String markdown = skill.markdown() == null ? "" : skill.markdown();
        Set<Reference> explicit = new LinkedHashSet<>();
        var matcher = absolute.matcher(markdown);
        while (matcher.find()) {
            String path = concretePath(matcher.group(2));
            if (path != null) {
                explicit.add(new Reference(matcher.group(1), path));
            }
        }
        references.addAll(explicit);
        for (String line : markdown.lines().toList()) {
            var local = LOCAL.matcher(line);
            while (local.find()) {
                String path = concretePath(local.group(1));
                if (path == null) {
                    continue;
                }
                if (SkillTypes.ORCHESTRATOR.equals(skill.role()) && !packages.get(skill.name()).containsKey(path)) {
                    // 只依据同一行点名的子包或正文已有的完整路径消歧，不能靠其他包恰有同名文件放行。
                    List<String> targets = packages.keySet().stream().filter(name -> !name.equals(skill.name())
                            && line.contains("`" + name + "`")).toList();
                    if (!targets.isEmpty()) {
                        targets.forEach(name -> references.add(new Reference(name, path)));
                        continue;
                    }
                    if (explicit.stream().anyMatch(ref -> ref.path().equals(path))) {
                        continue;
                    }
                }
                references.add(new Reference(skill.name(), path));
            }
        }
    }

    /** 正则已排除其他标点，需在剥离句号前识别省略号。 */
    private static String concretePath(String raw) {
        if (raw.contains("...") || raw.contains("0x-") || raw.matches(".*[*{}<>].*")) {
            return null;
        }
        String path = raw.replaceFirst("\\.+$", "");
        return path.endsWith("/") ? null : path;
    }

    /** 检查真实路径仍在对应包内，拒绝越界和符号链接文件。 */
    private static boolean hasFile(Path directory, Reference ref) {
        try {
            Path root = directory.toRealPath();
            Path skill = root.resolve(ref.skill()).normalize();
            Path file = skill.resolve(ref.path()).normalize();
            return skill.startsWith(root) && file.startsWith(skill)
                    && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                    && file.toRealPath().startsWith(skill) && Files.isReadable(file) && Files.size(file) > 0;
        } catch (IOException | SecurityException exception) {
            return false;
        }
    }

    /** 清单首项为快照标识，随后按绑定顺序列出全部脚本。 */
    public static List<String> collectContainerProbeFiles(List<SkillPackage> skills) {
        List<String> files = new ArrayList<>();
        files.add("skills/.snapshot.json");
        files.addAll(collectScriptFiles(skills));
        return List.copyOf(files);
    }

    /** 容器探针和模型清单共享路径来源，避免展示快照元数据。 */
    static List<String> collectScriptFiles(List<SkillPackage> skills) {
        Set<String> files = new LinkedHashSet<>();
        for (SkillPackage skill : skills) {
            for (SkillAsset asset : skill.assets()) {
                if (asset.relativePath().startsWith("scripts/")) {
                    files.add("skills/" + skill.name() + "/" + asset.relativePath());
                }
            }
        }
        return List.copyOf(files);
    }

    /** 仅收录正式 Python 校验器，其他命名的检查脚本还须被本包正文明确引用。 */
    public static Map<String, List<String>> collectOfficialValidationScripts(List<SkillPackage> skills) {
        Map<String, List<String>> scripts = new LinkedHashMap<>();
        for (SkillPackage skill : skills) {
            List<String> paths = skill.assets().stream().map(SkillAsset::relativePath)
                    .filter(path -> isValidator(path, skill.markdown())).distinct().toList();
            if (!paths.isEmpty()) {
                scripts.put(skill.name(), paths);
            }
        }
        return Collections.unmodifiableMap(scripts);
    }

    /** 按文件名判断校验用途，避免将目录名或普通处理脚本当成校验器。 */
    private static boolean isValidator(String path, String markdown) {
        String filename = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        return path.startsWith("scripts/") && filename.endsWith(".py")
                && (filename.contains("validate") || (CHECK_NAME.matcher(filename).matches()
                && markdown != null && Pattern.compile("(?<![\\w.-])" + Pattern.quote(path) + "(?![\\w.-])")
                .matcher(markdown).find()));
    }
}
