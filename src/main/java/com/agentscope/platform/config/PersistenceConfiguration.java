package com.agentscope.platform.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

/** 仅平台服务注册持久层 Mapper；独立 MCP 服务不扫描平台数据库组件。 */
@Configuration(proxyBeanMethods = false)
@MapperScan("com.agentscope.platform.persistence.mapper")
public class PersistenceConfiguration {}
