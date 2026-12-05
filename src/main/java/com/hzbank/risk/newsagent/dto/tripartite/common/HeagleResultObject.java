package com.hzbank.risk.newsagent.dto.tripartite.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @author kf1607
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HeagleResultObject<T> {

    private T result;

    private String message;

    private String[] errorMsgArgs;

    private long errorCode;

    private Boolean success;

    private List<ErrorMessage> messageList;

    private Boolean failed;

}
