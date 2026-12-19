package com.hzbank.risk.newsagent.controller.mcp;

import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.service.common.persistent.RelaAtlasService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 关联图谱查询控制器
 *
 * @author cbow
 */
@Tag(name = "关联图谱查询", description = "RelaAtlasController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RelaAtlasController {

    private final RelaAtlasService relaAtlasService;

    @Value("${platform.local-mcp-fallback:false}")
    private boolean localMcpFallback;

    /**
     * 关联图谱查询
     * <p>
     * 当传入中心客户客户号，查询层级以及关联类型时，返回所有中心客户相关联的关联企业及个人数据。
     *
     * @param request 请求参数（objId 必传）
     * @return 节点与边数据
     */
    @Operation(summary = "关联图谱查询")
    @PostMapping(value = "/whiteList/mcp/relaAtlas/queryRelaData")
    @McpToolInvoke
    public ResultObject<RelaAtlasReturnObject> queryRelaData(@RequestBody RelaAtlasQueryRequest request) {
        log.info("[queryRelaData] 收到请求 入参={}", request);

        if (localMcpFallback) {
            int level = parseLevel(request == null ? null : request.getLevel());
            RelaAtlasReturnObject empty =
                    RelaAtlasReturnObject.builder()
                            .nodes(List.of())
                            .edges(List.of())
                            .dataDate(LocalDate.now().toString())
                            .level(level)
                            .message("本地开发环境兜底：已跳过行内关联图谱查询，返回空图谱")
                            .build();
            log.info("[queryRelaData] local-mcp-fallback 启用，跳过行内关联图谱查询，返回空图谱");
            return ResultObject.success(empty);
        }

        RelaAtlasReturnObject result = relaAtlasService.queryRelaData(request);
        log.info("[queryRelaData] 返回结果 出参={}", result);

        return ResultObject.success(result);
    }

    /**
     * 安全解析查询层级字符串，空白或非法数字时默认返回 1。
     *
     * @param rawLevel 原始层级字符串
     * @return 层级整数
     */
    private int parseLevel(String rawLevel) {
        if (rawLevel == null || rawLevel.isBlank()) {
            return 1;
        }
        try {
            return Integer.parseInt(rawLevel.trim());
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

}
