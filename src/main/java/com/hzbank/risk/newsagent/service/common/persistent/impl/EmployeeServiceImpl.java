package com.hzbank.risk.newsagent.service.common.persistent.impl;

import com.hzbank.risk.newsagent.client.feign.common.EmployeeFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.EmployeeService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoEmplDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "employeeService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeFeignService employeeFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public BsgSsoEmplDTO findEmplByEmplNo(String emplNo) {
        return getResult(employeeFeignService.findEmplByEmplNo(emplNo));
    }

    @Override
    public BsgSsoEmplDTO findEmplByOperNo(String operNo) {
        return getResult(employeeFeignService.findEmplByOperNo(operNo));
    }

}
