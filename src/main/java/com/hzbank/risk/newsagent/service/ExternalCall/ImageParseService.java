package com.hzbank.risk.newsagent.service.ExternalCall;

import com.hzbank.risk.newsagent.entity.externalCall.RecognizeResult;
import com.hzbank.risk.newsagent.util.CustomException;

/**
 * 图像输入解析编排服务接口。
 * <p>
 * 依次调用 AIGCQ009（上传）→ AIGCS001（获取会话）→ AIGCQ005（识别），
 * 全部使用 hutool HTTP 客户端，任一步失败即抛出 {@link CustomException}，禁止静默降级。
 *
 * @author cbow
 */
public interface ImageParseService {

    /**
     * 一步式图像识别：上传 → 获取会话 → 识别。
     * <p>
     * 无论成功或失败均向 {@code jng_aigc_image_parse_log} 落一条留痕；留痕写库失败仅记 error 日志，不阻断主流程；
     * 主流程异常（{@link CustomException}）原样 rethrow，保持既有对外错误语义不变。
     *
     * @param imageBytes     图像字节内容
     * @param fileName       文件名（含扩展名）
     * @param conversationId 会话id
     * @param operNo         操作员编号
     * @param nodeNo         机构编号
     * @return 识别结果文本
     * @throws CustomException 任一步骤网络异常或业务失败时抛出
     */
    String recognize(byte[] imageBytes, String fileName, String conversationId,
                     String operNo, String nodeNo);

    /**
     * 一步式图像识别（同 recognize），额外返回 jng_aigc_image_parse_log 自增主键 id，
     * 供调用方在 createSession 完成后回填 agent_session_id / file_path。
     * <p>
     * 无论成功或失败均向 {@code jng_aigc_image_parse_log} 落一条留痕；留痕写库失败仅记 error 日志，不阻断主流程；
     * 主流程异常（{@link CustomException}）原样 rethrow。
     *
     * @return RecognizeResult(result, logId)
     * @throws CustomException 任一步骤网络异常或业务失败时抛出
     */
    RecognizeResult recognizeWithLogId(byte[] imageBytes, String fileName, String agentSessionId,
                                              String operNo, String nodeNo);
}
