package com.hzbank.risk.newsagent.client.forest.imageparse.dto;

import lombok.Data;

/**
 * AIGCQ005 图像识别请求体。
 * <p>
 * POST /aigc/qa/AIGCQ005，application/json。
 *
 * @author cbow
 */
@Data
public class Aigcq005Request {

    /**
     * 通用请求头（transCode=AIGCQ005）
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
         * 输入参数
         */
        private Aigcq005Inputs inputs;
    }
}
