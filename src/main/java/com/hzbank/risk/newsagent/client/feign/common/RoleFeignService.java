package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.micro.risk.auth.dto.RoleInfoDTO;
import com.hzbank.risk.newsagent.client.feign.common.fallback.RoleFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "roleFeignService", value = "micro-risk-auth-check", fallbackFactory = RoleFeignServiceImpl.class)
public interface RoleFeignService {

    /**
     * 根据操作员编号和app名称获取角色
     *
     * @param operNo  操作员编号
     * @param appName app名称
     * @return 返回
     */
    @GetMapping("/role/findRoleEnames")
    @ResponseBody
    ResultObject<List<String>> findRoleEnames(@RequestParam("operNo") String operNo,
                                              @RequestParam("appName") String appName);


/**
     * 查找该用户拥有的角色
     *
     * @param operNo  操作员
     * @param appName 服务名
     * @return
     */
    @GetMapping("/role/findRoleListByOperNo")
    ResultObject<List<RoleInfoDTO>> findRoleListByOperNo(
            @RequestParam String operNo,
            @RequestParam String appName);                                          

}
