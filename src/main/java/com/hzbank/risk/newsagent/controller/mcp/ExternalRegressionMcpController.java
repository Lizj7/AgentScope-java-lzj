package com.hzbank.risk.newsagent.controller.mcp;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.service.platform.ExternalWebSearchService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外网/本地回归测试专用 MCP 后端接口控制器。
 *
 * <p>完全独立于原行内 {@code /whiteList/mcp/bdSearch/*} 与 {@code /whiteList/mcp/customer/*} 接口，
 * 提供免 Key 公开联网检索与基于本地 TiDB 宽表 {@code bsg_news_cust_profile_snapshot} 的客户名模糊查号。
 */
@Tag(name = "外网回归测试 MCP 接口", description = "ExternalRegressionMcpController")
@Slf4j
@RestController
@RequiredArgsConstructor
public class ExternalRegressionMcpController {

    private static final int MAX_CUSTOMER_MATCHES = 50;

    private final ExternalWebSearchService externalWebSearchService;

    private final BsgNewsCustProfileSnapshotMapper custProfileSnapshotMapper;

    /** 外网免 Key 公开联网检索，返回与舆情/通用 SKILL 兼容的 references[] 结构。 */
    @Operation(summary = "外网免Key公开联网检索")
    @PostMapping("/whiteList/mcp/ext/webSearch")
    @McpToolInvoke
    public ResultObject<Map<String, Object>> searchExternalWeb(@RequestBody ExtWebSearchRequest request) {
        String query = request == null ? null : request.getQuery();
        String recency = request == null ? null : request.getRecency();
        Integer limit = request == null ? null : request.getLimit();
        log.info("[ext/webSearch] query={}, recency={}, limit={}", query, recency, limit);
        Map<String, Object> result = externalWebSearchService.searchWeb(query, recency, limit);
        log.info(
                "[ext/webSearch] provider={}, degraded={}, total={}",
                result.get("provider"),
                result.get("degraded"),
                result.get("total"));
        return ResultObject.success(result);
    }

    /**
     * 基于本地 TiDB 宽表 {@code bsg_news_cust_profile_snapshot} 按客户名称模糊检索（或按客户号精确匹配）客户列表。
     *
     * <p>使用 MyBatis-Plus {@link LambdaQueryWrapper} 实现，按 {@code cust_no} 去重后最多返回 50 条。
     */
    @Operation(summary = "本地宽表按客户名模糊查询客户号")
    @PostMapping("/whiteList/mcp/ext/searchCustByName")
    @McpToolInvoke
    public ResultObject<List<Map<String, Object>>> searchLocalCustomerByName(
            @RequestBody ExtCustomerSearchRequest request) {
        String keyword = request == null || request.getKeyword() == null ? "" : request.getKeyword().trim();
        log.info("[ext/searchCustByName] keyword={}", keyword);
        if (keyword.isBlank()) {
            return ResultObject.success(List.of());
        }

        List<BsgNewsCustProfileSnapshotEntity> rows =
                custProfileSnapshotMapper.selectList(
                        new LambdaQueryWrapper<BsgNewsCustProfileSnapshotEntity>()
                                .select(
                                        BsgNewsCustProfileSnapshotEntity::getCustNo,
                                        BsgNewsCustProfileSnapshotEntity::getCustName,
                                        BsgNewsCustProfileSnapshotEntity::getCustType,
                                        BsgNewsCustProfileSnapshotEntity::getIndustryAgg)
                                .and(
                                        wrapper ->
                                                wrapper.like(BsgNewsCustProfileSnapshotEntity::getCustName, keyword)
                                                        .or()
                                                        .eq(BsgNewsCustProfileSnapshotEntity::getCustNo, keyword))
                                .orderByAsc(BsgNewsCustProfileSnapshotEntity::getCustNo)
                                .last("LIMIT 200"));

        Map<String, Map<String, Object>> dedup = new LinkedHashMap<>();
        for (BsgNewsCustProfileSnapshotEntity row : rows) {
            if (row.getCustNo() == null || row.getCustNo().isBlank()) {
                continue;
            }
            if (dedup.containsKey(row.getCustNo())) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("customer_no", row.getCustNo());
            item.put("customer_name", row.getCustName());
            item.put("customer_type", row.getCustType());
            item.put("industry_agg", row.getIndustryAgg());
            dedup.put(row.getCustNo(), item);
            if (dedup.size() >= MAX_CUSTOMER_MATCHES) {
                break;
            }
        }
        List<Map<String, Object>> result = new ArrayList<>(dedup.values());
        log.info("[ext/searchCustByName] keyword={} 命中 {} 家客户", keyword, result.size());
        return ResultObject.success(result);
    }

    /** 外网联网检索请求体。 */
    @Data
    public static class ExtWebSearchRequest {
        private String query;
        private String recency;
        private Integer limit;
        private String sessionId;
    }

    /** 本地宽表客户名查询请求体。 */
    @Data
    public static class ExtCustomerSearchRequest {
        private String keyword;
        private String sessionId;
    }
}
