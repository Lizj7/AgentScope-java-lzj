package com.hzbank.risk.newsagent.service.common.persistent.impl;

import com.hzbank.risk.newsagent.client.forest.common.RelaAtlasClient;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasEdge;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasNode;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileBatchCustInfoResult;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustomerItem;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.RiskProfileCustomerProjection;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

/** 验证宽表行业检索补充 industryAgg、批量查询排序去重以及关联图谱 BFS 确定性跳数与行内标识。 */
class RiskProfileAndRelaAtlasDeterminismTest {

    @Test
    void searchByIndustryReturnsIndustryAggAndBatchQueryReturnsSortedAndNotFound() {
        BsgNewsCustProfileSnapshotMapper mapper = Mockito.mock(BsgNewsCustProfileSnapshotMapper.class);
        RiskProfileCustomerProjection proj = new RiskProfileCustomerProjection();
        proj.setCustNo("C001");
        proj.setCustName("杭州测试建设有限公司");
        proj.setIndustryAgg("房屋建筑业；房地产业");
        when(mapper.findByIndustryKeyword("建筑")).thenReturn(List.of(proj));

        BsgNewsCustProfileSnapshotEntity e2 = new BsgNewsCustProfileSnapshotEntity();
        e2.setCustNo("C002");
        e2.setCustName("企业B");
        e2.setIndustryAgg("土木工程建筑业");
        e2.setUsedAmt(new BigDecimal("120.50"));

        BsgNewsCustProfileSnapshotEntity e1 = new BsgNewsCustProfileSnapshotEntity();
        e1.setCustNo("C001");
        e1.setCustName("企业A");
        e1.setIndustryAgg("房屋建筑业");
        e1.setUsedAmt(new BigDecimal("88.00"));

        when(mapper.batchQueryByCustNos(List.of("C001", "C002", "C999"))).thenReturn(List.of(e2, e1));

        RiskProfileSnapshotServiceImpl service = new RiskProfileSnapshotServiceImpl(mapper);

        List<RiskProfileCustomerItem> items = service.searchByIndustryKeyword(" 建筑 ");
        assertEquals(1, items.size());
        assertEquals("C001", items.get(0).getCustNo());
        assertEquals("房屋建筑业；房地产业", items.get(0).getIndustryAgg());

        RiskProfileBatchCustInfoResult batch =
                service.batchQueryCustInfoByCustNos(List.of("C002", " C001 ", "C001", "C999"));
        assertEquals(3, batch.getRequestedCount());
        assertEquals(2, batch.getFoundCount());
        assertEquals(List.of("C001", "C002"), batch.getRecords().stream().map(r -> r.getCustNo()).toList());
        assertEquals(List.of("C999"), batch.getNotFoundCustNos());
    }

    @Test
    void relaAtlasEnrichesDeterministicHopsSnapshotMembershipAndOrderRegardlessOfInputOrder() {
        RelaAtlasClient client = Mockito.mock(RelaAtlasClient.class);
        BsgNewsCustProfileSnapshotMapper mapper = Mockito.mock(BsgNewsCustProfileSnapshotMapper.class);

        BsgNewsCustProfileSnapshotEntity inBankCenter = new BsgNewsCustProfileSnapshotEntity();
        inBankCenter.setCustNo("C000");
        BsgNewsCustProfileSnapshotEntity inBankHop2 = new BsgNewsCustProfileSnapshotEntity();
        inBankHop2.setCustNo("C002");
        when(mapper.batchQueryByCustNos(anyList())).thenReturn(List.of(inBankCenter, inBankHop2));

        RelaAtlasServiceImpl service = new RelaAtlasServiceImpl(client, mapper);

        // 故意打乱节点与边的顺序，验证两次排序与跳数完全一致
        RelaAtlasReturnObject graph =
                RelaAtlasReturnObject.builder()
                        .nodes(
                                List.of(
                                        RelaAtlasNode.builder().custNo("C999").custName("孤立节点").build(),
                                        RelaAtlasNode.builder().custNo("C002").custName("二跳行内子公司").build(),
                                        RelaAtlasNode.builder().custNo("C001").custName("一跳行外母公司").build(),
                                        RelaAtlasNode.builder().custNo("C000").custName("中心出险主体").build()))
                        .edges(
                                List.of(
                                        RelaAtlasEdge.builder()
                                                .fromId("C001")
                                                .toId("C002")
                                                .edgeLabel("控股")
                                                .edgeLabelDetail("控股:60%")
                                                .build(),
                                        RelaAtlasEdge.builder()
                                                .fromId("C000")
                                                .toId("C001")
                                                .edgeLabel("控股")
                                                .edgeLabelDetail("控股:100%")
                                                .build()))
                        .build();

        service.enrichDeterministicGraphMetadata("C000", graph);

        List<RelaAtlasNode> nodes = graph.getNodes();
        assertEquals(List.of("C000", "C001", "C002", "C999"), nodes.stream().map(RelaAtlasNode::getCustNo).toList());

        assertEquals(0, nodes.get(0).getHopDistance());
        assertEquals("直接", nodes.get(0).getSuggestedConductionType());
        assertTrue(Boolean.TRUE.equals(nodes.get(0).getInRiskProfileSnapshot()));

        assertEquals(1, nodes.get(1).getHopDistance());
        assertEquals("间接", nodes.get(1).getSuggestedConductionType());
        assertFalse(Boolean.TRUE.equals(nodes.get(1).getInRiskProfileSnapshot()));
        assertEquals("控股:100%", nodes.get(1).getShortestPathSummary());

        assertEquals(2, nodes.get(2).getHopDistance());
        assertEquals("传导", nodes.get(2).getSuggestedConductionType());
        assertTrue(Boolean.TRUE.equals(nodes.get(2).getInRiskProfileSnapshot()));
        assertEquals("控股:100% -> 控股:60%", nodes.get(2).getShortestPathSummary());

        assertEquals(-1, nodes.get(3).getHopDistance());
        assertNull(nodes.get(3).getSuggestedConductionType());
    }
}
