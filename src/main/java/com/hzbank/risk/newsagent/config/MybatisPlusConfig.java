package com.hzbank.risk.newsagent.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;

/**
 * @author yf014
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * 分页插件
     *
     * @return 返回
     */
    @Bean
    public PaginationInnerInterceptor paginationInnerInterceptor() {
        PaginationInnerInterceptor paginationInterceptor = new PaginationInnerInterceptor();
        // 设置溢出总页数后是否进行处理， true 调回到首页， false 继续请求，默认 false
        paginationInterceptor.setOverflow(true);
        // 设置单页分页条数限制，默认 500 条，-1 不受限制
        paginationInterceptor.setMaxLimit(9999L);
        // 开启 count 的 join 优化，只针对部分 left join
        //spaginationInterceptor.setOptimizeJoin(Boolean.TRUE);
        return paginationInterceptor;
    }

    /**
     * 分页插件
     *
     * @return 返回
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor mybatisPlusInterceptor = new MybatisPlusInterceptor();
        mybatisPlusInterceptor.setInterceptors(Collections.singletonList(paginationInnerInterceptor()));
        return mybatisPlusInterceptor;
    }

}
