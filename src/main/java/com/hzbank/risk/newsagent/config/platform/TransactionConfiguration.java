package com.hzbank.risk.newsagent.config.platform;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 统一创建参与 MyBatis/Spring 事务的程序式事务模板。 */
@Configuration(proxyBeanMethods = false)
public class TransactionConfiguration {

    /** 提供聊天短事务使用的模板，数据库访问沿用同一事务管理器。 */
    @Bean
    public TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }
}
