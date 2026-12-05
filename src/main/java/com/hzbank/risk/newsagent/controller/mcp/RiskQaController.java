package com.hzbank.risk.newsagent.controller.mcp;

import cn.hutool.core.util.StrUtil;

import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.ExternalCall.RiskQaService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * AIGC 风险问答工具接口。
 */
@Tag(name = "工具类接口-风险问答", description = "RiskQaController")
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RiskQaController {

    private final RiskQaService riskQaService;
    private final OperBaseInfo operBaseInfo;

    @Operation(summary = "风险问答：调用 AIGC 中间站问答接口返回答案文本")
    @PostMapping("/whiteList/mcp/riskQa/ask")
    @McpToolInvoke
    public ResultObject<String> ask(@RequestBody Map<String, Object> body) {
        String query = body == null ? null : (String) body.get("query");
        if (StrUtil.isBlank(query)) {
            return ResultObject.fail(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, "query不能为空");
        }
        // OperBaseInfo 为 @RequestScope，仅在 web 请求线程内取值；先取好再传入 service，避免异步线程使用 request 作用域 bean
        String token = operBaseInfo.getToken();
        String operNo = operBaseInfo.getOperNo();
        // userId 传 null，由 service 侧回退到 aigc.riskqa.userId 配置
        String result = riskQaService.ask(query, token, operNo);
        return ResultObject.success(result);
    }
}
