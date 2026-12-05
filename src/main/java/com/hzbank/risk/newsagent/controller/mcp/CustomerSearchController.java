package com.hzbank.risk.newsagent.controller.mcp;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustSearchDTO;
import com.hzbank.risk.newsagent.dto.common.LuceneDTO;
import com.hzbank.risk.newsagent.service.common.persistent.LuceneService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 客户模糊搜索控制器（MCP 数据端点）
 * <p>
 * /mcp/** 路径被 AuthJetInterceptor 排除（免入站鉴权）。
 * 供 risk-news-mcp 模块的 RiskCommonMcpServer 通过 HTTP 调用，
 * 将 LuceneFeignService.searchCust 能力暴露为 MCP tool 的数据源。
 *
 * @author cbow
 */
@Tag(name = "客户模糊搜索", description = "CustomerSearchController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CustomerSearchController {

    private final LuceneService luceneService;

    /**
     * 按客户名关键字模糊搜索，只返回匹配度最高的第一条客户
     * <p>
     * custType 固定不传（空串），由远端按全部客户类型匹配。
     * 远端返回的 keyNos 按匹配度从高到低排序，取首元素即最相关客户。
     *
     * @param request 请求参数（keyword 必传）
     * @return 匹配度最高的单条客户（customer_no/name/type/id_no/id_type），无匹配时 customer 为 null
     */
    @Operation(summary = "按客户名模糊搜索客户号（返回匹配度最高的一条）")
    @PostMapping(value = "/whiteList/mcp/customer/searchCust")
    @McpToolInvoke
    public ResultObject<Map<String, Object>> searchCust(@RequestBody Map<String, String> request) {
        log.info("[searchCust] 收到请求 入参={}", request);

        String keyword = request.get("keyword");
        if (StrUtil.isBlank(keyword)) {
            return ResultObject.fail(-1, "keyword 不能为空");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        LuceneDTO dto = luceneService.searchCust(keyword.trim(), "");
        if (dto == null || dto.getKeyNos() == null || dto.getKeyNos().isEmpty()
                || dto.getMap() == null) {
            result.put("total", 0);
            result.put("customer", null);
            log.info("[searchCust] 返回结果 出参={}", result);
            return ResultObject.success(result);
        }

        // keyNos 按匹配度降序排列，首元素即匹配度最高的客户
        Object topObj = dto.getMap().get(dto.getKeyNos().get(0));
        if (topObj instanceof CustSearchDTO cust) {
            result.put("total", 1);
            result.put("customer", toCustomerMap(cust));
        } else {
            // 防御：keyNo 在 map 中缺失或类型异常
            result.put("total", 0);
            result.put("customer", null);
        }
        log.info("[searchCust] 返回结果 出参={}", result);
        return ResultObject.success(result);
    }

    private Map<String, Object> toCustomerMap(CustSearchDTO dto) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customer_no", dto.getCustomerNo());
        m.put("customer_name", dto.getCustomerName());
        m.put("customer_type", dto.getCustomerType());
        m.put("id_no", dto.getIdNo());
        m.put("id_type", dto.getIdType());
        return m;
    }
}
