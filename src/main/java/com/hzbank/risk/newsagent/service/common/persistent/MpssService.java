package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.mpss.mpev.microservice.param.MESS0001.MsgInfoInputDetail;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface MpssService {

    /**
     * 创建消息服务
     * <p>
     * 只开放通知(杭易联)
     *
     * @param msgInfoInputDetailList 消息实体信息
     * @return 返回批次号，其余情况出现异常
     */
    String createMsg(List<MsgInfoInputDetail> msgInfoInputDetailList);

}
