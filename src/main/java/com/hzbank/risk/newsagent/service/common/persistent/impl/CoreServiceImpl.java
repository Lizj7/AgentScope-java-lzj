package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.map.MapUtil;
import com.hzbank.risk.newsagent.client.feign.common.CoreFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.CoreService;
import com.hzbank.risk.newsagent.util.ResultObject;
import lombok.RequiredArgsConstructor;
import org.joda.time.DateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Objects;

/**
 * @author yf014
 */
@Service("coreService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CoreServiceImpl implements CoreService {

    private final CoreFeignService coreFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public BigDecimal queryExchgQry(String curType, String date) {
        return getResult(coreFeignService.queryExchgQry(curType, date));
    }

    @Override
    public LinkedHashMap<String, String> queryHolidayMap(String startDt, String endDt) {
        LinkedHashMap<String, String> holidayMap = getResult(coreFeignService.queryHolidayMap(startDt, endDt));
        return MapUtil.isEmpty(holidayMap) ? new LinkedHashMap<>() : holidayMap;
    }

    @Override
    public LinkedHashMap<String, String> queryHolidayMap(Date startDt, Date endDt) {
        return queryHolidayMap(
                new DateTime(startDt).toLocalDate().toString(),
                new DateTime(endDt).toLocalDate().toString()
        );
    }

    @Override
    public Integer queryHolidayCount(String startDt, String endDt) {
        Integer holiday = getResult(coreFeignService.queryHolidayCount(startDt, endDt));
        return Objects.isNull(holiday) ? 0 : holiday;
    }

    @Override
    public Integer queryHolidayCount(Date startDt, Date endDt) {
        return queryHolidayCount(
                new DateTime(startDt).toLocalDate().toString(),
                new DateTime(endDt).toLocalDate().toString()
        );
    }

    @Override
    public LinkedHashMap<String, String> queryWorkdayMap(String startDt, String endDt) {
        LinkedHashMap<String, String> workdayMap = getResult(coreFeignService.queryWorkdayMap(startDt, endDt));
        return MapUtil.isEmpty(workdayMap) ? new LinkedHashMap<>() : workdayMap;
    }

    @Override
    public LinkedHashMap<String, String> queryWorkdayMap(Date startDt, Date endDt) {
        return queryWorkdayMap(
                new DateTime(startDt).toLocalDate().toString(),
                new DateTime(endDt).toLocalDate().toString()
        );
    }

    @Override
    public Integer queryWorkdayCount(String startDt, String endDt) {
        Integer workday = getResult(coreFeignService.queryWorkdayCount(startDt, endDt));
        return Objects.isNull(workday) ? 0 : workday;
    }

    @Override
    public Integer queryWorkdayCount(Date startDt, Date endDt) {
        return queryWorkdayCount(
                new DateTime(startDt).toLocalDate().toString(),
                new DateTime(endDt).toLocalDate().toString()
        );
    }

}
