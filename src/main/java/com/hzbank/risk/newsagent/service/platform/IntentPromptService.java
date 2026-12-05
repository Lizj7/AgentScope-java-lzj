package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.mapper.platform.PmgSkillVersionMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 意图识别 Prompt 服务。
 *
 * <p>优先从数据库 {@code pmg_skill_version} 动态读取意图识别模板；当数据库无配置或查询异常时，
 * 回退读取外部模板文件 {@code classpath:prompts/intent-recognition.md}，不在 Java 代码中硬编码业务 Prompt。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IntentPromptService {

    private static final String INTENT_SKILL_TYPE = "intentRecognition";
    private static final String FALLBACK_PROMPT_RESOURCE = "prompts/intent-recognition.md";

    private final PmgSkillVersionMapper pmgSkillVersionMapper;

    private volatile String cachedFallbackTemplate;

    /**
     * 获取意图识别 Prompt 模板（数据库优先，外部资源文件兜底）。
     */
    public String loadIntentPromptTemplate() {
        try {
            log.debug("查询数据库意图识别 Prompt 模板");
            String prompt = pmgSkillVersionMapper.findPromptMarkdownBySkillType(INTENT_SKILL_TYPE);
            if (prompt != null && !prompt.isBlank()) {
                log.info("成功从数据库加载意图识别 Prompt，长度：{} 字符", prompt.length());
                return prompt;
            }
            log.warn("数据库中意图识别 Prompt 为空，回退读取外部模板 {}", FALLBACK_PROMPT_RESOURCE);
        } catch (Exception e) {
            log.error("从数据库获取意图识别 Prompt 失败：{}，回退读取外部模板", e.getMessage());
        }
        return loadClasspathFallbackTemplate();
    }

    /** 兼容旧调用方命名，委托 {@link #loadIntentPromptTemplate()}。 */
    public String getIntentRecognitionPrompt() {
        return loadIntentPromptTemplate();
    }

    /**
     * 构建完整的意图识别 Prompt（替换上下文与用户消息占位符）。
     */
    public String buildPrompt(String contextInfo, String userMessage) {
        String template = loadIntentPromptTemplate();
        return template
                .replace("{context_info}", contextInfo == null ? "" : contextInfo)
                .replace("{user_message}", userMessage == null ? "" : userMessage);
    }

    /** 读取 classpath 外部模板文件并做轻量缓存。 */
    private String loadClasspathFallbackTemplate() {
        String cached = cachedFallbackTemplate;
        if (cached != null) {
            return cached;
        }
        ClassPathResource resource = new ClassPathResource(FALLBACK_PROMPT_RESOURCE);
        try {
            String content = resource.getContentAsString(StandardCharsets.UTF_8);
            cachedFallbackTemplate = content;
            return content;
        } catch (IOException e) {
            throw new IllegalStateException(
                    "无法加载意图识别兜底模板文件: " + FALLBACK_PROMPT_RESOURCE, e);
        }
    }
}
