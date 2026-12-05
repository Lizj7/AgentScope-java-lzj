package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.RoleService;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class RoleUtils {

    private static RoleService roleService;

    private RoleUtils() {
    }

    public static void setRoleService(RoleService roleService) {
        RoleUtils.roleService = roleService;
    }

    /**
     * 根据操作员编号和app名称获取角色
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    public static List<String> findRoleEnames(String operNo) {
        return roleService.findRoleEnames(operNo);
    }

}
