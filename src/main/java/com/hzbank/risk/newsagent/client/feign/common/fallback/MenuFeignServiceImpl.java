package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.MenuFeignService;
import com.hzbank.risk.newsagent.client.forest.common.MenuClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.AuthSysMenuInfoDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class MenuFeignServiceImpl implements FallbackFactory<MenuFeignService> {

    private final MenuClient menuClient;

    private final static String SYSTEM = "公共模块（菜单）";

    @Override
    public MenuFeignService create(Throwable cause) {
        log.error("MenuFeign接口异常！", cause);
        return new MenuFeignService() {
            @Override
            public ResultObject<AuthSysMenuInfoDTO> findByAppNoAndRoles(String operNo, String appName) {
                ResultObject<AuthSysMenuInfoDTO> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        menuClient.findByAppNoAndRoles(operNo, appName), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Map<String, AuthSysMenuInfoDTO>> findButtonsByRoles(String operNo, String appName) {
                ResultObject<Map<String, AuthSysMenuInfoDTO>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        menuClient.findButtonsByRoles(operNo, appName), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
