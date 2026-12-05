package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 百度千帆AI智能搜索 - MCP 对外请求参数（精简版）
 * <p>
 * 接口：/whiteList/mcp/bdSearch/search
 * <p>
 * 对外仅暴露 {@code params.messages[].content}，其余字段（准入约定字段、productNo、role、
 * searchSource 等）均由服务端统一填充，不对外暴露。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "BdSearchMcpRequest", description = "百度千帆AI智能搜索MCP请求参数")
public class BdSearchMcpRequest {

    /**
     * 智能体会话ID（当前 agent session），用于调用留痕溯源；可空
     */
    @Schema(description = "智能体会话ID(agent session)，用于溯源；可空")
    private String sessionId;

    /**
     * 业务参数，仅包含 messages
     */
    @Schema(description = "业务参数")
    private McpParams params;

    /**
     * MCP 业务参数（仅暴露 messages）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(name = "BdSearchMcpRequest.McpParams", description = "MCP业务参数")
    public static class McpParams {

        /**
         * 搜索输入，list长度仅为1，即当前搜索query
         */
        @Schema(description = "搜索输入，list长度仅为1，即当前搜索query", requiredMode = Schema.RequiredMode.REQUIRED)
        private List<McpMessage> messages;
    }

    /**
     * MCP 搜索消息（仅暴露 content）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(name = "BdSearchMcpRequest.McpMessage", description = "MCP搜索消息")
    public static class McpMessage {

        /**
         * 搜索query，不能为空白字符
         */
        @Schema(description = "搜索query，不能为空白字符", requiredMode = Schema.RequiredMode.REQUIRED)
        private String content;
    }

}
