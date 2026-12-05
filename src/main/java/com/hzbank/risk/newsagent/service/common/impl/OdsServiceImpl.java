package com.hzbank.risk.newsagent.service.common.impl;

import com.hzbank.risk.newsagent.client.feign.common.OdsFeignService;
import com.hzbank.risk.newsagent.service.common.OdsService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.OdsOutputDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.RequestInfoBodyDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "odsService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class OdsServiceImpl implements OdsService {

    private final OdsFeignService odsFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public OdsOutputDTO handOut(RequestInfoBodyDTO requestInfoBodyDto) {
        return getResult(odsFeignService.handOut(requestInfoBodyDto));
    }

}
