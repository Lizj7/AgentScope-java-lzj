package com.hzbank.risk.newsagent.dto.tripartite.newsupdown;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 客户上下游关系 - 按客户号批量查询请求参数
 * <p>
 * 接口：/mcp/newsCustUpdown/queryByCustNos
 * 根据传入的客户号列表，返回 bsg_news_cust_updown_relation 表中匹配的全部记录。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "NewsCustUpdownRelationQueryRequest", description = "客户上下游关系按客户号批量查询请求参数")
public class NewsCustUpdownRelationQueryRequest {

    /**
     * 智能体会话ID（当前 agent session），用于调用留痕溯源；可空
     */
    @Schema(description = "智能体会话ID(agent session)，用于溯源；可空")
    private String sessionId;

    /**
     * 行内客户号列表（至少一个）
     */
    @Schema(description = "行内客户号列表，至少一个", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<String> custNos;
}
