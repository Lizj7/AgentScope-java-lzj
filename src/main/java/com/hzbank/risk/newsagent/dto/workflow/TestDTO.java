package com.hzbank.risk.newsagent.dto.workflow;

import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForOper;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(name = "测试对象")
public class TestDTO {

    @Schema(name = "test", description = "test")
    private String test;

    @Schema(name = "testCn", description = "test翻译字段")
    @TranslateMarkerForOper
    private String testCn;

}
