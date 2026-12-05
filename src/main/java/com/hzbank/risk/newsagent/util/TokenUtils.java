package com.hzbank.risk.newsagent.util;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;

/**
 * 获取 token 工具类
 *
 * @author yf014
 */
@Slf4j
@SuppressWarnings("unused")
public class TokenUtils {

    /**
     * header过滤签名
     */
    private static final String JWT_HEADER = "Token";

    /**
     * COOKIE过滤签名
     */
    private static final String COOKIE_HEADER = "token";

    /**
     * 获取 token
     *
     * @return 返回
     */
    public static String getToken(HttpServletRequest httpServletRequest) {
        try {
            String token = httpServletRequest.getHeader(JWT_HEADER);
            if (StrUtil.isNotBlank(token)) {
                return token;
            }
            Cookie[] requestCookies = httpServletRequest.getCookies();
            if (ArrayUtil.isEmpty(requestCookies)) {
                return null;
            }
            return Arrays.stream(requestCookies)
                    .map(Cookie::getName)
                    .filter(name -> StrUtil.equals(COOKIE_HEADER, name))
                    .findAny()
                    .orElse(null);
        } catch (Exception e) {
            log.error("从HttpServletRequest中获取token异常", e);
            return null;
        }
    }

}
