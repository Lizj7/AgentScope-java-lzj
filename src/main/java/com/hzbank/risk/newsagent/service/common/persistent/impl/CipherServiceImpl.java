package com.hzbank.risk.newsagent.service.common.persistent.impl;

import com.hzbank.risk.newsagent.client.feign.common.CipherFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.CipherService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.MacDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Service("cipherService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CipherServiceImpl implements CipherService {

    private final CipherFeignService cipherFeignService;

    @Value("${zipkin.service.name}")
    private String localServiceName;

    private final static String SECURITY_ID = "统一密码服务平台的凭证";

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public String generateMac(MacDTO macDto) {
        return getResult(cipherFeignService.generateMac(dealParameter(macDto)));
    }

    @Override
    public boolean verifyMac(MacDTO macDto) {
        Boolean result = getResult(cipherFeignService.verifyMac(dealParameter(macDto)));
        if (Objects.isNull(result)) {
            return false;
        }
        return result;
    }

    private MacDTO dealParameter(MacDTO macDto) {
        macDto.setSubsys(localServiceName);
        macDto.setSecurityId(SECURITY_ID);
        return macDto;
    }

}
