package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillVersionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 主智能体系统提示词动态加载服务。
 *
 * <p>优先从数据库 {@code pmg_skill}/{@code pmg_skill_version} 按名称（默认 {@code supervisor-system-prompt}）
 * 动态读取最新已发布版本的 Markdown 正文（自动剥离 SKILL 工作台生成的 YAML frontmatter），
 * 实现“在前端 SKILL 工作台修改发布即实时生效，无需改代码重启”；当数据库无配置或查询异常时，
 * 安全回退至外部兜底模板 {@code classpath:prompts/supervisor-system-prompt.md}。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SupervisorPromptService {

    private static final String DEFAULT_SKILL_NAME = "supervisor-system-prompt";
    private static final String FALLBACK_PROMPT_RESOURCE = "prompts/supervisor-system-prompt.md";

    private final SupervisorProperties properties;
    private final PmgSkillVersionMapper pmgSkillVersionMapper;

    private volatile String cachedFallbackTemplate;

    /** 加载主智能体基础系统提示词（数据库最新已发布版本优先，classpath 模板兜底）。 */
    public String loadBaseSystemPrompt() {
        String skillName = resolveSkillName();
        try {
            String rawMarkdown = pmgSkillVersionMapper.findLatestPublishedMarkdownBySkillName(skillName);
            String stripped = stripYamlFrontmatter(rawMarkdown);
            if (!stripped.isBlank()) {
                log.debug("已从数据库加载主智能体系统提示词 skill={} len={}", skillName, stripped.length());
                return stripped;
            }
            log.warn(
                    "数据库中未找到已发布的主智能体提示词 SKILL（name={}），回退读取兜底模板 {}",
                    skillName,
                    FALLBACK_PROMPT_RESOURCE);
        } catch (Exception e) {
            log.warn(
                    "从数据库读取主智能体系统提示词失败（name={}，err={}），回退读取兜底模板",
                    skillName,
                    e.getMessage());
        }
        return loadClasspathFallbackTemplate();
    }

    /** 剥离 SKILL 文档顶部的 YAML frontmatter（{@code --- ... ---}），仅保留提示词正文。 */
    static String stripYamlFrontmatter(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String normalized = raw.replace("\r\n", "\n").trim();
        if (!normalized.startsWith("---\n") && !"---".equals(normalized)) {
            return normalized;
        }
        int endIdx = normalized.indexOf("\n---", 3);
        if (endIdx < 0) {
            return normalized;
        }
        int afterMarker = endIdx + 4;
        if (afterMarker < normalized.length() && normalized.charAt(afterMarker) == '\n') {
            afterMarker++;
        }
        return normalized.substring(afterMarker).trim();
    }

    private String resolveSkillName() {
        String configured = properties.getSystemPromptSkillName();
        return configured == null || configured.isBlank() ? DEFAULT_SKILL_NAME : configured.trim();
    }

    private String loadClasspathFallbackTemplate() {
        String cached = cachedFallbackTemplate;
        if (cached != null) {
            return cached;
        }
        ClassPathResource resource = new ClassPathResource(FALLBACK_PROMPT_RESOURCE);
        try {
            String content = stripYamlFrontmatter(resource.getContentAsString(StandardCharsets.UTF_8));
            cachedFallbackTemplate = content;
            return content;
        } catch (IOException e) {
            throw new IllegalStateException(
                    "无法加载主智能体系统提示词兜底模板: " + FALLBACK_PROMPT_RESOURCE, e);
        }
    }
}
