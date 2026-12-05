package com.hzbank.risk.newsagent.common.platform.exception;

/** SkillBuilderModelException 业务异常，由公共异常处理器统一维护响应。 */
public class SkillBuilderModelException extends RuntimeException {

    private final boolean configurationMissing;

    /** 创建业务对象并返回处理结果。 */
    public SkillBuilderModelException(String message, boolean configurationMissing) {
        super(message);
        this.configurationMissing = configurationMissing;
    }

    /** 创建业务对象并返回处理结果。 */
    public SkillBuilderModelException(
            String message, boolean configurationMissing, Throwable cause) {
        super(message, cause);
        this.configurationMissing = configurationMissing;
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isConfigurationMissing() {
        return configurationMissing;
    }
}
