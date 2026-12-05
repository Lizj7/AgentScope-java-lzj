package com.hzbank.risk.newsagent.service.ExternalCall;

import com.hzbank.risk.newsagent.util.CustomException;

/**
 * AIGC 风险问答编排服务接口。
 * <p>
 * 依次调用 AIGCS001（获取会话）→ AIGCQ006（问答），全部使用 hutool HTTP 客户端，
 * 任一步失败即抛出 {@link CustomException}，禁止静默降级；不落留痕。
 *
 * @author cbow
 */
public interface RiskQaService {

    /**
     * 一步式风险问答：获取会话 → 问答。
     *
     * @param query  用户问题（必填）
     * @param userId 用户 ID
     * @param token  登录 token（JWT），取自 OperBaseInfo
     * @param operNo 操作员编号，取自 OperBaseInfo
     * @return 问答结果文本
     * @throws CustomException 任一步骤网络异常或业务失败时抛出
     */
    String ask(String query, String token, String operNo);
}
