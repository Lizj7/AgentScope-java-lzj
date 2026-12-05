package com.hzbank.risk.newsagent.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * @author yf014
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@SuppressWarnings("unused")
@Schema(name = "分页查询返回体")
public class PageDTO<T> {

    @Schema(name = "current", description = "当前页")
    private Long current;

    @Schema(name = "size", description = "每页数量")
    private Long size;

    @Schema(name = "total", description = "数据总共数量")
    private Long total;

    @Schema(name = "pages", description = "总分页数量")
    private Long pages;

    @Schema(name = "records", description = "每页数据")
    private List<T> records;

    public PageDTO(Long current, Long size) {
        this.current = current;
        this.size = size;
    }

    public PageDTO(Long current, Long size, Long total) {
        this.current = current;
        this.size = size;
        this.total = total;
        this.pages = BigDecimal.valueOf(total).divide(BigDecimal.valueOf(size), 0, RoundingMode.UP).longValueExact();
    }

    public PageDTO(Long current, Long size, Long total, Long pages) {
        this.current = current;
        this.size = size;
        this.total = total;
        this.pages = pages;
    }

    public void calculatePages() {
        if (Objects.isNull(total) || Objects.isNull(size) || size == 0) {
            this.pages = 0L;
        } else {
            this.pages = BigDecimal.valueOf(total).divide(BigDecimal.valueOf(size), 0, RoundingMode.UP).longValue();
        }
    }

}
