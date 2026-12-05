package com.hzbank.risk.newsagent.util;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.dto.tripartite.common.JSONResponse;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author yf014
 */
@Slf4j
public class ErrorMessageUtils {

    private static final Pattern PATTERN = Pattern.compile("\\{}");

    /**
     * 解析替换参数返回错误消息
     *
     * @param errorMessage     错误消息
     * @param errorMessageArgs 错误消息参数
     * @return String 解析后的错误消息
     */
    static String analysis(String errorMessage, Object... errorMessageArgs) {
        if (ArrayUtil.isAllEmpty(errorMessageArgs)) {
            log.error("错误消息：[{}]，错误消息参数为空", errorMessageArgs);
            return errorMessage;
        }
        Matcher matcher = PATTERN.matcher(errorMessage);
        int i = 0;
        int count = 0;
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            if (Objects.nonNull(errorMessageArgs[i])) {
                matcher.appendReplacement(sb, errorMessageArgs[i].toString());
            }
            if (i < errorMessageArgs.length - 1) {
                i++;
            }
            count++;
        }
        if (count != errorMessageArgs.length) {
            log.error("错误消息的参数个数不正确，errorMessage = [{}]，errorMessageArgs = [{}]",
                    errorMessage, Arrays.toString(errorMessageArgs));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 解析原管理系统拆分各个服务返回值
     *
     * @param forestResponse 微服务返回值
     * @param system         其它系统中文名
     * @param <T>            微服务返回值类型
     * @return 微服务返回值
     */
    public static <T> T getResultFromJsonResponse(ForestResponse<JSONResponse<T>> forestResponse, String system) {
        return getResultFromJsonResponse(getResultFromForestResponse(forestResponse, system), system);
    }

    public static <T> T getResultFromForestResponse(ForestResponse<T> forestResponse, String system) {
        if (forestResponse.isError()) {
            log.error("forest接口异常！", forestResponse.getException());
            log.error("forest接口异常返回值：{}", ForestUtils.forestResponseToString(forestResponse));
            throw new CustomException(SystemErrorCodeEnum.FOREST_ERROR);
        }
        if (Objects.isNull(forestResponse.getResult())) {
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, system);
        }
        return forestResponse.getResult();
    }

    /**
     * 解析 JSONResponse 返回值
     *
     * @param jsonResponse 返回值
     * @param system       其它系统中文名
     * @param <T>          返回值类型
     * @return 返回
     */
    private static <T> T getResultFromJsonResponse(JSONResponse<T> jsonResponse, String system) {
        if (jsonResponse.getSuccessed()) {
            return jsonResponse.getReturnObject();
        } else if (StrUtil.isNotBlank(jsonResponse.getExceptionMsg())) {
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, system, jsonResponse.getExceptionCode(),
                    jsonResponse.getExceptionMsg());
        } else if (ArrayUtil.isNotEmpty(jsonResponse.getExceptionMsgArgs())) {
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, system, jsonResponse.getExceptionCode(),
                    jsonResponse.getExceptionMsgArgs());
        } else {
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, system, jsonResponse.getExceptionCode(),
                    jsonResponse.getErrors());
        }
    }

}
