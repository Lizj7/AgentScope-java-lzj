package com.hzbank.risk.newsagent.elastic;

import com.hzbank.risk.newsagent.dto.common.ElasticSettingsDTO;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface ElasticSettingsService {

    /**
     * 根据索引查询settings配置
     *
     * @param index 索引
     * @return 返回
     */
    ElasticSettingsDTO getSettingsByIndex(String index);

}
