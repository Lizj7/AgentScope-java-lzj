package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.MenuFeignService;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.service.common.persistent.MenuService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.AuthSysMenuInfoDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Service("menuService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class MenuServiceImpl implements MenuService {

    private final OperBaseInfo operBaseInfo;

    private final MenuFeignService menuFeignService;

    @Value(value = "${app-name}")
    private String appName;

    @Override
    public List<AuthSysMenuInfoDTO> findByAppNoAndRoles() {
        ResultObject<AuthSysMenuInfoDTO> resultObject = menuFeignService
                .findByAppNoAndRoles(operBaseInfo.getOperNo(), appName);
        if (resultObject.isSuccess()) {
            if (Objects.isNull(resultObject.getResult()) || CollUtil.isEmpty(resultObject.getResult().getChildren())) {
                return CollUtil.newArrayList();
            } else {
                return resultObject.getResult().getChildren();
            }
        }
        return CollUtil.newArrayList();
    }

    @Override
    public List<String> findButtonsByRoles() {
        ResultObject<Map<String, AuthSysMenuInfoDTO>> resultObject = menuFeignService
                .findButtonsByRoles(operBaseInfo.getOperNo(), appName);
        if (resultObject.isSuccess()) {
            if (MapUtil.isEmpty(resultObject.getResult())) {
                return CollUtil.newArrayList();
            } else {
                return resultObject.getResult().values().stream()
                        .filter(menuInfoDto -> StrUtil.equals(CommonConstant.CHAR_ZERO, menuInfoDto.getHideInTagNav()))
                        .map(AuthSysMenuInfoDTO::getRouterName).distinct().collect(Collectors.toList());
            }
        }
        return CollUtil.newArrayList();
    }

}
