package com.hzbank.risk.newsagent.controller.mcp;

import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.dto.tripartite.newsupdown.NewsCustUpdownRelationItem;
import com.hzbank.risk.newsagent.dto.tripartite.newsupdown.NewsCustUpdownRelationQueryRequest;
import com.hzbank.risk.newsagent.service.common.persistent.NewsCustUpdownRelationService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 客户上下游关系查询控制器
 * <p>
 * /mcp/** 路径被 AuthJetInterceptor 排除（免入站鉴权）。
 *
 * @author cbow
 */
@Tag(name = "客户上下游关系查询", description = "NewsCustUpdownRelationController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NewsCustUpdownRelationController {

    private final NewsCustUpdownRelationService newsCustUpdownRelationService;

    /**
     * 按客户号列表批量查询上下游关系记录，集合模式返回表中全部业务字段。
     *
     * @param request 请求参数（custNos 必传，至少一个非空元素）
     * @return 匹配到的全部记录
     */
    @Operation(summary = "按客户号批量查询客户上下游关系")
    @PostMapping(value = "/whiteList/mcp/newsCustUpdown/queryByCustNos")
    @McpToolInvoke
    public ResultObject<List<NewsCustUpdownRelationItem>> queryByCustNos(
            @RequestBody NewsCustUpdownRelationQueryRequest request) {
        log.info("[queryByCustNos] 收到请求 入参={}", request);

        List<NewsCustUpdownRelationItem> result = newsCustUpdownRelationService.queryByCustNos(request.getCustNos());
        log.info("[queryByCustNos] 返回结果 出参 size={}", result == null ? 0 : result.size());

        return ResultObject.success(result);
    }
}
