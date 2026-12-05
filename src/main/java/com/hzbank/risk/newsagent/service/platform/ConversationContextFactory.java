package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会话上下文工厂
 */
@Component
@RequiredArgsConstructor
public class ConversationContextFactory {
    
    private final ChatRepository repository;
    private final JngAgentSessionMapper sessionMapper;
    
    /**
     * 加载会话上下文
     */
    public ConversationContext loadContext(String conversationId) {
        var conversation = repository.findInternal(conversationId, false);
        if (conversation == null) {
            return new ConversationContext();
        }
        
        List<Message> messages = repository.listChatMsgByConversationId(conversationId);
        if (messages == null || messages.isEmpty()) {
            return new ConversationContext();
        }
        
        // 找到最近一条关联了 task 的消息
        Message lastTaskMessage = messages.stream()
            .filter(m -> m.taskSessionId() != null && !m.taskSessionId().isBlank())
            .reduce((first, second) -> second)
            .orElse(null);
        
        ConversationContext context = new ConversationContext();
        context.setConversationId(conversationId);
        
        if (lastTaskMessage != null && lastTaskMessage.taskSessionId() != null) {
            context.setLastTaskSessionId(lastTaskMessage.taskSessionId());
            
            Optional<JngAgentSessionEntity> taskOpt = Optional.ofNullable(sessionMapper.selectById(lastTaskMessage.taskSessionId()));
            taskOpt.ifPresent(task -> {
                String status = task.getStatus();
                context.setActiveTaskSessionId("running".equals(status) ? task.getId() : null);
                context.setLastTaskStatus(status);
                // 注：stageResults 需要从其他途径获取，这里暂不设置
            });
        }
        
        return context;
    }
}
