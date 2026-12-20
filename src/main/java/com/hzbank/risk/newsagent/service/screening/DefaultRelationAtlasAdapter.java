package com.hzbank.risk.newsagent.service.screening;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.service.common.persistent.RelaAtlasService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/** 默认关联图谱适配器：开启本地兜底时返回空图谱，否则直连 {@link RelaAtlasService}。 */
@Slf4j
@Component
public class DefaultRelationAtlasAdapter implements RelationAtlasAdapter {

    private final RelaAtlasService relaAtlasService;
    private final boolean localMcpFallback;

    /** 注入关联图谱服务与本地兜底开关。 */
    public DefaultRelationAtlasAdapter(
            RelaAtlasService relaAtlasService,
            @Value("${platform.local-mcp-fallback:false}") boolean localMcpFallback) {
        this.relaAtlasService = relaAtlasService;
        this.localMcpFallback = localMcpFallback;
    }

    /** 按中心客户号查询关联图谱；本地兜底开启或客户号为空时返回空图谱。 */
    @Override
    public RelaAtlasReturnObject queryRelaData(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            return emptyAtlas("客户号为空，跳过关联图谱查询");
        }
        String trimmed = custNo.trim();
        if (localMcpFallback) {
            log.debug("[screening-atlas] local-mcp-fallback 启用，跳过图谱查询 custNo={}", trimmed);
            return emptyAtlas("本地开发环境兜底：已跳过行内关联图谱查询，返回空图谱");
        }
        RelaAtlasQueryRequest request = new RelaAtlasQueryRequest();
        request.setObjId(trimmed);
        RelaAtlasReturnObject result = relaAtlasService.queryRelaData(request);
        return result != null ? result : emptyAtlas("当前客户无关联图谱信息");
    }

    /** 构造标准空图谱返回对象。 */
    private RelaAtlasReturnObject emptyAtlas(String message) {
        return RelaAtlasReturnObject.builder()
                .nodes(List.of())
                .edges(List.of())
                .dataDate(LocalDate.now().toString())
                .level(3)
                .message(message)
                .build();
    }
}
