package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.FlyWolfService;
import com.hzbank.micro.risk.auth.check.dto.outerface.FlyWolfOperDTO;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * @author yf014
 */
@Slf4j
@SuppressWarnings("unused")
public class FlyWolfUtils {

    private static FlyWolfService flyWolfService;

    private FlyWolfUtils() {
    }

    public static void setFlyWolfService(FlyWolfService flyWolfService) {
        FlyWolfUtils.flyWolfService = flyWolfService;
    }

    /**
     * 飞狼发送消息通知给个人接口
     *
     * @param receiveIds 要发送的个人的飞狼id，（多人使用“,”隔开）
     * @param content    发送内容（不能超过750个字）
     * @return 返回
     */
    public static String sendMessage(String receiveIds, String content) {
        return flyWolfService.sendMessage(receiveIds, content);
    }

    /**
     * 通过姓名/用户名模糊搜索查询飞狼人员信息
     *
     * @param operName 要查询的人员姓名
     * @return 返回
     */
    public static List<FlyWolfOperDTO> getByOperName(String operName) {
        return flyWolfService.getByOperName(operName);
    }

}
