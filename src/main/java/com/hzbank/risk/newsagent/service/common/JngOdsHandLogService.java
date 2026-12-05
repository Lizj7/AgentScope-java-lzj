package com.hzbank.risk.newsagent.service.common;

import com.hzbank.risk.newsagent.entity.common.JngOdsHandLog;

import java.util.Date;
import java.util.List;

/**
 * @author kf0511
 * @date 2023/4/4 16:41
 */
@SuppressWarnings("unused")
public interface JngOdsHandLogService {

    /**
     * 查询抽数成功的日志
     *
     * @param dispatcherId dispatcherId
     * @param targetOwner  targetOwner
     * @param ttableName   ttableName
     * @param sourceOwner  sourceOwner
     * @param stableName   stableName
     * @param busiDate     busiDate
     * @return List<JngOdsHandLog>
     */
    List<JngOdsHandLog> selectList(String dispatcherId, String targetOwner, String ttableName, String sourceOwner,
                                   String stableName, Date busiDate);

    /**
     * 保存
     *
     * @param entity entity
     * @return boolean
     */
    boolean saveOne(JngOdsHandLog entity);

}
