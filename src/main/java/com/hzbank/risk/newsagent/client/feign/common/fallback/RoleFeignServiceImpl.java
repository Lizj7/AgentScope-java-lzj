package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.micro.risk.auth.dto.RoleInfoDTO;
import com.hzbank.risk.newsagent.client.feign.common.RoleFeignService;
import com.hzbank.risk.newsagent.client.forest.common.RoleClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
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
public class RoleFeignServiceImpl implements FallbackFactory<RoleFeignService> {

    private final RoleClient roleClient;

    private final static String SYSTEM = "公共模块（角色）";

    @Override
    public RoleFeignService create(Throwable cause) {
        log.error("RoleFeign接口异常！", cause);
        return new RoleFeignService() {
            @Override
            public ResultObject<List<String>> findRoleEnames(String operNo, String appName) {
                ResultObject<List<String>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        roleClient.findRoleEnames(operNo, appName), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<List<RoleInfoDTO>> findRoleListByOperNo(String operNo,String appName) {
                ResultObject<List<RoleInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        roleClient.findRoleListByOperNo(operNo, appName), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
