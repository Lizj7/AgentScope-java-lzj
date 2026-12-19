package com.hzbank.risk.newsagent.controller.mcp;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地开发客户模糊搜索兜底控制器。
 *
 * <p>{@code pom.xml} 的本地开发 profile 排除了依赖行内 {@code LuceneService} 的
 * {@code CustomerSearchController}；仅在 {@code local} profile 且开启
 * {@code platform.local-mcp-fallback=true} 时注册相同路由，从本地 TiDB 宽表匹配并返回一致结构。
 */
@Tag(name = "本地客户模糊搜索兜底", description = "LocalCustomerSearchFallbackController")
@Slf4j
@RestController
@Profile("local")
@ConditionalOnProperty(name = "platform.local-mcp-fallback", havingValue = "true")
@ConditionalOnMissingBean(name = "customerSearchController")
@RequiredArgsConstructor
public class LocalCustomerSearchFallbackController {

    private final BsgNewsCustProfileSnapshotMapper custProfileSnapshotMapper;

    /**
     * 按客户名关键字模糊搜索（或按客户号精确匹配）本地宽表，返回匹配度最高的一条客户。
     *
     * @param request 请求参数（keyword 必传）
     * @return 与行内 {@code /whiteList/mcp/customer/searchCust} 一致的 {@code {total, customer}} 结构
     */
    @Operation(summary = "按客户名模糊搜索客户号（本地宽表兜底）")
    @PostMapping(value = "/whiteList/mcp/customer/searchCust")
    @McpToolInvoke
    public ResultObject<Map<String, Object>> searchCust(@RequestBody Map<String, String> request) {
        String keyword = request == null ? null : request.get("keyword");
        if (StrUtil.isBlank(keyword)) {
            return ResultObject.fail(-1, "keyword 不能为空");
        }
        String trimmed = keyword.trim();
        List<BsgNewsCustProfileSnapshotEntity> rows =
                custProfileSnapshotMapper.selectList(
                        new LambdaQueryWrapper<BsgNewsCustProfileSnapshotEntity>()
                                .select(
                                        BsgNewsCustProfileSnapshotEntity::getCustNo,
                                        BsgNewsCustProfileSnapshotEntity::getCustName,
                                        BsgNewsCustProfileSnapshotEntity::getCustType)
                                .and(
                                        wrapper ->
                                                wrapper.like(BsgNewsCustProfileSnapshotEntity::getCustName, trimmed)
                                                        .or()
                                                        .eq(BsgNewsCustProfileSnapshotEntity::getCustNo, trimmed))
                                .orderByAsc(BsgNewsCustProfileSnapshotEntity::getCustNo)
                                .last("LIMIT 20"));

        Map<String, Object> result = new LinkedHashMap<>();
        BsgNewsCustProfileSnapshotEntity matched = pickBestMatch(rows, trimmed);
        if (matched == null) {
            result.put("total", 0);
            result.put("customer", null);
            log.info("[searchCust] local-mcp-fallback keyword={} total=0", trimmed);
            return ResultObject.success(result);
        }

        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("customer_no", matched.getCustNo());
        customer.put("customer_name", matched.getCustName());
        customer.put("customer_type", matched.getCustType());
        customer.put("id_no", null);
        customer.put("id_type", null);
        result.put("total", 1);
        result.put("customer", customer);
        log.info("[searchCust] local-mcp-fallback keyword={} total=1", trimmed);
        return ResultObject.success(result);
    }

    /**
     * 按匹配优先级选取最优客户：客户号精确匹配 &gt; 客户名精确匹配 &gt; 客户名最短。
     *
     * @param rows    候选客户列表
     * @param keyword 检索关键字
     * @return 最匹配的客户实体，无候选时返回 null
     */
    private BsgNewsCustProfileSnapshotEntity pickBestMatch(
            List<BsgNewsCustProfileSnapshotEntity> rows, String keyword) {
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        for (BsgNewsCustProfileSnapshotEntity row : rows) {
            if (keyword.equals(row.getCustNo())) {
                return row;
            }
        }
        for (BsgNewsCustProfileSnapshotEntity row : rows) {
            if (keyword.equals(row.getCustName())) {
                return row;
            }
        }
        return rows.stream()
                .min(
                        Comparator.comparingInt(
                                row -> row.getCustName() == null ? Integer.MAX_VALUE : row.getCustName().length()))
                .orElse(null);
    }
}
