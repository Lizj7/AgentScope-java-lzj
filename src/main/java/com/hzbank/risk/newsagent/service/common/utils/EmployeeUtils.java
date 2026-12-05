package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.EmployeeService;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoEmplDTO;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class EmployeeUtils {

    private static EmployeeService employeeService;

    private EmployeeUtils() {
    }

    public static void setEmployeeService(EmployeeService employeeService) {
        EmployeeUtils.employeeService = employeeService;
    }

    /**
     * 根据员工号查询员工信息
     *
     * @param emplNo 员工号
     * @return 返回
     */
    public static BsgSsoEmplDTO findEmplByEmplNo(String emplNo) {
        return employeeService.findEmplByEmplNo(emplNo);
    }

    /**
     * 根据操作员号查询员工信息
     *
     * @param operNo 操作员号
     * @return 返回
     */
    public static BsgSsoEmplDTO findEmplByOperNo(String operNo) {
        return employeeService.findEmplByOperNo(operNo);
    }

}
