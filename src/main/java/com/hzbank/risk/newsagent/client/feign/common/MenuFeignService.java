package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.MenuFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.AuthSysMenuInfoDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

/**
 * @author yf014
 */
@FeignClient(contextId = "menuFeignService", value = "micro-risk-auth-check", fallbackFactory = MenuFeignServiceImpl.class)
public interface MenuFeignService {

    /**
     * 根据操作员编号和app名称获取vue菜单树
     *
     * @param operNo  操作员编号
     * @param appName app名称
     * @return 返回
     */
    @GetMapping("/sys/menu/findByAppNoAndRoles")
    @ResponseBody
    ResultObject<AuthSysMenuInfoDTO> findByAppNoAndRoles(@RequestParam("operNo") String operNo,
                                                         @RequestParam("appName") String appName);

    /**
     * 根据操作员编号和app名称获取按钮权限
     *
     * @param operNo  操作员编号
     * @param appName app名称
     * @return 返回
     */
    @GetMapping("/sys/menu/findButtonsByRolesV3")
    @ResponseBody
    ResultObject<Map<String, AuthSysMenuInfoDTO>> findButtonsByRoles(@RequestParam("operNo") String operNo,
                                                                     @RequestParam("appName") String appName);

}
