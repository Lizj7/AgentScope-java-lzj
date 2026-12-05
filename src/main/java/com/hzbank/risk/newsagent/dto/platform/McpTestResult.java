package com.hzbank.risk.newsagent.dto.platform;

import java.util.List;

/** McpTestResult 类型，封装当前模块的数据与行为。 */
public record McpTestResult(String status, String server, List<McpToolView> tools) {

    /** McpToolView 类型，封装当前模块的数据与行为。 */
    public record McpToolView(String name, String description) {}
}
