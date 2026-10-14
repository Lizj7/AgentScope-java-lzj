package com.agentscope.platform.mcp;

import com.agentscope.platform.mcp.business.BusinessFundRelationMcpServer;
import com.agentscope.platform.mcp.business.BusinessFundRelationService;
import com.agentscope.platform.mcp.customer.CustomerRelationMcpServer;
import com.agentscope.platform.mcp.customer.CustomerRelationService;
import com.agentscope.platform.mcp.exposure.BankCreditScreeningService;
import com.agentscope.platform.mcp.exposure.RiskExposureMcpServer;
import com.agentscope.platform.mcp.exposure.RiskExposureService;
import com.agentscope.platform.persistence.repository.BankCreditRepository;
import com.agentscope.platform.persistence.repository.BusinessFundRelationRepository;
import com.agentscope.platform.persistence.repository.CustomerRelationRepository;
import com.agentscope.platform.persistence.repository.RiskExposureRepository;
import com.agentscope.platform.persistence.support.JsonColumnMapper;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** McpBusinessConfiguration 组件装配配置。 */
@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@Import({
    com.agentscope.platform.config.PersistenceConfiguration.class,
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
public class McpBusinessConfiguration {}
