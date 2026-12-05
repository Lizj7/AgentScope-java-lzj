package com.hzbank.risk.newsagent.schedule.xxljob;

import com.hzbank.risk.newsagent.constant.DateTimeConstant;
import com.hzbank.risk.newsagent.dto.common.PmgOdsHandOutDTO;
import com.hzbank.risk.newsagent.service.common.persistent.PmgOdsHandOutService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.joda.time.DateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @author kf0511
 * @date 2023/4/4 14:53
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
@SuppressWarnings("unused")
public class OdsHandOutXxlJob {

    private final PmgOdsHandOutService pmgOdsHandOutService;

    @XxlJob("odsHandOutSchedule")
    public void odsHandOutSchedule() {
        log.info("ods抽数开始！当前时间:[{}]", DateTime.now().toString(DateTimeConstant.DATE_TIME_PATTERN));
        XxlJobHelper.log("ods抽数开始！当前时间:[{}]", DateTime.now().toString(DateTimeConstant.DATE_TIME_PATTERN));
        List<PmgOdsHandOutDTO> handList = pmgOdsHandOutService.selectList();
        log.info("需要抽数的配置信息handList:[{}]", handList);
        ResultObject<Void> resultObject = pmgOdsHandOutService.handOut(null, handList);
        log.info("抽数结果result:[{}]", resultObject);
        if (resultObject.isFail()) {
            log.info("抽数异常[{}]", resultObject.getMessage());
            XxlJobHelper.log("抽数异常[{}]", resultObject.getMessage());
            XxlJobHelper.handleFail();
        }
        XxlJobHelper.log("抽数结束");
        XxlJobHelper.handleSuccess();
    }

}
