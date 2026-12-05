package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.micro.risk.auth.dto.RoleInfoDTO;

import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface RoleService {

    /**
     * 根据操作员编号和app名称获取角色
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    List<String> findRoleEnames(String operNo);

    /**
     * 查找该用户拥有的角色
     *
     * @param operNo 操作员
     * @return 返回
     */
    List<RoleInfoDTO> findRoleListByOperNo(String operNo);

   /**
     * 查找该用户拥有的角色
     *
     * @param operNo 操作员
     * @return 返回
     */
    Map<String,String> findRoleList(String operNo);


    /**
     * 查找该用户拥有的所有分组（角色英文名）
     *
     * @param operNo 操作员
     * @return 返回
     */
    List<String> findAllRoleGroup(String operNo);

}
