package com.hzbank.risk.newsagent.client.forest.riskqa.dto;

import com.hzbank.risk.newsagent.client.forest.imageparse.dto.AigcHeaders;
import lombok.Data;

/**
 * AIGCQ006 风险问答请求体。
 * <p>
 * POST /aigc/qa/AIGCQ006，application/json。
 * headers 复用 imageparse 包下通用 {@link AigcHeaders}（transCode=AIGCQ006）。
 *
 * @author cbow
 */
@Data
public class Aigcq006Request {

    /**
     * 通用请求头（transCode=AIGCQ006）
     */
    private AigcHeaders headers;

    /**
     * 请求主体
     */
    private Body body;

    @Data
    public static class Body {

        /**
         * 用户 ID
         */
        private String userId;

        /**
         * 会话 ID（AIGCS001 返回）
         */
        private String sessionId;

        /**
         * 用户问题
         */
        private String query;

        /**
         * 输入参数（qa_mode/token/appNo/operNo/loginChannel/CDIds）
         */
        private Aigcq006Inputs inputs;
    }
}
