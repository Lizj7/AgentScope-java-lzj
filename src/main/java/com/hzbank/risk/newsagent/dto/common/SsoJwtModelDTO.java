package com.hzbank.risk.newsagent.dto.common;

import lombok.Data;

import java.util.List;

/**
 * SSO结构体
 *
 * @author yf014
 */
@Data
public class SsoJwtModelDTO {

    /**
     * 创建时间
     */
    private String createTime;

    /**
     * 操作员号
     */
    private String user_name;

    /**
     * 权限范围
     * all 全局的能请求所有权限
     */
    private List<String> scope;

    /**
     * 超时时间
     * 创建时间 + 超时时间（24小时） 后的时间戳秒数
     * 注意：SSO 的 token 缓存时间为10小时，之后 token 失效，所以判断超时时间不准确
     */
    private long exp;

    /**
     * jwt的唯一标识，uuid
     */
    private String jti;

    /**
     * 登录渠道
     * PC：PC端登录
     * APP：App登录
     */
    private String login_channel;

    /**
     * SSO 记录主键，无实际意义
     */
    private String client_id;

}

