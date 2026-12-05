package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

import com.alibaba.cloud.commons.lang.StringUtils;
import com.hzbank.micro.risk.auth.dto.RoleInfoDTO;
import com.hzbank.risk.newsagent.client.feign.common.RoleFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.RoleService;
import com.hzbank.risk.newsagent.util.ResultObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "roleService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RoleServiceImpl implements RoleService {

    private final RoleFeignService roleFeignService;

    @Value(value = "${app-name}")
    private String appName;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public List<String> findRoleEnames(String operNo) {
        if (StrUtil.isBlank(operNo)) {
            return CollUtil.newArrayList();
        }
        List<String> result = getResult(roleFeignService.findRoleEnames(operNo, appName));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<RoleInfoDTO> findRoleListByOperNo(String operNo) {
        if (StrUtil.isBlank(operNo)) {
            return CollUtil.newArrayList();
        }
        List<RoleInfoDTO> result = getResult(roleFeignService.findRoleListByOperNo(operNo, appName));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public Map<String, String> findRoleList(String operNo) {
        Map<String, String> roleMap = new HashMap<>();

        List<RoleInfoDTO> roleList = findRoleListByOperNo(operNo);
        if (CollUtil.isNotEmpty(roleList)) {
            for (RoleInfoDTO dto : roleList) {
                if (StringUtils.isNotBlank(dto.getRoleEname())) {
                    roleMap.put(dto.getRoleEname(), dto.getRoleName());
                }
            }
        }

        return roleMap;
    }


    @Override
    public List<String> findAllRoleGroup(String operNo) {
        Map<String, String> roleList = findRoleList(operNo);
        if (CollUtil.isEmpty(roleList)) {
            return CollUtil.newArrayList();
        }
        return new ArrayList<>(roleList.keySet());
    }

}
