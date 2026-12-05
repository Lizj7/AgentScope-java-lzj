package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.config.IntentRecognitionProperties;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.service.chat.ChatModel;
import com.hzbank.risk.newsagent.util.IntentRecognitionUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 意图识别服务 - 委托给 IntentRecognitionUtils 处理
 * 保留此服务以便 Spring 依赖注入和管理
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IntentRecognitionService {
    
    private final ChatModel chatModel;
    private final IntentRecognitionProperties properties;
    private final PlatformProperties platformProperties;
    private final IntentPromptService promptService;
    
    /**
     * 意图类型枚举（保持向后兼容）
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
     * 意图识别结果（保持向后兼容）
     */
    public record IntentResult(
            IntentType intent,
            double confidence,
            String reason
    ) {}
    
    /**
     * 识别用户消息的意图
     * 
     * @param message 用户消息内容
     * @param context 会话上下文
     * @return 意图识别结果
     */
    public IntentResult recognizeIntent(String message, ConversationContext context) {
        log.debug("开始意图识别，message={}, hasContext={}", 
            message, context != null);
        
        // 使用与对话相同的模型
        String modelName = platformProperties.getLlmModel();
        
        // 委托给工具类处理（传入 promptService）
        IntentRecognitionUtils.IntentResult result = IntentRecognitionUtils.recognize(
            chatModel, 
            modelName,
            properties, 
            message, 
            context,
            promptService
        );
        
        // 转换为本地类型（保持向后兼容）
        IntentResult convertedResult = new IntentResult(
            IntentType.valueOf(result.intent().name()),
            result.confidence(),
            result.reason()
        );
        
        log.info("意图识别结果：intent={}, confidence={}, reason={}, model={}", 
            convertedResult.intent(), convertedResult.confidence(), convertedResult.reason(), modelName);
        
        return convertedResult;
    }
}
