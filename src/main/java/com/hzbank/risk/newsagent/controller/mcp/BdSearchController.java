package com.hzbank.risk.newsagent.controller.mcp;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchMcpRequest;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchMessage;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchParams;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReturnObject;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.BdSearchService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 百度千帆AI智能搜索控制器
 * <p>
 * /mcp/** 路径被 AuthJetInterceptor 排除（免入站鉴权）。
 * MCP tool 只传 params.listChatMsgByConversationId[].content，准入约定字段由本 Controller 从配置统一填充。
 *
 * @author cbow
 */
@Tag(name = "百度千帆AI智能搜索", description = "BdSearchController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class BdSearchController {

    private static final DateTimeFormatter REQ_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 固定产品编号
     */
    private static final String PRODUCT_NO = "publicBdSearch";

    /**
     * 固定角色设定
     */
    private static final String ROLE_USER = "user";

    private final BdSearchService bdSearchService;

    @Value("${baidu-search.actual-app-name}")
    private String actualAppName;

    @Value("${baidu-search.app-id}")
    private String appId;

    @Value("${baidu-search.biz-type}")
    private String bizType;

    @Value("${baidu-search.depart}")
    private String depart;

    @Value("${baidu-search.scene}")
    private String scene;

    /**
     * 通过 query 全网召回相关网页
     * <p>
     * 对外仅暴露 params.listChatMsgByConversationId[].content，其余字段由服务端统一填充。
     *
     * @param mcpRequest 精简请求参数（params.listChatMsgByConversationId[].content 必传）
     * @return 产品报文
     */
    @Operation(summary = "百度千帆AI智能搜索")
    @PostMapping(value = "/whiteList/mcp/bdSearch/search")
    @McpToolInvoke
    public ResultObject<BdSearchReturnObject> search(@RequestBody BdSearchMcpRequest mcpRequest) {
        log.info("[bdSearch] search 收到请求 入参={}", mcpRequest);

        // 校验入参：listChatMsgByConversationId 不能为空，且至少一条 content 非空
        if (mcpRequest == null || mcpRequest.getParams() == null
                || CollUtil.isEmpty(mcpRequest.getParams().getMessages())) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        List<String> contents = mcpRequest.getParams().getMessages().stream()
                .map(BdSearchMcpRequest.McpMessage::getContent)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(contents)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }

        // 组装下游完整报文
        List<BdSearchMessage> messages = contents.stream()
                .map(c -> BdSearchMessage.builder().role(ROLE_USER).content(c).build())
                .collect(Collectors.toList());
        BdSearchParams params = BdSearchParams.builder().messages(messages).build();
        BdSearchRequestBody requestBody = BdSearchRequestBody.builder()
                .actualAppName(actualAppName)
                .appId(appId)
                .bizType(bizType)
                .depart(depart)
                .scene(scene)
                .params(params)
                .productNo(PRODUCT_NO)
                // 单次调用流水号：每次请求唯一，用于下游日志追踪
                .reqFlowNo(UUID.randomUUID().toString().replace("-", ""))
                // 请求时间按本次时刻填充
                .requestDate(LocalDateTime.now().format(REQ_DATE_FMT))
                // 查询人标识
                .userId("mcp-agent")
                .build();

        BdSearchReturnObject result = bdSearchService.search(requestBody);
        log.info("[bdSearch] search 返回结果 出参={}", result);

        return ResultObject.success(result);
    }

}
