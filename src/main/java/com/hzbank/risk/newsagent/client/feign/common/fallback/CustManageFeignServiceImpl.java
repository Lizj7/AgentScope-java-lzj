package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.CustManageFeignService;
import com.hzbank.risk.newsagent.client.forest.common.CustManageClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustRelaQueryOutputDetailDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustomerQueryDetail;
import com.hzbank.micro.risk.auth.check.dto.outerface.UpdateDto;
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
public class CustManageFeignServiceImpl implements FallbackFactory<CustManageFeignService> {

    private final CustManageClient custManageClient;

    private final static String SYSTEM = "公共模块（客户主办）";

    @Override
    public CustManageFeignService create(Throwable cause) {
        log.error("CustManageFeign接口异常！", cause);
        return new CustManageFeignService() {
            @Override
            public ResultObject<CustRelaQueryOutputDetailDTO> custRelaQuery(List<CustomerQueryDetail> customerQueryDetailList) {
                ResultObject<CustRelaQueryOutputDetailDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custManageClient.custRelaQuery(customerQueryDetailList), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<CustRelaQueryOutputDetailDTO> custSaleQuery(List<CustomerQueryDetail> customerQueryDetailList) {
                ResultObject<CustRelaQueryOutputDetailDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custManageClient.custSaleQuery(customerQueryDetailList), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Boolean> custSaleAjust(List<UpdateDto> updateDtoList, String updateType) {
                ResultObject<Boolean> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        custManageClient.custSaleAjust(updateDtoList, updateType), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
