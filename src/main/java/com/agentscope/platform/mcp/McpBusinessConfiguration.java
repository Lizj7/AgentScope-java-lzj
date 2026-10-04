package com.agentscope.platform.mcp;

import com.agentscope.platform.mcp.business.BusinessFundRelationMcpServer;
import com.agentscope.platform.mcp.business.BusinessFundRelationRepository;
import com.agentscope.platform.mcp.business.BusinessFundRelationService;
import com.agentscope.platform.mcp.customer.CustomerRelationMcpServer;
import com.agentscope.platform.mcp.customer.CustomerRelationRepository;
import com.agentscope.platform.mcp.customer.CustomerRelationService;
import com.agentscope.platform.mcp.exposure.RiskExposureMcpServer;
import com.agentscope.platform.mcp.exposure.BankCreditScreeningService;
import com.agentscope.platform.mcp.exposure.BankCreditRepository;
import com.agentscope.platform.mcp.exposure.RiskExposureRepository;
import com.agentscope.platform.mcp.exposure.RiskExposureService;
import com.agentscope.platform.persistence.JsonColumnMapper;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@Import({
    JsonColumnMapper.class,
    McpToolResultFactory.class,
    CustomerRelationRepository.class,
    CustomerRelationService.class,
    CustomerRelationMcpServer.class,
    BusinessFundRelationRepository.class,
    BusinessFundRelationService.class,
    BusinessFundRelationMcpServer.class,
    RiskExposureRepository.class,
    RiskExposureService.class,
    BankCreditRepository.class,
    BankCreditScreeningService.class,
    RiskExposureMcpServer.class
})
public class McpBusinessConfiguration {
}
