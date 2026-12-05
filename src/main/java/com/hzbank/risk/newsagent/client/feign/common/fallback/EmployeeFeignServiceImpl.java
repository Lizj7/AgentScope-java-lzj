package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.EmployeeFeignService;
import com.hzbank.risk.newsagent.client.forest.common.EmployeeClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoEmplDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class EmployeeFeignServiceImpl implements FallbackFactory<EmployeeFeignService> {

    private final EmployeeClient employeeClient;

    private final static String SYSTEM = "公共模块（客户信息）";

    @Override
    public EmployeeFeignService create(Throwable cause) {
        log.error("EmployeeFeign接口异常！", cause);
        return new EmployeeFeignService() {
            @Override
            public ResultObject<BsgSsoEmplDTO> findEmplByEmplNo(String emplNo) {
                ResultObject<BsgSsoEmplDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        employeeClient.findEmplByEmplNo(emplNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<BsgSsoEmplDTO> findEmplByOperNo(String operNo) {
                ResultObject<BsgSsoEmplDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        employeeClient.findEmplByOperNo(operNo), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
