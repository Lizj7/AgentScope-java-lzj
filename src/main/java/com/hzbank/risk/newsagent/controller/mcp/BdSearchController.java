package com.hzbank.risk.newsagent.controller.mcp;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchMcpRequest;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchMessage;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchParams;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReference;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReturnObject;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.BdSearchService;
import com.hzbank.risk.newsagent.service.platform.ExternalWebSearchService;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

    private final ExternalWebSearchService externalWebSearchService;

    @Value("${platform.local-mcp-fallback:false}")
    private boolean localMcpFallback;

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

        if (localMcpFallback) {
            return ResultObject.success(searchViaLocalFallback(contents));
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

    /**
     * 本地开发兜底：复用 {@link ExternalWebSearchService} 执行公开检索并映射为百度千帆返回结构。
     *
     * @param contents 非空检索词列表
     * @return 兼容 {@link BdSearchReturnObject} 的检索结果
     */
    private BdSearchReturnObject searchViaLocalFallback(List<String> contents) {
        String query = String.join(" ", contents);
        Map<String, Object> fallback = externalWebSearchService.searchWeb(query, null, 8);
        List<BdSearchReference> refs = toBdSearchReferences(fallback.get("references"));
        boolean degraded = Boolean.TRUE.equals(fallback.get("degraded"));
        String message = degraded && fallback.get("message") != null
                ? String.valueOf(fallback.get("message"))
                : null;
        log.info(
                "[bdSearch] local-mcp-fallback 返回 provider={}, degraded={}, refs={}",
                fallback.get("provider"),
                degraded,
                refs.size());
        return BdSearchReturnObject.builder()
                .references(refs)
                .requestId("local-fallback-" + UUID.randomUUID().toString().replace("-", ""))
                .message(message)
                .build();
    }

    /**
     * 将 {@link ExternalWebSearchService} 返回的引用列表转换为 {@link BdSearchReference} 列表。
     *
     * @param rawReferences 原始引用对象
     * @return 转换后的引用列表
     */
    private List<BdSearchReference> toBdSearchReferences(Object rawReferences) {
        if (!(rawReferences instanceof List<?> items) || items.isEmpty()) {
            return List.of();
        }
        List<BdSearchReference> refs = new ArrayList<>(items.size());
        int index = 1;
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            String website = textOrNull(map.get("website"));
            refs.add(
                    BdSearchReference.builder()
                            .rId(String.valueOf(index++))
                            .title(textOrNull(map.get("title")))
                            .content(textOrNull(map.get("content")))
                            .url(textOrNull(map.get("url")))
                            .date(textOrNull(map.get("date")))
                            .website(website)
                            .webAnchor(website)
                            .type("web")
                            .build());
        }
        return refs;
    }

    /**
     * 将对象安全转换为字符串，null 返回 null。
     *
     * @param value 待转换对象
     * @return 字符串值或 null
     */
    private String textOrNull(Object value) {
        return value == null ? null : String.valueOf(value);
    }

}
