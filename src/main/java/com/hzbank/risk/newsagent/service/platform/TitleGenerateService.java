package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.service.chat.ChatModel;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 标题生成服务：调用基础大模型对长文本做摘要提炼，输出一个不超过 30 字的标题。
 *
 * <p>设计要点（与 {@code IntentRecognitionUtils} 的 LLM 调用范式保持一致）：
 * <ul>
 *   <li>送模前对原文做长度上限截断，避免超出模型上下文；</li>
 *   <li>LLM 失败时降级为规则兜底生成的简易标题，保证接口始终有可用结果；</li>
 *   <li>对返回结果做清洗（去 markdown/引号）、按字符数强制截断到 30 字。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TitleGenerateService {

    /** 标题总长度上限，单位：字符。 */
    private static final int MAX_TITLE_LENGTH = 30;

    /** 文件名/工作区展示短标题长度上限，单位：字符。 */
    private static final int MAX_FILE_TITLE_LENGTH = 16;

    /** 送模前原文最大保留字符数，超长部分丢弃，避免 token 溢出。 */
    private static final int MAX_INPUT_CHARACTERS = 8000;

    /** 判断文本是否包含标点/换行/空白（命中时即使较短也走 LLM 提炼为紧凑名词短语）。 */
    private static final java.util.regex.Pattern SENTENCE_NOISE_PATTERN =
            java.util.regex.Pattern.compile("[？?！!，,。；;：:\\s\\r\\n]+");

    /** 清洗文件名中的非法字符与冗余标点，仅保留中英文、数字、下划线与短横线。 */
    private static final java.util.regex.Pattern INVALID_FILENAME_CHARS =
            java.util.regex.Pattern.compile("[^\\u4e00-\\u9fa5A-Za-z0-9_-]+");

    private final ChatModel chatModel;
    private final PlatformProperties platformProperties;

    /**
     * 根据长文本生成标题。
     *
     * @param text 待分析的长文本
     * @return 不超过 30 字的标题
     */
    public String generateTitle(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }

        String trimmed = text.trim();

        // 短文本无需调用模型：直接返回（长度已在 30 字内）
        if (trimmed.length() <= MAX_TITLE_LENGTH) {
            return trimTrailingPunctuation(trimmed);
        }

        String input = truncate(trimmed, MAX_INPUT_CHARACTERS);
        String modelName = platformProperties.getLlmModel();

        try {
            String prompt = buildPrompt(input);
            Msg userMsg = Msg.builder()
                    .role(MsgRole.USER)
                    .textContent(prompt)
                    .build();

            String llmResponse = chatModel.generate(modelName, List.of(userMsg));
            log.debug("标题生成 LLM 原始响应：{}", llmResponse);

            String title = cleanAndNormalize(llmResponse);
            if (!title.isBlank()) {
                return title;
            }
            // 模型返回为空，走兜底
            log.warn("标题生成 LLM 返回为空，降级为规则兜底，model={}", modelName);
            return fallbackTitle(input);
        } catch (Exception e) {
            // LLM 异常（超时/解析等）一律降级为规则兜底，保证可用性
            log.error("标题生成 LLM 调用失败，降级为规则兜底：{}", e.getMessage());
            return fallbackTitle(input);
        }
    }

    /**
     * 构建提示词：要求模型直接产出最终标题。
     */
    private String buildPrompt(String text) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个专业的标题生成助手。请阅读下面的长文本，提炼其核心主题。\n");
        sb.append("要求：\n");
        sb.append("1. 只输出一个标题，不要任何解释、多余标点或引号，不要换行。\n");
        sb.append("2. 标题不超过 ").append(MAX_TITLE_LENGTH).append(" 个字\n");
        sb.append("3. 直接输出最终标题，例如：某银行系统宕机问题\n\n");
        sb.append("待分析文本：\n\"\"\"\n");
        sb.append(text);
        sb.append("\n\"\"\"");
        return sb.toString();
    }

    /**
     * 将长查询或图像识别文本压缩为适合 NAS 文件名与工作区展示的紧凑短标题（≤ 16 字，无非法字符）。
     *
     * <p>规则：
     * <ol>
     *   <li>若原文已为简洁短语（≤ 16 字且不含问号/逗号/换行等句子噪音），清洗后直接返回；</li>
     *   <li>否则调用 LLM 提炼 6~16 字核心主题短语，失败时降级规则截断；</li>
     *   <li>统一移除 Windows/Linux 文件名非法字符及中英文标点，避免出现超长或带问号的文件名。</li>
     * </ol>
     */
    public String generateCompactFileName(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.length() <= MAX_FILE_TITLE_LENGTH && !SENTENCE_NOISE_PATTERN.matcher(trimmed).find()) {
            String clean = sanitizeForFileName(trimmed, MAX_FILE_TITLE_LENGTH);
            if (!clean.isBlank()) {
                return clean;
            }
        }

        String input = truncate(trimmed, MAX_INPUT_CHARACTERS);
        String modelName = platformProperties.getLlmModel();
        try {
            String prompt = buildCompactFileNamePrompt(input);
            Msg userMsg = Msg.builder()
                    .role(MsgRole.USER)
                    .textContent(prompt)
                    .build();
            String llmResponse = chatModel.generate(modelName, List.of(userMsg));
            String normalized = cleanAndNormalize(llmResponse, MAX_FILE_TITLE_LENGTH);
            String clean = sanitizeForFileName(normalized, MAX_FILE_TITLE_LENGTH);
            if (!clean.isBlank()) {
                return clean;
            }
            log.warn("紧凑文件名生成 LLM 返回为空，降级规则截断，model={}", modelName);
        } catch (Exception e) {
            log.warn("紧凑文件名生成 LLM 调用失败，降级规则截断：{}", e.getMessage());
        }
        return sanitizeForFileName(fallbackTitle(input, MAX_FILE_TITLE_LENGTH), MAX_FILE_TITLE_LENGTH);
    }

    /** 构建紧凑文件名专用提示词：输出 6~16 字名词短语，禁止标点与空格。 */
    private String buildCompactFileNamePrompt(String text) {
        return "请将下面内容浓缩为一个用于归档文件名的中文核心主题短语。\n"
                + "严格要求：\n"
                + "1. 长度控制在 6~" + MAX_FILE_TITLE_LENGTH + " 个字，越精炼越好；\n"
                + "2. 只输出纯名词短语，禁止包含任何标点符号、问号、引号、空格或换行；\n"
                + "3. 禁止包含“请分析”“怎么样”“是什么”等提问语气词；\n"
                + "4. 示例：恒大清盘及楼市传导排查。\n\n"
                + "待浓缩内容：\n\"\"\"\n"
                + text
                + "\n\"\"\"";
    }

    /** 清洗文件名非法字符与标点并按上限截断。 */
    public String sanitizeForFileName(String raw, int maxChars) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String sanitized = INVALID_FILENAME_CHARS.matcher(raw.trim()).replaceAll("_");
        sanitized = sanitized.replaceAll("_+", "_").replaceAll("^_+|_+$", "");
        return truncate(sanitized, maxChars);
    }

    /**
     * 清洗并规范化 LLM 输出：去 markdown 代码块、首尾引号/句号，并按字符数截断到上限。
     */
    private String cleanAndNormalize(String response) {
        return cleanAndNormalize(response, MAX_TITLE_LENGTH);
    }

    /** 按指定长度上限清洗并规范化 LLM 输出。 */
    private String cleanAndNormalize(String response, int maxChars) {
        if (response == null) {
            return "";
        }

        String cleaned = response.trim();

        // 去除可能的 ``` 代码块包裹
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            if (firstNewline >= 0) {
                cleaned = cleaned.substring(firstNewline + 1);
            }
            if (cleaned.endsWith("```")) {
                cleaned = cleaned.substring(0, cleaned.length() - 3);
            }
            cleaned = cleaned.trim();
        }

        // 仅取第一行，避免模型多输出一行说明
        int newlineIndex = cleaned.indexOf('\n');
        if (newlineIndex >= 0) {
            cleaned = cleaned.substring(0, newlineIndex);
        }

        // 去除首尾常见引号与句号
        cleaned = stripSurrounding(cleaned);

        if (cleaned.isBlank()) {
            return "";
        }

        // 强制截断到总长度上限
        return truncate(cleaned, maxChars);
    }

    /**
     * 规则兜底：从原文开头提取一段简短描述作为标题。
     */
    private String fallbackTitle(String text) {
        return fallbackTitle(text, MAX_TITLE_LENGTH);
    }

    /** 按指定长度上限生成兜底短标题。 */
    private String fallbackTitle(String text, int maxChars) {
        String body = text.replaceAll("\\s+", " ");
        if (body.length() > maxChars) {
            body = body.substring(0, maxChars);
        }
        body = trimTrailingPunctuation(body);

        return body;
    }

    /** 按字符数截断字符串。 */
    private String truncate(String value, int maxChars) {
        if (value == null) {
            return "";
        }
        return value.length() > maxChars ? value.substring(0, maxChars) : value;
    }

    /** 去除字符串两端的成对引号（中英文）。 */
    private String stripSurrounding(String value) {
        String s = value;
        while (s.length() >= 2) {
            char head = s.charAt(0);
            char tail = s.charAt(s.length() - 1);
            boolean matchedPair = (head == '"' && tail == '"')
                    || (head == '“' && tail == '”')
                    || (head == '\'' && tail == '\'')
                    || (head == '‘' && tail == '’');
            if (matchedPair) {
                s = s.substring(1, s.length() - 1);
            } else {
                break;
            }
        }
        return s.trim();
    }

    /** 去除字符串末尾的标点符号（中英文）。 */
    private String trimTrailingPunctuation(String value) {
        String s = value;
        while (!s.isEmpty()) {
            char c = s.charAt(s.length() - 1);
            if (c == '。' || c == '.' || c == ',' || c == '，' || c == '！' || c == '!'
                    || c == '？' || c == '?' || c == '；' || c == ';' || c == '：' || c == ':'
                    || Character.isWhitespace(c)) {
                s = s.substring(0, s.length() - 1);
            } else {
                break;
            }
        }
        return s;
    }
}
