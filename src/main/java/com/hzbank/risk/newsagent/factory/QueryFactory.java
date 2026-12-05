package com.hzbank.risk.newsagent.factory;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.handler.design.BaseQueryHandler;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
public class QueryFactory {

    private static final Map<String, BaseQueryHandler> MAP = MapUtil.newHashMap();

    public static BaseQueryHandler getQueryHandler(String dealType) {
        return MAP.get(dealType);
    }

    public static void register(String dealType, BaseQueryHandler baseQueryHandler) {
        if (StrUtil.isBlank(dealType)) {
            log.error("ES查询条件类型为空，无法注册！");
        }
        if (Objects.isNull(baseQueryHandler)) {
            log.error("ES查询条件类型dealType：[{}]的查询条件处理器为空，无法注册！", dealType);
        }
        if (Objects.isNull(MAP.get(dealType))) {
            MAP.put(dealType, baseQueryHandler);
        } else {
            log.error("ES查询条件类型dealType：[{}]的查询条件处理器已存在，跳过注册！", dealType);
        }
    }

}
