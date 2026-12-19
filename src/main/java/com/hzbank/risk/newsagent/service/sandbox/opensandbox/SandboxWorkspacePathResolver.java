package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 统一容器工作根、挂载点和旧版 SKILL 的路径展示，不改写发布快照。 */
public final class SandboxWorkspacePathResolver {
    public static final String LEGACY_WORKSPACE_ROOT = "/workspace";
    private static final String TOKEN = "/workspace(?![A-Za-z0-9._-])";
    private static final Pattern MARKDOWN = Pattern.compile("(?<![A-Za-z0-9._/-])" + TOKEN);
    private static final Pattern COMMAND = Pattern.compile("(?<![^\\s'\"=:(;|&])" + TOKEN);

    /** 仅提供无状态的路径处理方法。 */
    private SandboxWorkspacePathResolver() {}

    /** 校验容器绝对路径并消除尾部分隔符。 */
    public static String normalizeWorkspaceRoot(String configuredRoot) {
        if (configuredRoot == null || configuredRoot.isBlank()) {
            return "/home/app/nas-data/workspace";
        }
        String root = configuredRoot.strip();
        if (!root.startsWith("/") || root.contains("..") || root.contains("\0")) {
            throw new IllegalArgumentException("沙箱工作根必须是无路径穿越和空字节的绝对路径");
        }
        int end = root.length();
        while (end > 1 && root.charAt(end - 1) == '/') {
            end--;
        }
        return root.substring(0, end);
    }

    /** 优先校验显式任务卷，其次校验唯一可写卷，避免把辅助卷误判为工作区。 */
    public static void validateTaskMountAlignment(String workspaceRoot, List<VolumeMount> resolvedVolumes) {
        if (resolvedVolumes == null || resolvedVolumes.isEmpty()) {
            return;
        }
        VolumeMount task = null;
        int writable = 0;
        for (VolumeMount volume : resolvedVolumes) {
            if (volume == null) {
                continue;
            }
            if ("task-workspace".equalsIgnoreCase(volume.getName())) {
                task = volume;
                writable = 1;
                break;
            }
            if (!volume.isReadOnly() && volume.getMountPath() != null && !volume.getMountPath().isBlank()) {
                task = volume;
                writable++;
            }
        }
        if (writable == 1) {
            String root = normalizeWorkspaceRoot(workspaceRoot);
            String mount = task.getMountPath();
            if (mount == null || mount.isBlank() || !root.equals(normalizeWorkspaceRoot(mount))) {
                throw new IllegalStateException("沙箱工作目录与任务卷挂载点不一致，workspaceRoot="
                        + root + "，mountPath=" + mount);
            }
        }
    }

    /** 仅渲染正文中具有独立路径边界的旧工作根。 */
    public static String renderSkillMarkdown(String markdown, String effectiveWorkspaceRoot) {
        return replaceTokens(markdown, effectiveWorkspaceRoot, MARKDOWN);
    }

    /** 文件传输仅处理从旧工作根开始的绝对路径。 */
    public static String remapLegacyWorkspacePath(String path, String effectiveWorkspaceRoot) {
        if (path == null) {
            return null;
        }
        String root = normalizeWorkspaceRoot(effectiveWorkspaceRoot);
        if (LEGACY_WORKSPACE_ROOT.equals(root)) {
            return path;
        }
        if (LEGACY_WORKSPACE_ROOT.equals(path)) {
            return root;
        }
        return path.startsWith(LEGACY_WORKSPACE_ROOT + "/")
                ? ("/".equals(root) ? "" : root) + path.substring(LEGACY_WORKSPACE_ROOT.length()) : path;
    }

    /** 在命令的安全分隔符后重写旧根路径，保留其他路径中的同名目录。 */
    public static String remapLegacyWorkspaceInCommand(String command, String effectiveWorkspaceRoot) {
        return replaceTokens(command, effectiveWorkspaceRoot, COMMAND);
    }

    /** 单次匹配避免替换结果被再次展开，特殊字符按字面量处理。 */
    private static String replaceTokens(String value, String configuredRoot, Pattern pattern) {
        if (value == null) {
            return null;
        }
        String root = normalizeWorkspaceRoot(configuredRoot);
        if (LEGACY_WORKSPACE_ROOT.equals(root)) {
            return value;
        }
        return pattern.matcher(value).replaceAll(match -> "/".equals(root) && value.startsWith("/", match.end())
                ? "" : Matcher.quoteReplacement(root));
    }
}
