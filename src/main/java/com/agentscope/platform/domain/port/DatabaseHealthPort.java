package com.agentscope.platform.domain.port;

/** DatabaseHealthPort 类型，封装当前模块的数据与行为。 */
@FunctionalInterface
public interface DatabaseHealthPort {

    /** 处理 checkConnectivity 对应的业务逻辑。 */
    void checkConnectivity();
}
