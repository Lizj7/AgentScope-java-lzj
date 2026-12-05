package com.hzbank.risk.newsagent;

import com.dtflys.forest.springboot.annotation.ForestScan;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 舆情风险智能体平台启动类
 *
 * @author yf014
 */
@EnableCaching
@EnableScheduling
// [LOCAL-DEV] 本地无行内 Nacos/Feign 注册中心，暂注释以下两项注解，回内网时恢复
// @EnableFeignClients
// @EnableDiscoveryClient
@SpringBootApplication
@EnableTransactionManagement
@MapperScan("com.hzbank.risk.newsagent.mapper")
@ForestScan("com.hzbank.risk.newsagent.client.forest")
@Slf4j
public class RiskNewsAgentApplication {

    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();
        SpringApplication.run(RiskNewsAgentApplication.class, args);
        long endTime = System.currentTimeMillis();
        log.info("========>>>舆情风险智能体平台启动完成...耗时：{}秒", (endTime - startTime) / 1000);
    }

}
