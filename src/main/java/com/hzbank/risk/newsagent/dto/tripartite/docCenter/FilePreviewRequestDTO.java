package com.hzbank.risk.newsagent.dto.tripartite.docCenter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 杭易联移动端文件预览请求体。
 * <p>
 * sessionId 由调用方显式传入（必填），不再从 target 路径中解析；
 * target 仅用于取 fileName 与落库真实 NAS 相对路径。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FilePreviewRequestDTO {

    /**
     * 会话ID（原 pathVariable {id}）
     */
    private String conversationId;

    /**
     * 工作区受控路径（NAS 相对路径，形如 tasks/{sessionId}/.../{fileName}）
     */
    private String target;

    /**
     * 会话任务ID（tasks/ 后第一段完整目录名），必填
     */
    private String sessionId;

}
