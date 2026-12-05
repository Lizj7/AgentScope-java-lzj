package com.hzbank.risk.newsagent.controller.platform.internal;

import com.hzbank.risk.newsagent.config.platform.PlatformDataApiProperties;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** PlatformDataAccessFilter 类型，封装当前模块的数据与行为。 */
@lombok.RequiredArgsConstructor
public final class PlatformDataAccessFilter extends OncePerRequestFilter {

    private final PlatformDataApiProperties properties;

    /** 处理 doFilterInternal 对应的业务逻辑。 */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (properties.getToken().isBlank()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }
        if (request.getHeader("Origin") != null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String authorization = request.getHeader("Authorization");
        if (authorization == null
                || !MessageDigest.isEqual(
                        ("Bearer " + properties.getToken()).getBytes(StandardCharsets.UTF_8),
                        authorization.getBytes(StandardCharsets.UTF_8))) {
            response.setHeader("WWW-Authenticate", "Bearer");
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chain.doFilter(request, response);
    }
}
