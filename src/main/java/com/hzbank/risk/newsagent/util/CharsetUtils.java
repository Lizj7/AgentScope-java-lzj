package com.hzbank.risk.newsagent.util;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class CharsetUtils {

    /**
     * 把参数按照UTF_8格式进行两次转码
     * 第一次转码会出现特殊字符，需要第二次把特殊字符也转码
     *
     * @param s 参数
     * @return 返回
     */
    public static String encode(String s) {
        return URLEncoder.encode(URLEncoder.encode(s, StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    /**
     * 把参数按照UTF_8格式进行两次解码
     *
     * @param s 参数
     * @return 返回
     */
    public static String decode(String s) {
        return URLDecoder.decode(URLDecoder.decode(s, StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

}
