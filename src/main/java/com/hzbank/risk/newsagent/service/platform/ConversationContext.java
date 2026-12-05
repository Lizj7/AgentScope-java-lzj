package com.hzbank.risk.newsagent.service.platform;

import lombok.Data;
import java.util.List;

/**
 * 会话上下文 - 用于意图识别
 */
@Data
public class ConversationContext {
    private String conversationId;
    private String activeTaskSessionId;      // 正在进行中的任务 ID
    private String lastTaskSessionId;        // 最近一个任务 ID（可能已完成）
    private String lastTaskStatus;           // 任务状态：running, succeeded, failed, waiting_human
    private List<StageResult> lastTaskStageResults;
    
    /**
     * 是否有正在进行的活动任务
     */
    public boolean hasActiveTask() {
        return activeTaskSessionId != null && !activeTaskSessionId.isBlank();
    }
    
    /**
     * 是否有已完成的任务
     */
    public boolean hasCompletedTask() {
        return lastTaskSessionId != null && !lastTaskSessionId.isBlank() && "succeeded".equals(lastTaskStatus);
    }
    
    /**
     * 是否有可跟进的任务（进行中或已完成）
     */
    public boolean hasFollowupableTask() {
        return hasActiveTask() || hasCompletedTask();
    }
    
    /**
     * 阶段结果简化对象
     */
    @Data
    public static class StageResult {
        private String stageCode;
        private String stageName;
        private String status;
        private String summary;
    }
}
