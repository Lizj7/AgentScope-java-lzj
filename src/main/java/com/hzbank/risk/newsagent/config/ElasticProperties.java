package com.hzbank.risk.newsagent.config;

import cn.hutool.core.collection.CollUtil;
import com.hzbank.risk.newsagent.dto.common.ElasticSettingsDTO;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;

import java.util.List;

/**
 * @author yf014
 */
@Data
@RefreshScope
@ConfigurationProperties(prefix = "elastic")
public class ElasticProperties {

    private String host;

    private int port;

    private String scheme;

    private List<ElasticSettingsDTO> settings = CollUtil.newArrayList();

}
