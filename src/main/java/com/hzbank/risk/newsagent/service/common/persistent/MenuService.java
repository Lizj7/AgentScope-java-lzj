package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.micro.risk.auth.check.dto.outerface.AuthSysMenuInfoDTO;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface MenuService {

    /**
     * 根据操作员编号和app名称获取vue菜单树
     *
     * @return 返回
     */
    List<AuthSysMenuInfoDTO> findByAppNoAndRoles();

    /**
     * 根据操作员编号和app名称获取按钮权限
     *
     * @return 返回
     */
    List<String> findButtonsByRoles();

}
