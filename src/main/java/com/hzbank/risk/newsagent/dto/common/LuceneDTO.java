package com.hzbank.risk.newsagent.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@Data
@Builder
@Schema(name = "模糊查询返回体")
public class LuceneDTO {

    /**
     * 模糊查询返回的主键，按匹配度从高到低排序
     */
    @Schema(name = "keyNos", description = "模糊查询返回的主键，按匹配度从高到低排序")
    private List<String> keyNos;

    /**
     * 模糊查询的主键和对象 Map
     */
    @Schema(name = "map", description = "模糊查询的主键和对象 Map")
    private Map<String, Object> map;

}
