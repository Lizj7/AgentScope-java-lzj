package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.LuceneFeignService;
import com.hzbank.risk.newsagent.client.forest.common.LuceneClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class LuceneFeignServiceImpl implements FallbackFactory<LuceneFeignService> {

    private final LuceneClient luceneClient;

    private final static String SYSTEM = "公共模块（Lucene）";

    @Override
    public LuceneFeignService create(Throwable cause) {
        log.error("LuceneFeign接口异常！", cause);
        return new LuceneFeignService() {
            @Override
            public ResultObject<List<OperBaseInfoDTO>> searchOper(String keyword, String nodeNo) {
                ResultObject<List<OperBaseInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchOper(keyword, nodeNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<CustSearchDTO>> searchCust(String keyword, String custType) {
                ResultObject<List<CustSearchDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchCust(keyword, custType), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeSearchDTO>> searchNode(OrgnzationTreeDTO orgnzationTreeDto) {
                ResultObject<List<NodeSearchDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchNode(orgnzationTreeDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<AppPosDTO>> searchPost(String keyword) {
                ResultObject<List<AppPosDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchPost(keyword), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<ProductSearchDTO>> searchProduct(String keyword) {
                ResultObject<List<ProductSearchDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchProduct(keyword), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<NodeAreaDTO>> searchNodeArea(String keyword) {
                ResultObject<List<NodeAreaDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchNodeArea(keyword), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<BsgIcrtCustomerRegDTO>> searchCreditProduct(String keyword) {
                ResultObject<List<BsgIcrtCustomerRegDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchCreditProduct(keyword), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<BsgGrcGroupDTO>> searchGroup(String keyword, String custCycleType) {
                ResultObject<List<BsgGrcGroupDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchGroup(keyword, custCycleType), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<AuthSysMenuInfoDTO>> searchMenu(String keyword, String operNo, String appName) {
                ResultObject<List<AuthSysMenuInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        luceneClient.searchMenu(keyword, operNo, appName), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
