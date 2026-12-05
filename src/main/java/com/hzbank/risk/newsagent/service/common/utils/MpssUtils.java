package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.MpssService;
import com.hzbank.mpss.mpev.microservice.param.MESS0001.MsgInfoInputDetail;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class MpssUtils {

    private static MpssService mpssService;

    private MpssUtils() {
    }

    public static void setMpssService(MpssService mpssService) {
        MpssUtils.mpssService = mpssService;
    }

    /**
     * 创建消息服务
     * <p>
     * 只开放通知(杭易联)
     *
     * @param msgInfoInputDetailList 消息实体信息
     * @return 返回批次号，其余情况出现异常
     */
    public static String createMsg(List<MsgInfoInputDetail> msgInfoInputDetailList) {
        return mpssService.createMsg(msgInfoInputDetailList);
    }

}
