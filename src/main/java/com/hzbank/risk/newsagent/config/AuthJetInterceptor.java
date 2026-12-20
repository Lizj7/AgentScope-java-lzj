package com.hzbank.risk.newsagent.config;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.SsoJwtModelDTO;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.TokenUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

import java.util.Base64;
import java.util.List;

/**
 * @author chenjunhao
 */
@Slf4j
@SuppressWarnings("unused")
public class AuthJetInterceptor implements AsyncHandlerInterceptor {

    private static final List<String> OPEN_API_WHITE_LIST = CollUtil.newArrayList(
            "swagger-ui", "api-docs", "favicon.ico", "doc.html", "webjars", "/actuator/health"
    );

    private static final List<String> WHITE_LIST = CollUtil.newArrayList(
            "outerface", "sso", "/mcp/", "/whiteList/mcp/", "/internal/v1/data/", "/actuator",
            "/whiteList/api/docCenter/v1/", "/whiteList/utility/docCenter/download"
    );

    private static final String ERROR = "/error";

    @Autowired
    private OperBaseInfo operBaseInfo;

    /** [LOCAL-DEV] 本地开发免 SSO 开关（仅 local profile 开启，默认关闭不影响内网） */
    @Value("${platform.local-auth-bypass:false}")
    private boolean localAuthBypass;

    /** [LOCAL-DEV] 本地开发默认操作员编号 */
    @Value("${platform.local-default-oper-no:local-dev}")
    private String localDefaultOperNo;

    /** [LOCAL-DEV] 本地开发默认机构编号 */
    @Value("${platform.local-default-node-no:000000}")
    private String localDefaultNodeNo;

    /** 在请求作用域内完成认证和操作员绑定。 */
    @Override
    public boolean preHandle(@NotNull HttpServletRequest request, @NotNull HttpServletResponse response,
                             @NotNull Object handler) {
        // 允许请求头透传至子线程
        RequestContextHolder.setRequestAttributes(RequestContextHolder.getRequestAttributes(), Boolean.TRUE);
        // 白名单URI校验
        if (whiteListUri(request)) {
            return true;
        }
        // 登入
        try {
            login(request);
        } catch (RuntimeException failure) {
            log.warn("[身份认证] 认证失败 uri={} remoteAddr={} error={}", LogSupport.summary(request.getRequestURI()),
                    request.getRemoteAddr(), LogSupport.error(failure));
            throw failure;
        }
        MdcScope.putId(MdcUtils.OPER_NO, operBaseInfo.getOperNo());
        log.debug("[身份认证] 登录成功");
        return true;
    }

    /**
     * 白名单URI校验
     *
     * @param httpServletRequest httpServletRequest
     * @return 返回
     */
    private boolean whiteListUri(HttpServletRequest httpServletRequest) {
        String uri = httpServletRequest.getRequestURI();
        log.debug("originUrl={}", LogSupport.summary(uri));
        if (StrUtil.isBlank(uri)) {
            return false;
        }
        // 校验是否为正确请求
        if (StrUtil.equals(uri, ERROR)) {
            throw new CustomException(SystemErrorCodeEnum.URL_ERROR);
        }
        // OpenAPI相关URI跳过校验
        if (OPEN_API_WHITE_LIST.stream().map(uri::contains).filter(flag -> flag).findAny().orElse(false)) {
            return true;
        }
        // 白名单URI校验
        return WHITE_LIST.stream().map(uri::contains).filter(flag -> flag).findAny().orElse(false);
    }

    /**
     * 登入
     *
     * @param httpServletRequest httpServletRequest
     */
    private void login(HttpServletRequest httpServletRequest) {
        String token = TokenUtils.getToken(httpServletRequest);
        if (StrUtil.isBlank(token)) {
            if (localAuthBypass) {
                String headerOperNo = httpServletRequest.getHeader("X-Oper-No");
                String effectiveOperNo = StrUtil.isNotBlank(headerOperNo) ? headerOperNo : localDefaultOperNo;
                operBaseInfo.setOperNo(effectiveOperNo);
                operBaseInfo.setOperName(effectiveOperNo);
                operBaseInfo.setNodeNo(localDefaultNodeNo);
                operBaseInfo.setNodeName("LOCAL");
                operBaseInfo.setToken("local-dev-token");
                return;
            }
            throw new CustomException(SystemErrorCodeEnum.USER_TOKEN_EXPIRE);
        }
        List<String> split = StrUtil.split(token, CommonConstant.POINT);
        if (split.size() <= 1) {
            throw new CustomException(SystemErrorCodeEnum.USER_TOKEN_EXPIRE);
        }
        SsoJwtModelDTO ssoJwtModelDto = JSONObject.parseObject(
                new String(Base64.getDecoder().decode(split.get(1))),
                SsoJwtModelDTO.class
        );
        operBaseInfo.setOperNo(ssoJwtModelDto.getUser_name());
        operBaseInfo.setToken(token);
    }

}
