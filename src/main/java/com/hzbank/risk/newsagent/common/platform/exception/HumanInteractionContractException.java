package com.hzbank.risk.newsagent.common.platform.exception;

/** HumanInteractionContractException 业务异常，由公共异常处理器统一维护响应。 */
public class HumanInteractionContractException extends RuntimeException {

    /** 创建业务对象并返回处理结果。 */
    public HumanInteractionContractException(String message) {
        super(message);
    }
}
