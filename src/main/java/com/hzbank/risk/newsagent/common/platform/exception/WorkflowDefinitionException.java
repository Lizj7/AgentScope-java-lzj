package com.hzbank.risk.newsagent.common.platform.exception;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;

import java.util.List;
import java.util.Map;

/** WorkflowDefinitionException 业务异常，由公共异常处理器统一维护响应。 */
public class WorkflowDefinitionException extends RuntimeException {

    private final List<Map<String, String>> errors;

    /** 创建业务对象并返回处理结果。 */
    public WorkflowDefinitionException(List<Map<String, String>> errors) {
        super(errors.isEmpty() ? ErrorMessages.INVALID_WORKFLOW : errors.get(0).get("message"));
        this.errors = List.copyOf(errors);
    }

    /** 读取当前对象的配置或业务属性。 */
    public List<Map<String, String>> getErrors() {
        return errors;
    }
}
