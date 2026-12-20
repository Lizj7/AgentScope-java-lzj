package com.hzbank.risk.newsagent.runtime.async;

import java.nio.file.Path;

/** 单次异步执行上下文。处理器应按 jobId 幂等，并在耗时步骤间检查取消。 */
public interface AsyncJobContext {
    /** 重试保持不变的作业 ID。 */
    String jobId();

    /** 所属会话。 */
    String sessionId();

    /** 发起调用的运行。 */
    String runId();

    /** 该任务隔离的 NAS work 目录。 */
    Path taskWorkDir();

    /** 提交不含凭据或敏感数据的进度摘要。 */
    void reportProgress(String step, int completed, int total, String message);

    /** 本地取消、跨副本停止或租约丢失均返回 true。 */
    boolean isCancelled();
}
