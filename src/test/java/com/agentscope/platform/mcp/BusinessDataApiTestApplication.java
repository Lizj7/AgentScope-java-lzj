package com.agentscope.platform.mcp;

import com.agentscope.platform.api.internal.PlatformDataQueryController;
import com.agentscope.platform.common.exception.ApiExceptionHandler;
import com.agentscope.platform.config.PlatformDataApiConfiguration;
import com.agentscope.platform.persistence.repository.MybatisDatabaseHealthAdapter;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

@TestConfiguration(proxyBeanMethods = false)
@Import({
    McpBusinessConfiguration.class,
    PlatformDataQueryController.class,
    PlatformDataApiConfiguration.class,
    ApiExceptionHandler.class,
    MybatisDatabaseHealthAdapter.class
})
public class BusinessDataApiTestApplication {}
