package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 搜索输入消息
 * <p>
 * 普通搜索接口无上下文功能，listChatMsgByConversationId 列表长度仅为1，即当前搜索query。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "BdSearchMessage", description = "搜索输入消息")
public class BdSearchMessage {

    /**
     * 角色设定，固定值为 user（服务端统一填充，不对外暴露）
     */
    @Schema(hidden = true)
    private String role;

    /**
     * 搜索query，不能为blank字符（空格、\n、\r、\f等）
     */
    @Schema(description = "搜索query，不能为空白字符")
    private String content;

}
