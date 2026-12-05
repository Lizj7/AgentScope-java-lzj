package com.hzbank.risk.newsagent.config;

import cn.hutool.core.collection.CollUtil;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.concurrent.TimeUnit;

/**
 * @author yf014
 */
@Configuration
public class CaffeineConfig {

    /**
     * 操作员基本信息缓存管理器
     *
     * @return 返回
     */
    @Primary
    @Bean("operBaseInfoCache")
    public CaffeineCacheManager operBaseInfoCache() {
        CaffeineCacheManager caffeineCacheManager = new CaffeineCacheManager();
        caffeineCacheManager.setCaffeine(Caffeine.newBuilder()
                //设置最后一次创建或更新超过一定时间过期
                .expireAfterWrite(30, TimeUnit.MINUTES)
                //初始化缓存空间大小
                .initialCapacity(500)
                //缓存的最大条数
                .maximumSize(20000)
        );
        caffeineCacheManager.setCacheNames(CollUtil.newArrayList("operBaseInfo"));
        return caffeineCacheManager;
    }

    /**
     * 对象姓名缓存管理器
     *
     * @return 返回
     */
    @Bean("objectNameCache")
    public CaffeineCacheManager objectNameCache() {
        CaffeineCacheManager caffeineCacheManager = new CaffeineCacheManager();
        caffeineCacheManager.setCaffeine(
                Caffeine.newBuilder()
                        // 设置最后一次创建或更新超过一定时间过期
                        .expireAfterWrite(3, TimeUnit.HOURS)
                        // 初始化缓存空间大小
                        .initialCapacity(100000)
                        // 缓存的最大条数
                        .maximumSize(2000000)
        );
        caffeineCacheManager.setCacheNames(
                CollUtil.newArrayList(
                        "operName",
                        "nodeName",
                        "nodeTypeName",
                        "custName",
                        "areaName",
                        "appPosName",
                        "basePosName"
                )
        );
        return caffeineCacheManager;
    }

    /**
     * 机构基本信息缓存管理器
     *
     * @return 返回
     */
    @Bean("nodeBaseInfoCache")
    public CaffeineCacheManager nodeBaseInfoCache() {
        CaffeineCacheManager caffeineCacheManager = new CaffeineCacheManager();
        caffeineCacheManager.setCaffeine(Caffeine.newBuilder()
                //设置最后一次创建或更新超过一定时间过期
                .expireAfterWrite(3, TimeUnit.HOURS)
                //初始化缓存空间大小
                .initialCapacity(500)
                //缓存的最大条数
                .maximumSize(3000)
        );
        caffeineCacheManager.setCacheNames(CollUtil.newArrayList("nodeBaseInfo"));
        return caffeineCacheManager;
    }

    /**
     * 机构基本信息缓存管理器
     *
     * @return 返回
     */
    @Bean("fatherNodeBaseInfoCache")
    public CaffeineCacheManager fatherNodeBaseInfoCache() {
        CaffeineCacheManager caffeineCacheManager = new CaffeineCacheManager();
        caffeineCacheManager.setCaffeine(Caffeine.newBuilder()
                //设置最后一次创建或更新超过一定时间过期
                .expireAfterWrite(3, TimeUnit.HOURS)
                //初始化缓存空间大小
                .initialCapacity(500)
                //缓存的最大条数
                .maximumSize(3000)
        );
        caffeineCacheManager.setCacheNames(CollUtil.newArrayList("fatherNodeBaseInfo"));
        return caffeineCacheManager;
    }

    /**
     * 客户类型缓存管理器
     *
     * @return 返回
     */
    @Bean("custTypeCache")
    public CaffeineCacheManager custTypeCache() {
        CaffeineCacheManager caffeineCacheManager = new CaffeineCacheManager();
        caffeineCacheManager.setCaffeine(Caffeine.newBuilder()
                //设置最后一次创建或更新超过一定时间过期
                .expireAfterWrite(3, TimeUnit.HOURS)
                //初始化缓存空间大小
                .initialCapacity(100000)
                //缓存的最大条数
                .maximumSize(2000000)
        );
        caffeineCacheManager.setCacheNames(CollUtil.newArrayList("custType"));
        return caffeineCacheManager;
    }

}
