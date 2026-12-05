package com.hzbank.risk.mcp;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** McpHttpAccessFilter 类型，封装当前模块的数据与行为。 */
final class McpHttpAccessFilter extends OncePerRequestFilter {

    private final McpHttpProperties properties;

    /** 创建业务对象并返回处理结果。 */
    McpHttpAccessFilter(McpHttpProperties properties) {
        this.properties = properties;
    }

    /** 处理 doFilterInternal 对应的业务逻辑。 */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String origin = request.getHeader("Origin");
        if (origin != null && !properties.getAllowedOrigins().contains(origin)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!properties.getToken().isBlank()) {
            String authorization = request.getHeader("Authorization");
            byte[] expected = ("Bearer " + properties.getToken()).getBytes(StandardCharsets.UTF_8);
            if (authorization == null
                    || !MessageDigest.isEqual(
                            expected, authorization.getBytes(StandardCharsets.UTF_8))) {
                response.setHeader("WWW-Authenticate", "Bearer");
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
