package com.hzbank.risk.newsagent.service.common.persistent.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.entity.common.JngOdsHandLog;
import com.hzbank.risk.newsagent.mapper.common.JngOdsHandLogMapper;
import com.hzbank.risk.newsagent.service.common.JngOdsHandLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * @author kf0511
 * @date 2023/4/4 16:41
 */
@Slf4j
@Service("jngOdsHandLogService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class JngOdsHandLogServiceImpl extends ServiceImpl<JngOdsHandLogMapper, JngOdsHandLog> implements JngOdsHandLogService {

    private final JngOdsHandLogMapper jngOdsHandLogMapper;

    @Override
    public List<JngOdsHandLog> selectList(String dispatcherId, String targetOwner, String ttableName,
                                          String sourceOwner, String stableName, Date busiDate) {
        return jngOdsHandLogMapper.selectList(Wrappers.<JngOdsHandLog>lambdaQuery().eq(JngOdsHandLog::getDispatcherId, dispatcherId)
                .eq(JngOdsHandLog::getTargetOwner, targetOwner).eq(JngOdsHandLog::getTtableName, ttableName)
                .eq(JngOdsHandLog::getSourceOwner, sourceOwner).eq(JngOdsHandLog::getStableName, stableName)
                .eq(JngOdsHandLog::getBusiDate, busiDate).eq(JngOdsHandLog::getRegCode, CommonConstant.CHAR_ZERO));
    }

    @Override
    public boolean saveOne(JngOdsHandLog entity) {
        return jngOdsHandLogMapper.insert(entity) == 1;
    }

}
