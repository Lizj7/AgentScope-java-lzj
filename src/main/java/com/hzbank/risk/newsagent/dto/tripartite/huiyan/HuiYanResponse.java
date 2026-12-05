package com.hzbank.risk.newsagent.dto.tripartite.huiyan;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 慧眼 - 响应参数
 * <p>
 * 顶层仅 data 数组，无 success/exceptionCode 等网关包装字段。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HuiYanResponse", description = "慧眼响应参数")
public class HuiYanResponse {

    /**
     * 数据板块列表
     */
    @Schema(description = "数据板块列表")
    private List<HuiYanData> data;

}
