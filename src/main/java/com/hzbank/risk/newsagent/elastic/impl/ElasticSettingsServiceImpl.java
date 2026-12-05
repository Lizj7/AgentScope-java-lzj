package com.hzbank.risk.newsagent.elastic.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.config.ElasticProperties;
import com.hzbank.risk.newsagent.dto.common.ElasticSettingsDTO;
import com.hzbank.risk.newsagent.elastic.ElasticSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Service("elasticSettingsService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class ElasticSettingsServiceImpl implements ElasticSettingsService, InitializingBean {

    private final ElasticProperties elasticProperties;

    private final Map<String, ElasticSettingsDTO> elasticSettingsMap = MapUtil.newHashMap();

    @Override
    public ElasticSettingsDTO getSettingsByIndex(String index) {
        if (Objects.isNull(elasticSettingsMap.get(index))) {
            return null;
        }
        return BeanUtil.copyProperties(elasticSettingsMap.get(index), ElasticSettingsDTO.class);
    }

    @Override
    public void afterPropertiesSet() {
        if (CollUtil.isEmpty(elasticProperties.getSettings())) {
            return;
        }
        elasticProperties.getSettings().stream().peek(elasticSettingsDto -> {
            elasticSettingsDto.setShardsNumberJd(JsonData.of(elasticSettingsDto.getShardsNumber()));
            elasticSettingsDto.setReplicasNumberJd(JsonData.of(elasticSettingsDto.getReplicasNumber()));
            elasticSettingsDto.setRefreshIntervalJd(JsonData.of(elasticSettingsDto.getRefreshInterval()));
            if (Objects.isNull(elasticSettingsDto.getTotalFieldsLimit())) {
                elasticSettingsDto.setTotalFieldsLimit(1000);
            }
            elasticSettingsDto.setTotalFieldsLimitJd(JsonData.of(elasticSettingsDto.getTotalFieldsLimit()));
        }).forEach(elasticSettingsDto -> elasticSettingsMap.put(elasticSettingsDto.getIndex(), elasticSettingsDto));
    }

}
