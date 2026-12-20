package com.hzbank.risk.newsagent.service.screening;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.config.platform.ScreeningProperties;
import com.hzbank.risk.newsagent.dto.tripartite.newsupdown.NewsCustUpdownRelationItem;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasEdge;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasNode;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileBatchCustInfoResult;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustInfo;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustomerItem;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobContext;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobOutcome;
import com.hzbank.risk.newsagent.service.common.persistent.NewsCustUpdownRelationService;
import com.hzbank.risk.newsagent.service.common.persistent.RiskProfileSnapshotService;
import com.hzbank.risk.newsagent.service.screening.CustomerLookupAdapter.LookupResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CustomerScreeningServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void shortCircuitsWhenAnalysisStatusIsNoAnalyzableObject(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "无可分析对象",
                  "results": []
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        var snapshot = mock(RiskProfileSnapshotService.class);
        var updown = mock(NewsCustUpdownRelationService.class);
        var atlas = mock(RelationAtlasAdapter.class);
        var service = new CustomerScreeningService(
                new ScreeningProperties(), new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);

        AsyncJobOutcome outcome = service.execute(new StubContext(workDir), null);

        verifyNoInteractions(lookup, snapshot, updown, atlas);
        assertEquals("work/screening_result.json", outcome.resultFileRef());
        assertFalse(outcome.summaryJson().path("formal_screening_executed").asBoolean());
        assertTrue(outcome.summaryJson().path("skip_reason").asText().contains("无可分析对象"));
        assertEquals(0, outcome.summaryJson().path("summary").path("total_customers").asInt());
        assertEquals("0.00", outcome.summaryJson().path("summary").path("total_used_amt").decimalValue().toPlainString());

        Path resultFile = workDir.resolve("screening_result.json");
        assertTrue(Files.isRegularFile(resultFile));
        assertEquals(sha256(Files.readAllBytes(resultFile)), outcome.resultSha256());
        JsonNode diskDoc = mapper.readTree(resultFile.toFile());
        assertEquals("screening_result_v1", diskDoc.path("schema_version").asText());
        assertFalse(diskDoc.path("formal_screening_executed").asBoolean());
        assertEquals(0, diskDoc.path("records").size());
    }

    @Test
    void shortCircuitsWhenAllCardsDisallowFormalScreening(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "source_card_id": "sc-1",
                      "analysis_basis": "假设",
                      "formal_screening_allowed": false,
                      "analysis_note": "纯假设情景演练",
                      "affected_enterprises": [
                        {"identification_status": "具名", "name": "甲公司", "canonical_name": "甲有限公司", "impact_degree": "直接"}
                      ],
                      "affected_industries": [
                        {"industry": "光伏", "segment": "组件", "impact_degree": "间接"}
                      ]
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        var snapshot = mock(RiskProfileSnapshotService.class);
        var updown = mock(NewsCustUpdownRelationService.class);
        var atlas = mock(RelationAtlasAdapter.class);
        var service = new CustomerScreeningService(
                new ScreeningProperties(), new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);

        AsyncJobOutcome outcome = service.execute(new StubContext(workDir), "work/transmission_output.json");

        verifyNoInteractions(lookup, snapshot, updown, atlas);
        assertFalse(outcome.summaryJson().path("formal_screening_executed").asBoolean());
        assertTrue(outcome.summaryJson().path("skip_reason").asText().contains("纯假设情景演练"));
    }

    @Test
    void executesAllFourChannelsWithMergePriorityDowngradeSortingAndExactDecimals(@TempDir Path workDir)
            throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "source_card_id": "ev-1",
                      "source_title": "甲集团流动性承压",
                      "formal_screening_allowed": true,
                      "affected_enterprises": [
                        {
                          "identification_status": "具名",
                          "canonical_name": "甲集团全称有限公司",
                          "name": "甲集团",
                          "relation_role": "核心事件主体",
                          "impact_degree": "直接",
                          "chain": {"steps": ["债务违约", "流动性收紧", "甲集团"]}
                        },
                        {
                          "identification_status": "类型待匹配",
                          "name": null,
                          "canonical_name": null,
                          "description": "区域中小供应商",
                          "impact_degree": "间接"
                        }
                      ],
                      "affected_industries": [
                        {
                          "industry": "锂电池",
                          "segment": "正极材料",
                          "impact_degree": "间接",
                          "chain": {"steps": ["碳酸锂暴跌", "锂电池行业毛利承压"]}
                        }
                      ]
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        // 渠道A：先查 canonical_name 未命中，再回退查 name 命中 C001
        when(lookup.lookupByName("甲集团全称有限公司")).thenReturn(Optional.empty());
        when(lookup.lookupByName("甲集团")).thenReturn(Optional.of(new LookupResult("C001", "甲集团有限公司")));
        // 渠道C：无 custNo 的关联企业反查命中 C004（同企业名出现两次仅反查 1 次）
        when(lookup.lookupByName("丙精密材料有限公司")).thenReturn(Optional.of(new LookupResult("C004", "丙精密材料有限公司")));

        var snapshot = mock(RiskProfileSnapshotService.class);
        // 渠道B：两个关键词检索，C002 同时被行业和渠道C命中，C006 为宽表未命中候选（仅作通道测试）
        when(snapshot.searchByIndustryKeyword("锂电池")).thenReturn(List.of(
                RiskProfileCustomerItem.builder().custNo("C002").custName("乙电池股份").industryAgg("锂电池").build(),
                RiskProfileCustomerItem.builder().custNo("C003").custName("丁新能源").industryAgg("锂电池").build()));
        when(snapshot.searchByIndustryKeyword("正极材料")).thenReturn(List.of(
                RiskProfileCustomerItem.builder().custNo("C002").custName("乙电池股份").industryAgg("锂电池;正极材料").build()));

        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of(
                // C001(直接) 的上游供应商 C002 -> 降一跳为 间接；C002 同为 间接，渠道优先级 C > B
                NewsCustUpdownRelationItem.builder()
                        .custNo("C001").custName("甲集团有限公司")
                        .relatedCompanyCustNo("C002").relatedCompanyName("乙电池股份")
                        .relationTypeName("上游供应商").ratioTypeName("供应占比").ratioValue(new BigDecimal("35.50"))
                        .build(),
                // C001(直接) 的下游客户 无 custNo -> 反查命中 C004 -> 降一跳为 间接
                NewsCustUpdownRelationItem.builder()
                        .custNo("C001").custName("甲集团有限公司")
                        .relatedCompanyCustNo(null).relatedCompanyName("丙精密材料有限公司")
                        .relationTypeName("下游客户").ratioTypeName("销售占比").ratioValue(new BigDecimal("12.00"))
                        .build(),
                // C003(间接) 的上游供应商 同样是 丙精密材料有限公司 -> 复用缓存不重复查 Lucene，级别降为 传导（低于 C001 的 间接）
                NewsCustUpdownRelationItem.builder()
                        .custNo("C003").custName("丁新能源")
                        .relatedCompanyCustNo("").relatedCompanyName("丙精密材料有限公司")
                        .relationTypeName("上游供应商")
                        .build(),
                // 不在宽表中的客户 C999
                NewsCustUpdownRelationItem.builder()
                        .custNo("C001").custName("甲集团有限公司")
                        .relatedCompanyCustNo("C999").relatedCompanyName("行外企业")
                        .relationTypeName("下游客户")
                        .build()));

        var atlas = mock(RelationAtlasAdapter.class);
        // 默认 expandIndustryCustomersInAtlas=false，仅查 C001
        when(atlas.queryRelaData("C001")).thenReturn(RelaAtlasReturnObject.builder()
                .nodes(List.of(
                        // hop=0 中心自身跳过
                        RelaAtlasNode.builder().custNo("C001").custName("甲集团有限公司").hopDistance(0).build(),
                        // hop=-1 未连通跳过
                        RelaAtlasNode.builder().custNo("C888").custName("未连通企业").hopDistance(-1).build(),
                        // hop=1 -> 间接（命中 C002，与 B/C 合并，优先级 C > D > B）
                        RelaAtlasNode.builder().custNo("C002").custName("乙电池股份").hopDistance(1)
                                .shortestPathSummary("控股:51%").build(),
                        // hop=2 -> 传导（命中 C005）
                        RelaAtlasNode.builder().custNo("C005").custName("戊担保公司").hopDistance(2)
                                .shortestPathSummary("控股 -> 担保").build()))
                .edges(List.of(RelaAtlasEdge.builder()
                        .fromId("C001").toId("C002").edgeLabel("控股").edgeLabelDetail("控股:51%").build()))
                .build());

        // 宽表批量核验：C999 未命中；构造用于测试精确排序与 BigDecimal 汇总的数据
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenReturn(RiskProfileBatchCustInfoResult.builder()
                .requestedCount(6)
                .foundCount(5)
                .records(List.of(
                        custInfo("C001", "甲集团有限公司", new BigDecimal("100.10")),
                        custInfo("C002", "乙电池股份", new BigDecimal("200.205")),
                        custInfo("C003", "丁新能源", null),
                        custInfo("C004", "丙精密材料有限公司", new BigDecimal("200.205")),
                        custInfo("C005", "戊担保公司", new BigDecimal("500.00"))))
                .notFoundCustNos(List.of("C999"))
                .build());

        ScreeningProperties props = new ScreeningProperties();
        props.setPreviewSampleLimit(3);
        var service = new CustomerScreeningService(
                props, new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);
        StubContext ctx = new StubContext(workDir);

        AsyncJobOutcome outcome = service.execute(ctx, "work/transmission_output.json");

        // 验证渠道C反查同名企业仅查一次，且默认渠道D仅查渠道A的 C001
        verify(lookup, times(1)).lookupByName("丙精密材料有限公司");
        verify(atlas, times(1)).queryRelaData("C001");
        verify(atlas, never()).queryRelaData("C002");
        verify(atlas, never()).queryRelaData("C003");
        assertTrue(ctx.progressMessages.stream().anyMatch(m -> m.equals("channel_d_atlas:1/1:关联图谱查询 1/1")));

        // 读取落盘文件逐项核验
        Path resultFile = workDir.resolve("screening_result.json");
        assertEquals(sha256(Files.readAllBytes(resultFile)), outcome.resultSha256());
        JsonNode doc = mapper.readTree(resultFile.toFile());
        assertTrue(doc.path("formal_screening_executed").asBoolean());
        assertEquals(5, doc.path("summary").path("total_customers").asInt());
        assertEquals(1, doc.path("summary").path("direct_count").asInt());
        assertEquals(3, doc.path("summary").path("indirect_count").asInt());
        assertEquals(1, doc.path("summary").path("conduction_count").asInt());
        assertEquals(1, doc.path("summary").path("not_found_count").asInt());
        // 100.10 + 200.205 + 200.205 + 500.00 = 1000.510 -> 1000.51
        assertEquals("1000.51", doc.path("summary").path("total_used_amt").decimalValue().toPlainString());
        assertEquals(List.of("C999"), toStringList(doc.path("not_found_cust_nos")));

        // 验证确定性排序：直接(C001) -> 间接按余额降序且同余额按custNo升序且NULL在后(C002, C004, C003) -> 传导(C005)
        JsonNode records = doc.path("records");
        assertEquals(5, records.size());
        assertEquals("C001", records.get(0).path("cust_no").asText());
        assertEquals("直接", records.get(0).path("conduction_type").asText());
        assertEquals(List.of("A"), toStringList(records.get(0).path("hit_channels")));
        assertTrue(records.get(0).path("relation_desc").asText().contains("舆情直接提及企业"));
        assertTrue(records.get(0).path("conduction_path").asText().contains("债务违约"));

        // C002 同时命中 B/C/D，同为间接时 C > D > B 胜出
        assertEquals("C002", records.get(1).path("cust_no").asText());
        assertEquals("间接", records.get(1).path("conduction_type").asText());
        assertEquals(List.of("B", "C", "D"), toStringList(records.get(1).path("hit_channels")));
        assertTrue(records.get(1).path("relation_desc").asText().contains("甲集团有限公司的上游供应商"));
        assertTrue(records.get(1).path("relation_desc").asText().contains("35.5%"));

        // C004 同余额 200.205，custNo 排在 C002 之后
        assertEquals("C004", records.get(2).path("cust_no").asText());
        assertEquals("间接", records.get(2).path("conduction_type").asText());
        assertEquals(List.of("C"), toStringList(records.get(2).path("hit_channels")));

        // C003 usedAmt=null 排在间接组最后
        assertEquals("C003", records.get(3).path("cust_no").asText());
        assertEquals("间接", records.get(3).path("conduction_type").asText());
        assertTrue(records.get(3).path("used_amt").isNull());
        assertEquals("受影响行业（锂电池）", records.get(3).path("relation_desc").asText());

        // C005 传导级别
        assertEquals("C005", records.get(4).path("cust_no").asText());
        assertEquals("传导", records.get(4).path("conduction_type").asText());
        assertEquals(List.of("D"), toStringList(records.get(4).path("hit_channels")));
        assertTrue(records.get(4).path("relation_desc").asText().contains("2跳：控股 -> 担保"));

        // 验证精简摘要回执字段与 sample_records 截断为 previewSampleLimit=3
        JsonNode summary = outcome.summaryJson();
        assertEquals("work/screening_result.json", summary.path("screening_result_file_ref").asText());
        assertEquals(outcome.resultSha256(), summary.path("screening_result_sha256").asText());
        assertEquals(3, summary.path("sample_records").size());
        assertEquals("制造业", summary.at("/sample_records/0/industry_agg").asText());
        assertEquals("直接", summary.at("/tier_summary/0/conduction_type").asText());
        assertEquals("间接", summary.at("/tier_summary/1/conduction_type").asText());
        assertEquals("传导", summary.at("/tier_summary/2/conduction_type").asText());
        assertEquals(3, summary.at("/tier_summary/1/count").asInt());
        assertEquals(5, summary.at("/industry_distribution/0/count").asInt());
        assertEquals(5, summary.at("/branch_distribution/0/count").asInt());
        assertDistributionsBalance(summary);
    }

    private static void assertDistributionsBalance(JsonNode summary) {
        for (String name : List.of("tier_summary", "industry_distribution", "branch_distribution")) {
            int count = 0;
            BigDecimal amount = BigDecimal.ZERO;
            for (JsonNode group : summary.required(name)) {
                count += group.required("count").asInt();
                amount = amount.add(group.required("total_used_amt").decimalValue());
            }
            assertEquals(summary.at("/summary/total_customers").asInt(), count, name);
            assertEquals(summary.at("/summary/total_used_amt").decimalValue(), amount, name);
        }
    }

    @Test
    void ranksFullDistributionsAndCombinesTailWithoutLosingCents(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {"analysis_status":"完成","results":[{"formal_screening_allowed":true,
                  "affected_industries":[{"industry":"造纸","impact_degree":"间接"}]}]}
                """);
        List<RiskProfileCustInfo> customers = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            var info = custInfo("C" + i, "客户" + i, BigDecimal.valueOf(i).add(new BigDecimal("0.005")));
            info.setIndustryAgg("行业" + i);
            info.setNodeName("分行" + i);
            customers.add(info);
        }
        for (int i = 13; i <= 14; i++) {
            var info = custInfo("C" + i, "客户" + i, new BigDecimal("6.0025"));
            info.setIndustryAgg(" ");
            info.setNodeName(null);
            customers.add(info);
        }
        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.searchByIndustryKeyword("造纸")).thenReturn(customers.stream()
                .map(info -> RiskProfileCustomerItem.builder().custNo(info.getCustNo()).build()).toList());
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenReturn(RiskProfileBatchCustInfoResult.builder()
                .requestedCount(14).foundCount(14).records(customers).notFoundCustNos(List.of()).build());
        ScreeningProperties props = new ScreeningProperties();
        props.setExpandIndustryCustomersInUpdown(false);
        props.setExpandIndustryCustomersInAtlas(false);
        props.setPreviewSampleLimit(1);
        var service = new CustomerScreeningService(props, new SandboxProperties(), mock(CustomerLookupAdapter.class),
                snapshot, mock(NewsCustUpdownRelationService.class), mock(RelationAtlasAdapter.class), mapper);
        JsonNode summary = service.execute(new StubContext(workDir), null).summaryJson();
        assertEquals(1, summary.path("sample_records").size());
        assertEquals("未分类", summary.at("/industry_distribution/0/industry_agg").asText());
        assertEquals("未知机构", summary.at("/branch_distribution/0/node_name").asText());
        assertEquals("行业12", summary.at("/industry_distribution/1/industry_agg").asText());
        assertEquals("分行4", summary.at("/branch_distribution/9/node_name").asText());
        assertEquals("其他", summary.at("/industry_distribution/10/industry_agg").asText());
        assertEquals("其他", summary.at("/branch_distribution/10/node_name").asText());
        for (String name : List.of("industry_distribution", "branch_distribution")) {
            assertEquals(11, summary.path(name).size());
            assertEquals(3, summary.path(name).get(10).path("count").asInt());
        }
        assertDistributionsBalance(summary);
    }

    @Test
    void togglesExpandIndustryCustomersInAtlasCorrectly(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "formal_screening_allowed": true,
                      "affected_enterprises": [
                        {"identification_status": "具名", "canonical_name": "核心甲", "name": "核心甲", "impact_degree": "直接"}
                      ],
                      "affected_industries": [
                        {"industry": "纺织", "segment": null, "impact_degree": "间接"}
                      ]
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName("核心甲")).thenReturn(Optional.of(new LookupResult("A001", "核心甲")));
        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.searchByIndustryKeyword("纺织")).thenReturn(List.of(
                RiskProfileCustomerItem.builder().custNo("B001").custName("行业乙").industryAgg("纺织").build()));
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of());
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData("A001")).thenReturn(RelaAtlasReturnObject.builder().nodes(List.of()).edges(List.of()).build());
        when(atlas.queryRelaData("B001")).thenReturn(RelaAtlasReturnObject.builder()
                .nodes(List.of(RelaAtlasNode.builder()
                        .custNo("D001").custName("图谱丙").hopDistance(1).shortestPathSummary("担保").build()))
                .edges(List.of()).build());
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenAnswer(inv -> {
            List<String> ids = inv.getArgument(0);
            List<RiskProfileCustInfo> recs = ids.stream()
                    .map(id -> custInfo(id, "客户-" + id, BigDecimal.TEN)).toList();
            return RiskProfileBatchCustInfoResult.builder()
                    .requestedCount(ids.size()).foundCount(recs.size()).records(recs).notFoundCustNos(List.of()).build();
        });

        // 1. 开关关闭：不查 B001 图谱，结果不含 D001
        ScreeningProperties offProps = new ScreeningProperties();
        offProps.setExpandIndustryCustomersInAtlas(false);
        var offService = new CustomerScreeningService(
                offProps, new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);
        offService.execute(new StubContext(workDir), null);
        verify(atlas, never()).queryRelaData("B001");
        JsonNode offDoc = mapper.readTree(workDir.resolve("screening_result.json").toFile());
        assertEquals(2, offDoc.path("records").size());

        // 2. 开关开启：查 B001 图谱，D001 按中心“间接”+1跳降为“传导”
        ScreeningProperties onProps = new ScreeningProperties();
        onProps.setExpandIndustryCustomersInAtlas(true);
        var onService = new CustomerScreeningService(
                onProps, new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);
        onService.execute(new StubContext(workDir), null);
        verify(atlas, times(1)).queryRelaData("B001");
        JsonNode onDoc = mapper.readTree(workDir.resolve("screening_result.json").toFile());
        assertEquals(3, onDoc.path("records").size());
        JsonNode d001 = findRecord(onDoc.path("records"), "D001");
        assertNotNull(d001);
        assertEquals("传导", d001.path("conduction_type").asText());
        assertEquals(List.of("D"), toStringList(d001.path("hit_channels")));
    }

    @Test
    void enforcesPerTaskConcurrencyCapOfThreeOnAtlasCalls(@TempDir Path workDir) throws Exception {
        StringBuilder enterprises = new StringBuilder();
        for (int i = 1; i <= 9; i++) {
            if (i > 1) {
                enterprises.append(",");
            }
            enterprises.append(String.format(
                    "{\"identification_status\":\"具名\",\"canonical_name\":\"企业%d\",\"name\":\"企业%d\",\"impact_degree\":\"直接\"}",
                    i, i));
        }
        Files.writeString(workDir.resolve("transmission_output.json"),
                "{\"analysis_status\":\"完成\",\"results\":[{\"formal_screening_allowed\":true,\"affected_enterprises\":["
                        + enterprises + "],\"affected_industries\":[]}]}",
                StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName(anyString())).thenAnswer(inv -> {
            String kw = inv.getArgument(0);
            String id = "C" + kw.replace("企业", "");
            return Optional.of(new LookupResult(id, kw));
        });
        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenAnswer(inv -> {
            List<String> ids = inv.getArgument(0);
            return RiskProfileBatchCustInfoResult.builder()
                    .requestedCount(ids.size()).foundCount(0).records(List.of()).notFoundCustNos(ids).build();
        });
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of());

        AtomicInteger inFlight = new AtomicInteger(0);
        AtomicInteger maxObserved = new AtomicInteger(0);
        CountDownLatch reachedThree = new CountDownLatch(3);
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData(anyString())).thenAnswer(inv -> {
            int current = inFlight.incrementAndGet();
            maxObserved.accumulateAndGet(current, Math::max);
            reachedThree.countDown();
            try {
                // 短暂等待让并发槽位充分打满，验证上限绝不超过 3
                reachedThree.await(300, TimeUnit.MILLISECONDS);
                Thread.sleep(60);
            } finally {
                inFlight.decrementAndGet();
            }
            return RelaAtlasReturnObject.builder().nodes(List.of()).edges(List.of()).build();
        });

        ScreeningProperties props = new ScreeningProperties();
        props.setPerTaskConcurrency(3);
        var service = new CustomerScreeningService(
                props, new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);

        service.execute(new StubContext(workDir), null);

        assertEquals(3, maxObserved.get(), "同时在途关联图谱请求数应精确受限于并发度 3");
    }

    @Test
    void toleratesSingleCustomerTimeoutAndExceptionAndRecordsWarnings(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "formal_screening_allowed": true,
                      "affected_enterprises": [
                        {"identification_status": "具名", "canonical_name": "正常企业", "name": "正常企业", "impact_degree": "直接"},
                        {"identification_status": "具名", "canonical_name": "超时企业", "name": "超时企业", "impact_degree": "直接"},
                        {"identification_status": "具名", "canonical_name": "报错企业", "name": "报错企业", "impact_degree": "直接"}
                      ],
                      "affected_industries": []
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName("正常企业")).thenReturn(Optional.of(new LookupResult("C001", "正常企业")));
        when(lookup.lookupByName("超时企业")).thenAnswer(inv -> {
            Thread.sleep(2_000);
            return Optional.of(new LookupResult("C_SLOW", "超时企业"));
        });
        when(lookup.lookupByName("报错企业")).thenThrow(new IllegalStateException("lucene down"));

        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.batchQueryCustInfoByCustNos(List.of("C001"))).thenReturn(
                RiskProfileBatchCustInfoResult.builder()
                        .requestedCount(1).foundCount(1)
                        .records(List.of(custInfo("C001", "正常企业", new BigDecimal("88.00"))))
                        .notFoundCustNos(List.of())
                        .build());
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of());
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData("C001")).thenThrow(new RuntimeException("atlas timeout"));

        ScreeningProperties props = new ScreeningProperties();
        props.setSingleCallTimeoutMs(120L);
        var service = new CustomerScreeningService(
                props, new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);

        AsyncJobOutcome outcome = service.execute(new StubContext(workDir), null);

        JsonNode doc = mapper.readTree(workDir.resolve("screening_result.json").toFile());
        assertEquals(1, doc.path("records").size());
        assertEquals("C001", doc.path("records").get(0).path("cust_no").asText());
        List<String> warnings = toStringList(doc.path("warnings"));
        assertTrue(warnings.size() >= 3, "超时和异常均应记录到 warnings[]：" + warnings);
        assertTrue(warnings.stream().anyMatch(w -> w.contains("超时企业") && w.contains("超时")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("报错企业") && w.contains("失败")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("C001") && w.contains("关联图谱")));
        assertNotNull(outcome.resultSha256());
    }

    @Test
    void abortsPromptlyWhenCancelledMidFlightWithoutWritingResult(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "formal_screening_allowed": true,
                      "affected_enterprises": [
                        {"identification_status": "具名", "canonical_name": "企业1", "name": "企业1", "impact_degree": "直接"},
                        {"identification_status": "具名", "canonical_name": "企业2", "name": "企业2", "impact_degree": "直接"}
                      ],
                      "affected_industries": []
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName("企业1")).thenReturn(Optional.of(new LookupResult("C001", "企业1")));
        when(lookup.lookupByName("企业2")).thenReturn(Optional.of(new LookupResult("C002", "企业2")));
        var snapshot = mock(RiskProfileSnapshotService.class);
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of());

        StubContext ctx = new StubContext(workDir);
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData(anyString())).thenAnswer(inv -> {
            ctx.cancelled.set(true);
            // 触发超过节流窗口的等待，验证跨副本取消状态被感知并中止后续客户
            Thread.sleep(650);
            return RelaAtlasReturnObject.builder().nodes(List.of()).edges(List.of()).build();
        });

        ScreeningProperties props = new ScreeningProperties();
        props.setPerTaskConcurrency(1);
        var service = new CustomerScreeningService(
                props, new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);

        assertThrows(CancellationException.class, () -> service.execute(ctx, null));
        verify(atlas, times(1)).queryRelaData(anyString());
        verify(snapshot, never()).batchQueryCustInfoByCustNos(anyList());
        assertFalse(Files.exists(workDir.resolve("screening_result.json")));
    }

    @Test
    void throttlesDbCancellationPollingAndToleratesProgressExceptions(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "formal_screening_allowed": true,
                      "affected_enterprises": [
                        {"identification_status": "具名", "canonical_name": "慢企1", "name": "慢企1", "impact_degree": "直接"},
                        {"identification_status": "具名", "canonical_name": "慢企2", "name": "慢企2", "impact_degree": "直接"},
                        {"identification_status": "具名", "canonical_name": "慢企3", "name": "慢企3", "impact_degree": "直接"}
                      ],
                      "affected_industries": []
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName(anyString())).thenAnswer(inv -> {
            String kw = inv.getArgument(0);
            return Optional.of(new LookupResult("C" + kw.replace("慢企", ""), kw));
        });
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of());
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData(anyString())).thenAnswer(inv -> {
            Thread.sleep(450);
            return RelaAtlasReturnObject.builder().nodes(List.of()).edges(List.of()).build();
        });
        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenReturn(RiskProfileBatchCustInfoResult.builder()
                .requestedCount(3).foundCount(3)
                .records(List.of(
                        custInfo("C1", "慢企1", BigDecimal.TEN),
                        custInfo("C2", "慢企2", BigDecimal.TEN),
                        custInfo("C3", "慢企3", BigDecimal.TEN)))
                .notFoundCustNos(List.of()).build());

        AtomicInteger cancelPollCount = new AtomicInteger(0);
        List<Integer> observedAtlasDone = new CopyOnWriteArrayList<>();
        AsyncJobContext flakyProgressCtx = new AsyncJobContext() {
            @Override
            public String jobId() {
                return "ajob-throttle";
            }

            @Override
            public String sessionId() {
                return "sess-throttle";
            }

            @Override
            public String runId() {
                return "run-throttle";
            }

            @Override
            public Path taskWorkDir() {
                return workDir;
            }

            @Override
            public void reportProgress(String step, int completed, int total, String message) {
                if ("channel_d_atlas".equals(step)) {
                    observedAtlasDone.add(completed);
                }
                if (completed == 1) {
                    throw new RuntimeException("transient progress db error");
                }
            }

            @Override
            public boolean isCancelled() {
                cancelPollCount.incrementAndGet();
                return false;
            }
        };

        var service = new CustomerScreeningService(
                new ScreeningProperties(), new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);
        AsyncJobOutcome outcome = service.execute(flakyProgressCtx, null);

        assertNotNull(outcome.resultSha256());
        assertEquals(List.of(1, 2, 3), observedAtlasDone, "并发进度回报应严格单调递增不倒挂");
        assertTrue(cancelPollCount.get() <= 3,
                "450ms 3 并发等待期间取消检查应受 600ms 节流控制，实际调用次数=" + cancelPollCount.get());
    }

    @Test
    void respectsExpandIndustryInUpdownAndReverseLookupDisabledSwitches(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "formal_screening_allowed": true,
                      "affected_enterprises": [
                        {"identification_status": "具名", "canonical_name": "核心甲", "name": "核心甲", "impact_degree": "直接"}
                      ],
                      "affected_industries": [
                        {"industry": "造纸", "segment": null, "impact_degree": "间接"}
                      ]
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName("核心甲")).thenReturn(Optional.of(new LookupResult("A001", "核心甲")));
        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.searchByIndustryKeyword("造纸")).thenReturn(List.of(
                RiskProfileCustomerItem.builder().custNo("B001").custName("行业乙").industryAgg("造纸").build()));
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenAnswer(inv -> {
            List<String> ids = inv.getArgument(0);
            List<RiskProfileCustInfo> recs = ids.stream()
                    .map(id -> custInfo(id, "客户-" + id, BigDecimal.ONE)).toList();
            return RiskProfileBatchCustInfoResult.builder()
                    .requestedCount(ids.size()).foundCount(recs.size()).records(recs).notFoundCustNos(List.of())
                    .build();
        });
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of(
                NewsCustUpdownRelationItem.builder()
                        .custNo("A001").custName("核心甲")
                        .relatedCompanyCustNo(null).relatedCompanyName("无号关联方有限公司")
                        .relationTypeName("下游客户").build()));
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData("A001")).thenReturn(RelaAtlasReturnObject.builder()
                .nodes(List.of()).edges(List.of()).build());

        ScreeningProperties props = new ScreeningProperties();
        props.setExpandIndustryCustomersInUpdown(false);
        props.setEnableUpdownNameReverseLookup(false);
        var service = new CustomerScreeningService(
                props, new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);

        service.execute(new StubContext(workDir), null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> updownSeedsCaptor = ArgumentCaptor.forClass(List.class);
        verify(updown, times(1)).queryByCustNos(updownSeedsCaptor.capture());
        assertEquals(List.of("A001"), updownSeedsCaptor.getValue(), "关闭开关后渠道B客户不应进入渠道C上下游拓展");
        verify(lookup, never()).lookupByName("无号关联方有限公司");
    }

    @Test
    void chunksChannelCUpdownQueriesBy200Seeds(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "formal_screening_allowed": true,
                      "affected_enterprises": [],
                      "affected_industries": [
                        {"industry": "大宗商品", "segment": null, "impact_degree": "间接"}
                      ]
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        List<RiskProfileCustomerItem> industryHits = new ArrayList<>();
        for (int i = 1; i <= 250; i++) {
            industryHits.add(RiskProfileCustomerItem.builder()
                    .custNo(String.format("C%04d", i)).custName("客户" + i).industryAgg("大宗商品").build());
        }
        var lookup = mock(CustomerLookupAdapter.class);
        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.searchByIndustryKeyword("大宗商品")).thenReturn(industryHits);
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenReturn(
                RiskProfileBatchCustInfoResult.builder()
                        .requestedCount(250).foundCount(0).records(List.of()).notFoundCustNos(List.of()).build());
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of());
        var atlas = mock(RelationAtlasAdapter.class);

        var service = new CustomerScreeningService(
                new ScreeningProperties(), new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);
        service.execute(new StubContext(workDir), null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(updown, times(2)).queryByCustNos(captor.capture());
        assertEquals(200, captor.getAllValues().get(0).size());
        assertEquals(50, captor.getAllValues().get(1).size());
    }

    private static RiskProfileCustInfo custInfo(String custNo, String custName, BigDecimal usedAmt) {
        return RiskProfileCustInfo.builder()
                .custNo(custNo)
                .custName(custName)
                .industryAgg("制造业")
                .nodeName("杭州分行")
                .teamName("公司一组")
                .busiType("流动资金贷款")
                .usedAmt(usedAmt)
                .bizLine("公司金融")
                .guarMode("保证")
                .build();
    }

    private static JsonNode findRecord(JsonNode records, String custNo) {
        for (JsonNode node : records) {
            if (custNo.equals(node.path("cust_no").asText())) {
                return node;
            }
        }
        return null;
    }

    private static List<String> toStringList(JsonNode arrayNode) {
        List<String> list = new ArrayList<>();
        for (JsonNode n : arrayNode) {
            list.add(n.asText());
        }
        return list;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static final class StubContext implements AsyncJobContext {
        private final Path workDir;
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private final List<String> progressMessages = new CopyOnWriteArrayList<>();

        private StubContext(Path workDir) {
            this.workDir = workDir;
        }

        @Override
        public String jobId() {
            return "ajob-test";
        }

        @Override
        public String sessionId() {
            return "sess-test";
        }

        @Override
        public String runId() {
            return "run-test";
        }

        @Override
        public Path taskWorkDir() {
            return workDir;
        }

        @Override
        public void reportProgress(String step, int completed, int total, String message) {
            progressMessages.add(step + ":" + completed + "/" + total + ":" + message);
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }
    }
}
