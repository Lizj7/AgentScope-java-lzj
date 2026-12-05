package com.hzbank.risk.newsagent.config.sensitive;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ResultObject;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestMethod;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Enumeration;
import java.util.List;

/**
 * 危险字符，敏感词过滤器
 *
 * @author yf014
 */
@Slf4j
public class SensitiveWordsFilter implements Filter {

    private static final char ASTERISK = '*';

    private static final String APPLICATION_JSON_UTF8_VALUE = "application/json;charset=UTF-8";

    private final List<String> dangerousCharacters;

    private final List<String> sensitiveWords;

    private final List<String> whiteList;

    private static final List<String> OPEN_API_WHITE_LIST = CollUtil.newArrayList(
            "swagger-ui", "api-docs", "favicon.ico", "doc.html", "webjars", "actuator"
    );

    public SensitiveWordsFilter(List<String> dangerousCharacters, List<String> sensitiveWords, List<String> whiteList) {
        this.dangerousCharacters = dangerousCharacters;
        this.sensitiveWords = sensitiveWords;
        this.whiteList = whiteList;
    }

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain)
            throws IOException, ServletException {
        // 未设置危险字符，敏感词，不执行当前过滤器
        if (CollUtil.isEmpty(dangerousCharacters) && CollUtil.isEmpty(sensitiveWords)) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
        }
        HttpServletRequest httpServletRequest = (HttpServletRequest) servletRequest;
        // 免校验URL，不执行当前过滤器
        if (shouldNotFilter(httpServletRequest)) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
        }
        boolean flag = true;
        SensitiveFilter filter = SensitiveFilter.getInstance(dangerousCharacters, sensitiveWords);
        if (httpServletRequest.getMethod().equals(RequestMethod.GET.name())) {
            // GET请求
            //获取前端传递的所有参数名的枚举
            Enumeration<String> enumeration = httpServletRequest.getParameterNames();
            //遍历枚举
            while (enumeration.hasMoreElements()) {
                //获取参数名
                String name = enumeration.nextElement();
                //获取参数值
                String value = httpServletRequest.getParameter(name);
                if (StrUtil.isBlank(value)) {
                    continue;
                }
                //对参数值进行敏感词处理,并重新设置到request
                String str = filter.filter(value, ASTERISK);
                if (!value.equals(str)) {
                    servletResponse.setContentType(APPLICATION_JSON_UTF8_VALUE);
                    PrintWriter out = servletResponse.getWriter();
                    out.println(JSON.toJSONString(ResultObject.fail(SystemErrorCodeEnum.SENSITIVE_WORDS_ERROR)));
                    out.flush();
                    flag = false;
                    break;
                }
                httpServletRequest.setAttribute(name, str);
            }
            if (flag) {
                filterChain.doFilter(servletRequest, servletResponse);
            }
        } else if (httpServletRequest.getMethod().equals(RequestMethod.POST.name())) {
            // POST请求
            // multipart/form-data（文件上传）请求：不能读取并重新序列化二进制流，否则
            // 会破坏 Content-Type 中的 boundary 参数及二进制内容，导致
            // "the request was rejected because no multipart boundary was found"
            String contentType = httpServletRequest.getContentType();
            if (contentType != null && contentType.toLowerCase().contains("multipart/")) {
                filterChain.doFilter(servletRequest, servletResponse);
                return;
            }
            SensitiveRequestWrapper sensitiveRequestWrapper = new SensitiveRequestWrapper(httpServletRequest);
            String body = sensitiveRequestWrapper.getBody();
            String filted = filter.filter(body, ASTERISK);
            if (!body.equals(filted)) {
                servletResponse.setContentType(APPLICATION_JSON_UTF8_VALUE);
                PrintWriter out = servletResponse.getWriter();
                out.println(JSON.toJSONString(ResultObject.fail(SystemErrorCodeEnum.SENSITIVE_WORDS_ERROR)));
                out.flush();
            } else {
                filterChain.doFilter(sensitiveRequestWrapper, servletResponse);
            }
        } else {
            filterChain.doFilter(servletRequest, servletResponse);
        }
    }

    @Override
    public void destroy() {
    }

    private boolean shouldNotFilter(HttpServletRequest httpServletRequest) {
        String uri = httpServletRequest.getRequestURI();
        log.info("危险字符，敏感词originUrl:{}", uri);
        if (StrUtil.isBlank(uri)) {
            return false;
        }
        // OpenAPI相关URI跳过校验
        if (OPEN_API_WHITE_LIST.stream().map(uri::contains).filter(flag -> flag).findAny().orElse(false)) {
            return true;
        }
        // 白名单URI校验
        return whiteList.stream().map(uri::contains).filter(flag -> flag).findAny().orElse(false);
    }

}


