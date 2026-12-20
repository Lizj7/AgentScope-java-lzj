package com.hzbank.risk.newsagent.service.platform;

/** 挂起检查点提交、执行槽位释放后或失败作业重试时唤醒独立队列。 */
public record AsyncServiceJobQueuedEvent(String sessionId) {}
