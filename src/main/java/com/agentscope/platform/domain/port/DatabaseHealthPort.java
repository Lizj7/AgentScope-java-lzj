package com.agentscope.platform.domain.port;

@FunctionalInterface
public interface DatabaseHealthPort {

    void checkConnectivity();
}
