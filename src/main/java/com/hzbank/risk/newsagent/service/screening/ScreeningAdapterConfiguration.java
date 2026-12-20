package com.hzbank.risk.newsagent.service.screening;

import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 客户排查适配器装配配置：内网 Lucene 实现不可用时自动降级到本地宽表查号。 */
@Configuration
public class ScreeningAdapterConfiguration {

    /** 当不存在行内 Lucene 适配器时，装配基于宽表快照的降级查号实现。 */
    @Bean
    @ConditionalOnMissingBean(CustomerLookupAdapter.class)
    public CustomerLookupAdapter localSnapshotCustomerLookupAdapter(
            BsgNewsCustProfileSnapshotMapper custProfileSnapshotMapper) {
        return new LocalSnapshotCustomerLookupAdapter(custProfileSnapshotMapper);
    }
}
