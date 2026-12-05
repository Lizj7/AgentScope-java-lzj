package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.hzbank.heagle.bean.param.HeagleOutput;
import com.hzbank.heagle.response.SysRspHead;
import com.hzbank.risk.newsagent.client.feign.common.MpssFeignService;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.service.common.persistent.MpssService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.mpss.mpev.microservice.param.MESS0001.MESS0001OutputbodyBusi;
import com.hzbank.mpss.mpev.microservice.param.MESS0001.MsgInfoInputDetail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Service("mpssService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class MpssServiceImpl implements MpssService {

    private final MpssFeignService mpssFeignService;

    private final static String MGCU_SUCCESS_CODE = "00000000000";

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public String createMsg(List<MsgInfoInputDetail> msgInfoInputDetailList) {
        // 0-PC 1-通知(杭易联) 2-短信 3-邮件 4-PAD
        // 现阶段脚手架限定只使用 1-通知(杭易联)
        List<String> pushChnlList = CollUtil.newArrayList(CommonConstant.CHAR_ONE);
        msgInfoInputDetailList.forEach(msgInfoInputDetail -> msgInfoInputDetail.setPushChnlList(pushChnlList));
        HeagleOutput heagleOutput = getResult(mpssFeignService.createMsg(msgInfoInputDetailList));
        if (Objects.isNull(heagleOutput)) {
            log.error("获取事项管理系统返回数据 HeagleOutput 失败！");
            return null;
        }
        SysRspHead sysRspHead = heagleOutput.getSysRspHead();
        if (Objects.isNull(sysRspHead)) {
            log.error("获取事项管理系统返回数据 SysRspHead 失败！");
            return null;
        }
        if (!StrUtil.equals(sysRspHead.getCode(), MGCU_SUCCESS_CODE)) {
            log.error("事项管理系统异常，错误码：{}，错误信息：{}", sysRspHead.getCode(), sysRspHead.getMessage());
            return null;
        }
        if (Objects.isNull(heagleOutput.getBodyBusi())) {
            log.error("获取事项管理系统返回数据 bodyBusi 失败！");
            return null;
        }
        MESS0001OutputbodyBusi mess0001OutputbodyBusi = JSON.parseObject(JSON.toJSONString(heagleOutput.getBodyBusi()),
                MESS0001OutputbodyBusi.class);
        log.info("获取事项管理系统返回数据，batNo：{}", mess0001OutputbodyBusi.getBatNo());
        return mess0001OutputbodyBusi.getBatNo();
    }

}
