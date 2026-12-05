package com.hzbank.risk.newsagent.service.platform;

/**
 * 子智能体并发槽位释放事件：当任意子任务进入终态（succeeded/failed/stopped/cancelled）或挂起态（waiting_human）时发布，
 * 通知 {@link SubagentTaskDispatcher} 立即拾取下一条高优排队任务。
 */
public record SubagentSlotReleasedEvent(String sessionId, String terminalOrPausedStatus) {}
