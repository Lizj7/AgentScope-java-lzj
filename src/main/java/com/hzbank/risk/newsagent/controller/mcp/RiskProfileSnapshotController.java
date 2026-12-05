package com.hzbank.risk.newsagent.controller.mcp;

import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileBatchCustInfoResult;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileBatchCustNoQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustNoQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustomerItem;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustInfo;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileIndustrySearchRequest;
import com.hzbank.risk.newsagent.service.common.persistent.RiskProfileSnapshotService;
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
 * 客户舆情排查宽表查询控制器
 * <p>
 * /mcp/** 路径被 AuthJetInterceptor 排除（免入站鉴权）。
 *
 * @author cbow
 */
@Tag(name = "客户舆情排查宽表查询", description = "RiskProfileSnapshotController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RiskProfileSnapshotController {

    private final RiskProfileSnapshotService riskProfileSnapshotService;

    /**
     * 按行业检索词对 industry_agg 字段模糊匹配，返回去重后的客户号与客户名称
     *
     * @param request 请求参数（keyword 必传）
     * @return 客户列表
     */
    @Operation(summary = "按行业检索词模糊匹配查询客户")
    @PostMapping(value = "/whiteList/mcp/riskProfile/searchByIndustry")
    @McpToolInvoke
    public ResultObject<List<RiskProfileCustomerItem>> searchByIndustry(
            @RequestBody RiskProfileIndustrySearchRequest request) {
        log.info("[searchByIndustry] 收到请求 入参={}", request);

        List<RiskProfileCustomerItem> result = riskProfileSnapshotService.searchByIndustryKeyword(request.getKeyword());
        log.info("[searchByIndustry] 返回结果 出参 size={}", result == null ? 0 : result.size());

        return ResultObject.success(result);
    }

    /**
     * 按客户号查询客户相关信息：各币种敞口金额，以及行业、机构、团队、业务品种、用信余额、条线、担保方式
     *
     * @param request 请求参数（custNo 必传）
     * @return 客户相关信息列表（每个币种一条记录）
     */
    @Operation(summary = "按客户号查询客户相关信息")
    @PostMapping(value = "/whiteList/mcp/riskProfile/queryCustInfoByCustNo")
    @McpToolInvoke
    public ResultObject<List<RiskProfileCustInfo>> queryCustInfoByCustNo(
            @RequestBody RiskProfileCustNoQueryRequest request) {
        log.info("[queryCustInfoByCustNo] 收到请求 入参={}", request);

        List<RiskProfileCustInfo> result = riskProfileSnapshotService.queryCustInfoByCustNo(request.getCustNo());
        log.info("[queryCustInfoByCustNo] 返回结果 出参 size={}", result == null ? 0 : result.size());

        return ResultObject.success(result);
    }

    /**
     * 按客户号集合批量查询客户相关信息（敞口、行业、机构、团队、业务品种、用信余额、条线、担保方式）。
     *
     * @param request 请求参数（custNos 必传）
     * @return 批量客户信息结果（按 custNo 升序，含未命中客户号清单）
     */
    @Operation(summary = "按客户号集合批量查询客户相关信息")
    @PostMapping(value = "/whiteList/mcp/riskProfile/batchQueryCustInfoByCustNos")
    @McpToolInvoke
    public ResultObject<RiskProfileBatchCustInfoResult> batchQueryCustInfoByCustNos(
            @RequestBody RiskProfileBatchCustNoQueryRequest request) {
        log.info(
                "[batchQueryCustInfoByCustNos] 收到请求 custNosCount={} sessionId={}",
                request == null || request.getCustNos() == null ? 0 : request.getCustNos().size(),
                request == null ? null : request.getSessionId());

        RiskProfileBatchCustInfoResult result =
                riskProfileSnapshotService.batchQueryCustInfoByCustNos(
                        request == null ? null : request.getCustNos());
        log.info(
                "[batchQueryCustInfoByCustNos] 返回结果 requested={} found={} notFound={}",
                result.getRequestedCount(),
                result.getFoundCount(),
                result.getNotFoundCustNos() == null ? 0 : result.getNotFoundCustNos().size());

        return ResultObject.success(result);
    }
}
