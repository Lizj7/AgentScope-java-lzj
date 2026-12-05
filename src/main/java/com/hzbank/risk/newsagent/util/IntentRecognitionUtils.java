package com.hzbank.risk.newsagent.util;

import com.hzbank.risk.newsagent.config.IntentRecognitionProperties;
import com.hzbank.risk.newsagent.service.chat.ChatModel;
import com.hzbank.risk.newsagent.service.platform.ConversationContext;
import com.hzbank.risk.newsagent.service.platform.IntentPromptService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 意图识别通用工具类
 * 提供统一的意图识别能力，支持 LLM + 规则混合识别策略
 */
@Slf4j
public class IntentRecognitionUtils {
    
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    
    // 私有的工具类不应该被实例化
    private IntentRecognitionUtils() {}
    
    /**
     * 意图类型枚举
     */
    public enum IntentType {
        /** 舆情分析请求 */
        RISK_ANALYSIS,
        /** 联网问题分析 */
        // EVENT_ANALYSIS,
        /** 普通对话 */
        GENERAL_CHAT,
        /** 跟进查询（询问进度/结果） */
        FOLLOWUP_QUERY
    }
    
    /**
     * 意图识别结果
     */
    public record IntentResult(
            IntentType intent,
            double confidence,
            String reason
    ) {}
    
    /**
     * 执行意图识别（100% AI 识别）
     * 
     * @param chatModel ChatModel 实例（由调用方传入）
     * @param modelName 使用的模型名称（通常与对话模型一致）
     * @param properties 配置属性（包含阈值配置）
     * @param message 用户消息内容
     * @param context 会话上下文（可为 null）
     * @param promptService 意图识别 Prompt 服务（从数据库获取 Prompt）
     * @return 意图识别结果
     */
    public static IntentResult recognize(
            ChatModel chatModel,
            String modelName,
            IntentRecognitionProperties properties,
            String message,
            ConversationContext context,
            IntentPromptService promptService) {
        
        // 空消息处理
        if (message == null || message.trim().isEmpty()) {
            return new IntentResult(IntentType.GENERAL_CHAT, 0.5, "消息为空");
        }
        
        // 100% 依赖 AI 语义识别
        return recognizeWithLLM(chatModel, modelName, properties, message.trim(), context, promptService);
    }
    
    /**
     * 使用 LLM 进行语义识别（100% AI 识别）
     */
    private static IntentResult recognizeWithLLM(
            ChatModel chatModel,
            String modelName,
            IntentRecognitionProperties properties,
            String message,
            ConversationContext context,
            IntentPromptService promptService) {
        
        try {
            // 构建 Prompt
            String prompt = buildPrompt(message, context, promptService);
            
            // 调用 LLM
            Msg userMsg = Msg.builder()
                    .role(MsgRole.USER)
                    .textContent(prompt)
                    .build();
            
            String llmResponse = chatModel.generate(
                    modelName,
                    List.of(userMsg)
            );
            
            log.debug("LLM 原始响应：{}", llmResponse);
            
            // 解析 LLM 响应
            return parseResponse(llmResponse, message, properties);
            
        } catch (Exception e) {
            log.error("LLM 意图识别失败：{}", e.getMessage());
            // LLM 失败时返回 GENERAL_CHAT，不再降级到关键词匹配
            return new IntentResult(IntentType.GENERAL_CHAT, 0.5, "LLM 异常：" + e.getMessage());
        }
    }
    
    /**
     * 构建 LLM Prompt（从数据库获取模板）
     */
    private static String buildPrompt(String message, ConversationContext context, IntentPromptService promptService) {
        
        try {
            // 构建上下文信息
            String contextInfo = buildContextInfo(context);
            
            // 从数据库获取 Prompt 模板并替换变量
            return promptService.buildPrompt(contextInfo, message);
                
        } catch (Exception e) {
            log.error("构建 Prompt 失败：{}", e.getMessage());
            // 降级到简单 Prompt
            return buildSimplePrompt(message, context);
        }
    }
    
    /**
     * 构建简单的 Prompt（降级版本）
     */
    private static String buildSimplePrompt(String message, ConversationContext context) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("请判断以下消息的意图类型（RISK_ANALYSIS/EVENT_ANALYSIS/FOLLOWUP_QUERY/GENERAL_CHAT）：\n");
        prompt.append("消息：").append(message).append("\n");
        if (context != null && context.hasFollowupableTask()) {
            prompt.append("上下文：有活动任务\n");
        }
        prompt.append("返回 JSON 格式：{\"intent\": \"类型\", \"confidence\": 0.9, \"reason\": \"原因\"}");
        return prompt.toString();
    }
    
    /**
     * 构建上下文信息字符串
     */
    private static String buildContextInfo(ConversationContext context) {
        if (context == null || !context.hasFollowupableTask()) {
            return "- 无活动任务\n- **重要**: 没有已存在任务时，用户的询问应识别为 GENERAL_CHAT 或 RISK_ANALYSIS";
        }
        
        StringBuilder info = new StringBuilder();
        info.append("- 有").append(
            context.hasActiveTask() ? "**正在进行**" : "**已完成**"
        ).append("的舆情分析任务\n");
        
        if (context.getLastTaskStatus() != null) {
            info.append("- 任务状态：").append(context.getLastTaskStatus()).append("\n");
        }
        
        info.append("- **重要**: 用户询问\"报告呢\"、\"结果呢\"、\"分析结果我看一下\"等简短问题时，应识别为 FOLLOWUP_QUERY\n");
        info.append("- **重要**: 如果用户再次发起类似的舆情分析请求，先判断是否要查看已有报告还是重新分析");
        
        return info.toString();
    }
    
    /**
     * 解析 LLM 响应
     */
    private static IntentResult parseResponse(
            String response,
            String originalMessage,
            IntentRecognitionProperties properties) {
        
        if (response == null || response.isBlank()) {
            return new IntentResult(IntentType.GENERAL_CHAT, 0.5, "LLM 无响应");
        }
        
        try {
            // 清理可能存在的 markdown 代码块标记
            String cleanedResponse = cleanJsonResponse(response);
            
            var jsonNode = OBJECT_MAPPER.readTree(cleanedResponse);
            
            String intentStr = jsonNode.has("intent") 
                ? jsonNode.get("intent").asText() : "";
            double confidence = jsonNode.has("confidence") 
                ? jsonNode.get("confidence").asDouble() : 0.5;
            String reason = jsonNode.has("reason") 
                ? jsonNode.get("reason").asText() : "LLM 语义识别";
            
            IntentType intent = switch (intentStr.toUpperCase()) {
                case "RISK_ANALYSIS" -> IntentType.RISK_ANALYSIS;
                // case "EVENT_ANALYSIS" -> IntentType.EVENT_ANALYSIS;
                case "FOLLOWUP_QUERY" -> IntentType.FOLLOWUP_QUERY;
                default -> IntentType.GENERAL_CHAT;
            };
            
            return new IntentResult(intent, confidence, reason);
            
        } catch (Exception e) {
            log.error("解析 LLM 响应失败：{}", e.getMessage());
            return new IntentResult(IntentType.GENERAL_CHAT, 0.5, "解析失败：" + e.getMessage());
        }
    }
    
    /**
     * 清理 LLM 响应中的 markdown 代码块标记，提取纯 JSON 内容
     */
    private static String cleanJsonResponse(String response) {
        if (response == null || response.isBlank()) {
            return response;
        }
        
        String trimmed = response.trim();
        
        if (trimmed.startsWith("```json") || trimmed.startsWith("```")) {
            int startIndex = trimmed.indexOf('{');
            int endIndex = trimmed.lastIndexOf('}');
            
            if (startIndex >= 0 && endIndex > startIndex) {
                return trimmed.substring(startIndex, endIndex + 1);
            }
        }
        
        return trimmed;
    }
}
