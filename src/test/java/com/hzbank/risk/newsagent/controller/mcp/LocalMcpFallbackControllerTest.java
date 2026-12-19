package com.hzbank.risk.newsagent.controller.mcp;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchMcpRequest;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReference;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReturnObject;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.service.common.persistent.BdSearchService;
import com.hzbank.risk.newsagent.service.common.persistent.RelaAtlasService;
import com.hzbank.risk.newsagent.service.platform.ExternalWebSearchService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.ResultObject;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** {@code platform.local-mcp-fallback} 本地兜底开关单元测试。 */
class LocalMcpFallbackControllerTest {

    @BeforeAll
    static void initMybatisLambdaCache() {
        MapperBuilderAssistant assistant =
                new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, BsgNewsCustProfileSnapshotEntity.class);
    }

    @Test
    void bdSearchUsesRemoteServiceWhenFallbackDisabled() {
        BdSearchService bdSearchService = mock(BdSearchService.class);
        ExternalWebSearchService externalWebSearchService = mock(ExternalWebSearchService.class);
        BdSearchController controller = new BdSearchController(bdSearchService, externalWebSearchService);
        ReflectionTestUtils.setField(controller, "localMcpFallback", false);
        ReflectionTestUtils.setField(controller, "actualAppName", "riskwarn");
        ReflectionTestUtils.setField(controller, "appId", "riskwarn");
        ReflectionTestUtils.setField(controller, "bizType", "1087");
        ReflectionTestUtils.setField(controller, "depart", "00190000");
        ReflectionTestUtils.setField(controller, "scene", "1087");

        BdSearchReturnObject expected = BdSearchReturnObject.builder()
                .requestId("remote-req-1")
                .references(List.of())
                .build();
        when(bdSearchService.search(any(BdSearchRequestBody.class))).thenReturn(expected);

        ResultObject<BdSearchReturnObject> result = controller.search(buildBdRequest("杭州银行 舆情"));
        assertEquals("remote-req-1", result.getResult().getRequestId());
        verify(bdSearchService).search(any(BdSearchRequestBody.class));
        verifyNoInteractions(externalWebSearchService);
    }

    @Test
    void bdSearchMapsExternalFallbackReferencesWhenEnabled() {
        BdSearchService bdSearchService = mock(BdSearchService.class);
        ExternalWebSearchService externalWebSearchService = mock(ExternalWebSearchService.class);
        BdSearchController controller = new BdSearchController(bdSearchService, externalWebSearchService);
        ReflectionTestUtils.setField(controller, "localMcpFallback", true);

        Map<String, Object> refItem = new LinkedHashMap<>();
        refItem.put("title", "某企业债券违约通报");
        refItem.put("content", "公开新闻摘要内容");
        refItem.put("url", "https://example.com/news/1");
        refItem.put("date", "2026-12-19");
        refItem.put("website", "财经网");

        Map<String, Object> fallbackResp = new LinkedHashMap<>();
        fallbackResp.put("provider", "google_news_rss");
        fallbackResp.put("degraded", true);
        fallbackResp.put("message", "已降级返回");
        fallbackResp.put("references", List.of(refItem));

        when(externalWebSearchService.searchWeb(eq("关键词一 关键词二"), eq(null), eq(8)))
                .thenReturn(fallbackResp);

        BdSearchMcpRequest.McpMessage msg1 = new BdSearchMcpRequest.McpMessage();
        msg1.setContent("关键词一");
        BdSearchMcpRequest.McpMessage msg2 = new BdSearchMcpRequest.McpMessage();
        msg2.setContent("关键词二");
        BdSearchMcpRequest.McpParams params = new BdSearchMcpRequest.McpParams();
        params.setMessages(List.of(msg1, msg2));
        BdSearchMcpRequest request = new BdSearchMcpRequest();
        request.setParams(params);

        ResultObject<BdSearchReturnObject> result = controller.search(request);
        BdSearchReturnObject body = result.getResult();
        assertNotNull(body);
        assertTrue(body.getRequestId().startsWith("local-fallback-"));
        assertEquals("已降级返回", body.getMessage());
        assertEquals(1, body.getReferences().size());
        BdSearchReference ref = body.getReferences().get(0);
        assertEquals("1", ref.getRId());
        assertEquals("某企业债券违约通报", ref.getTitle());
        assertEquals("公开新闻摘要内容", ref.getContent());
        assertEquals("https://example.com/news/1", ref.getUrl());
        assertEquals("2026-12-19", ref.getDate());
        assertEquals("财经网", ref.getWebsite());
        assertEquals("财经网", ref.getWebAnchor());
        assertEquals("web", ref.getType());
        verifyNoInteractions(bdSearchService);
    }

    @Test
    void bdSearchStillValidatesBlankMessagesWhenFallbackEnabled() {
        BdSearchService bdSearchService = mock(BdSearchService.class);
        ExternalWebSearchService externalWebSearchService = mock(ExternalWebSearchService.class);
        BdSearchController controller = new BdSearchController(bdSearchService, externalWebSearchService);
        ReflectionTestUtils.setField(controller, "localMcpFallback", true);

        assertThrows(CustomException.class, () -> controller.search(buildBdRequest("   ")));
        verifyNoInteractions(bdSearchService, externalWebSearchService);
    }

    @Test
    void localCustomerSearchRejectsBlankKeyword() {
        BsgNewsCustProfileSnapshotMapper mapper = mock(BsgNewsCustProfileSnapshotMapper.class);
        LocalCustomerSearchFallbackController controller = new LocalCustomerSearchFallbackController(mapper);

        ResultObject<Map<String, Object>> blankResp = controller.searchCust(Map.of("keyword", "   "));
        assertEquals(-1, blankResp.getErrorCode());
        assertEquals("keyword 不能为空", blankResp.getMessage());

        ResultObject<Map<String, Object>> nullResp = controller.searchCust(null);
        assertEquals(-1, nullResp.getErrorCode());
        verifyNoInteractions(mapper);
    }

    @Test
    void localCustomerSearchPrefersExactCustNoThenExactNameThenShortestName() {
        BsgNewsCustProfileSnapshotMapper mapper = mock(BsgNewsCustProfileSnapshotMapper.class);
        LocalCustomerSearchFallbackController controller = new LocalCustomerSearchFallbackController(mapper);

        BsgNewsCustProfileSnapshotEntity longRow = entity("10002", "测试银行杭州分行有限公司", "企业");
        BsgNewsCustProfileSnapshotEntity exactNoRow = entity("10001", "其他公司", "企业");
        BsgNewsCustProfileSnapshotEntity exactNameRow = entity("10003", "测试银行", "企业");
        when(mapper.selectList(any())).thenReturn(List.of(longRow, exactNoRow, exactNameRow));

        ResultObject<Map<String, Object>> byNo = controller.searchCust(Map.of("keyword", "10001"));
        assertEquals(1, byNo.getResult().get("total"));
        Map<?, ?> custByNo = (Map<?, ?>) byNo.getResult().get("customer");
        assertEquals("10001", custByNo.get("customer_no"));
        assertEquals("其他公司", custByNo.get("customer_name"));
        assertEquals("企业", custByNo.get("customer_type"));
        assertNull(custByNo.get("id_no"));
        assertNull(custByNo.get("id_type"));

        ResultObject<Map<String, Object>> byName = controller.searchCust(Map.of("keyword", "测试银行"));
        Map<?, ?> custByName = (Map<?, ?>) byName.getResult().get("customer");
        assertEquals("10003", custByName.get("customer_no"));

        when(mapper.selectList(any())).thenReturn(List.of(longRow, entity("10004", "测试银行股份", "企业")));
        ResultObject<Map<String, Object>> byShortest = controller.searchCust(Map.of("keyword", "测试"));
        Map<?, ?> custByShortest = (Map<?, ?>) byShortest.getResult().get("customer");
        assertEquals("10004", custByShortest.get("customer_no"));

        when(mapper.selectList(any())).thenReturn(List.of());
        ResultObject<Map<String, Object>> empty = controller.searchCust(Map.of("keyword", "不存在"));
        assertEquals(0, empty.getResult().get("total"));
        assertNull(empty.getResult().get("customer"));
    }

    @Test
    void localCustomerSearchFallbackControllerHasRequiredGuardAnnotations() {
        Class<?> type = LocalCustomerSearchFallbackController.class;
        Profile profile = type.getAnnotation(Profile.class);
        assertNotNull(profile);
        assertArrayEquals(new String[]{"local"}, profile.value());

        ConditionalOnProperty condProp = type.getAnnotation(ConditionalOnProperty.class);
        assertNotNull(condProp);
        assertArrayEquals(new String[]{"platform.local-mcp-fallback"}, condProp.name());
        assertEquals("true", condProp.havingValue());

        ConditionalOnMissingBean missingBean = type.getAnnotation(ConditionalOnMissingBean.class);
        assertNotNull(missingBean);
        assertArrayEquals(new String[]{"customerSearchController"}, missingBean.name());
    }

    @Test
    void relaAtlasSwitchesBetweenRemoteAndEmptyFallback() {
        RelaAtlasService relaAtlasService = mock(RelaAtlasService.class);
        RelaAtlasController controller = new RelaAtlasController(relaAtlasService);

        RelaAtlasQueryRequest req = new RelaAtlasQueryRequest();
        req.setObjId("300020011");
        req.setLevel("2");

        ReflectionTestUtils.setField(controller, "localMcpFallback", false);
        RelaAtlasReturnObject remoteResp = RelaAtlasReturnObject.builder().level(2).build();
        when(relaAtlasService.queryRelaData(req)).thenReturn(remoteResp);
        assertEquals(remoteResp, controller.queryRelaData(req).getResult());
        verify(relaAtlasService).queryRelaData(req);

        RelaAtlasService fallbackRelaService = mock(RelaAtlasService.class);
        RelaAtlasController fallbackController = new RelaAtlasController(fallbackRelaService);
        ReflectionTestUtils.setField(fallbackController, "localMcpFallback", true);

        ResultObject<RelaAtlasReturnObject> result = fallbackController.queryRelaData(req);
        RelaAtlasReturnObject empty = result.getResult();
        assertNotNull(empty);
        assertTrue(empty.getNodes().isEmpty());
        assertTrue(empty.getEdges().isEmpty());
        assertEquals(2, empty.getLevel());
        assertNotNull(empty.getDataDate());
        assertNotNull(empty.getMessage());
        verifyNoInteractions(fallbackRelaService);
    }

    @Test
    void externalWebSearchSkipsBaiduGatewayWhenLocalFallbackEnabled() {
        BdSearchService bdSearchService = mock(BdSearchService.class);
        ExternalWebSearchService service = new ExternalWebSearchService(bdSearchService);
        ReflectionTestUtils.setField(service, "bdActualAppName", "riskwarn");
        ReflectionTestUtils.setField(service, "bdAppId", "riskwarn");
        ReflectionTestUtils.setField(service, "bdBizType", "1087");
        ReflectionTestUtils.setField(service, "bdDepart", "00190000");
        ReflectionTestUtils.setField(service, "bdScene", "1087");
        ReflectionTestUtils.setField(service, "localMcpFallback", true);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = ReflectionTestUtils.invokeMethod(
                service, "searchViaBaiduQianfan", "测试", null, 5);
        assertNotNull(refs);
        assertTrue(refs.isEmpty());
        verifyNoInteractions(bdSearchService);
    }

    private BdSearchMcpRequest buildBdRequest(String content) {
        BdSearchMcpRequest.McpMessage msg = new BdSearchMcpRequest.McpMessage();
        msg.setContent(content);
        BdSearchMcpRequest.McpParams params = new BdSearchMcpRequest.McpParams();
        params.setMessages(List.of(msg));
        BdSearchMcpRequest request = new BdSearchMcpRequest();
        request.setParams(params);
        return request;
    }

    private BsgNewsCustProfileSnapshotEntity entity(String custNo, String custName, String custType) {
        BsgNewsCustProfileSnapshotEntity row = new BsgNewsCustProfileSnapshotEntity();
        row.setCustNo(custNo);
        row.setCustName(custName);
        row.setCustType(custType);
        return row;
    }
}
