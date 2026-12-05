package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoEmplDTO;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface EmployeeService {

    /**
     * 根据员工号查询员工信息
     *
     * @param emplNo 员工号
     * @return 返回
     */
    BsgSsoEmplDTO findEmplByEmplNo(String emplNo);

    /**
     * 根据操作员号查询员工信息
     *
     * @param operNo 操作员号
     * @return 返回
     */
    BsgSsoEmplDTO findEmplByOperNo(String operNo);

}
