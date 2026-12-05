package com.hzbank.risk.newsagent.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.util.Map;

/**
 * @author yf014
 */
@Data
@Schema(name = "分页查询体")
public class PageSearchDTO {

    @Schema(name = "current", description = "当前页", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @Min(value = 1, message = "当前页码必须大于0")
    private Long current;

    @Schema(name = "size", description = "每页条数", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @Min(value = 1, message = "每页条数必须大于0")
    private Long size;

    @Schema(name = "column", description = "排序字段", example = "index")
    private String column;

    @Schema(name = "order", description = "排序方向", example = "desc")
    private String order;

    @Schema(name = "params", description = "查询条件", example = "1")
    private Map<String, Object> params;

}
