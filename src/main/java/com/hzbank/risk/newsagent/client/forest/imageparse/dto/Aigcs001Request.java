package com.hzbank.risk.newsagent.client.forest.imageparse.dto;

import lombok.Data;

/**
 * AIGCS001 获取 sessionId 请求体。
 * <p>
 * POST /aigc/session/AIGCS001，application/json。
 *
 * @author cbow
 */
@Data
public class Aigcs001Request {

    /**
     * 通用请求头（transCode=AIGCS001）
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
    }
}
