package com.hzbank.risk.newsagent.controller.common;


import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.service.common.persistent.RoleService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@Tag(name = "角色相关", description = "RoleController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RoleController {

    private final RoleService roleService;

    private final OperBaseInfo operBaseInfo;

    /**
     * 根据操作员编号获取角色名称列表
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    @Operation(summary = "根据操作员编号获取角色名称列表")
    @GetMapping("/role/findRoleEnames")
    public ResultObject<List<String>> findRoleEnames(@RequestParam("operNo") String operNo) {
        return ResultObject.success(roleService.findRoleEnames(operNo));
    }

    /**
     * 查找当前登录用户拥有的角色
     *
     * @return 返回
     */
    @Operation(summary = "查找当前登录用户拥有的角色")
    @GetMapping("/role/findRoleList")
    public ResultObject<Map<String,String>> findRoleListByOperNo() {
        String operNo = operBaseInfo.getOperNo();
        return ResultObject.success(roleService.findRoleList(operNo));
    }

}
