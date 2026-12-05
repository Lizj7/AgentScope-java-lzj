package com.hzbank.risk.newsagent.dto.common;

import co.elastic.clients.json.JsonData;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author yf014
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ElasticSettingsDTO {

    /**
     * 索引或者索引前缀
     */
    private String index;

    /**
     * 主分片数量
     */
    private Integer shardsNumber;

    private JsonData shardsNumberJd;

    /**
     * 每个主分片的副本分片数量
     */
    private Integer replicasNumber;

    private JsonData replicasNumberJd;

    /**
     * 经过多少时间可以被搜索到
     */
    private String refreshInterval;

    private JsonData refreshIntervalJd;

    /**
     * 索引中的字段数量
     */
    private Integer totalFieldsLimit;

    private JsonData totalFieldsLimitJd;

}
