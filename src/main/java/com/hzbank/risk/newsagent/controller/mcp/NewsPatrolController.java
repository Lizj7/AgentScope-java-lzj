package com.hzbank.risk.newsagent.controller.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolReportCreateRequest;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 舆情排查 - 分析报表与排查名单落标（新增）控制器
 * <p>
 * /mcp/** 路径被 AuthJetInterceptor 排除（免入站鉴权）。
 *
 * @author cbow
 */
@Tag(name = "舆情排查-报表落标", description = "NewsPatrolController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NewsPatrolController {

    private final NewsPatrolService newsPatrolService;

    private final ObjectMapper objectMapper;

    /**
     * 保存数据：落库一条舆情排查分析报表及其携带的客户名单
     *
     * @param request 报表新增入参（含 customers 列表，可空）
     * @return 新插入报表及客户名单共用的记录唯一标识 uid（UUID）
     */
    @Operation(summary = "保存数据", description = "返回新增报表及其客户名单共用的 uid")
    @PostMapping(value = "/whiteList/mcp/riskPatrol/newsSaveData")
    @McpToolInvoke
    public ResultObject<String> newsSaveData(@RequestBody NewsPatrolReportCreateRequest request) {
        // 落库前完整记录入口请求：MCP 侧透传 camelCase 体，绑定失败时 DTO 为 null/部分字段，
        // 此处日志是定位"调用成功但表中无数据"的第一现场。
        log.info(
                "[riskPatrol] newsSaveData 收到请求 reportTitle={} warningDate={} sessionId={} customersSize={} rawBody={}",
                request == null ? null : request.getReportTitle(),
                request == null ? null : request.getWarningDate(),
                request == null ? null : request.getSessionId(),
                request == null || request.getCustomers() == null
                        ? 0
                        : request.getCustomers().size(),
                safeJson(request));
        String uid = newsPatrolService.saveData(request);
        log.info("[riskPatrol] newsSaveData 返回结果 出参 uid={}", uid);
        return ResultObject.success(uid);
    }

    /** 请求体转 JSON 用于日志；序列化异常不影响主流程。 */
    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return String.valueOf(value);
        }
    }
}
