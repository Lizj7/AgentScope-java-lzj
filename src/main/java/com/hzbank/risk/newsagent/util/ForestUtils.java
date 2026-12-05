package com.hzbank.risk.newsagent.util;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.filter.PropertyFilter;
import com.dtflys.forest.http.ForestResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * @author kf458
 */
@Slf4j
@SuppressWarnings("unused")
public final class ForestUtils {

    private ForestUtils() {
    }

    public static <T> String forestResponseToString(ForestResponse<T> forestResponse) {
        PropertyFilter propertyFilter = (var1, var2, var3) -> !StrUtil.equals("request", var2);
        return JSON.toJSONString(forestResponse, propertyFilter);
    }

}
