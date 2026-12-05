package com.hzbank.risk.newsagent.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * @author yf014
 */
@Data
@ToString
@EqualsAndHashCode(callSuper = true)
@Schema(name = "Elastic分页查询参数对象")
public class ElasticQueryDTO extends PageSearchDTO {

    @Schema(name = "total", description = "数据总共数量", example = "10")
    private Long total;

    @Schema(name = "queryFilterDto", description = "查询条件")
    private QueryFilterDTO queryFilterDto;

    @Schema(name = "searchAfter", description = "上一页最后一条记录排序值", example = "[1,2]")
    private Object[] searchAfter;

}
