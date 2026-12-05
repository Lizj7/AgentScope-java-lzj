package com.hzbank.risk.newsagent.dto.tripartite.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author yf014
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErrorMessage {

    /**
     * 错误码
     **/
    private long code;

    /**
     * 错误消息
     **/
    private String message;

    /**
     * 错误消息参数列表
     **/
    private String[] messageArgs;

}
