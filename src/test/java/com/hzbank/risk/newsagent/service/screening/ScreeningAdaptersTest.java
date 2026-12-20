package com.hzbank.risk.newsagent.service.screening;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasNode;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.service.common.persistent.RelaAtlasService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ScreeningAdaptersTest {

    @BeforeAll
    static void initMybatisLambdaCache() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                BsgNewsCustProfileSnapshotEntity.class);
    }

    @Test
    void localLookupPrioritizesExactCustNoThenExactNameThenShortestName() {
        var mapper = mock(BsgNewsCustProfileSnapshotMapper.class);
        var adapter = new LocalSnapshotCustomerLookupAdapter(mapper);

        assertTrue(adapter.lookupByName("   ").isEmpty());

        var longName = entity("C001", "杭州恒大房地产开发集团有限公司");
        var exactName = entity("C002", "恒大地产");
        var exactNo = entity("C003", "其他企业");
        when(mapper.selectList(any())).thenReturn(List.of(longName, exactName, exactNo));

        Optional<CustomerLookupAdapter.LookupResult> byNo = adapter.lookupByName("C003");
        assertTrue(byNo.isPresent());
        assertEquals("C003", byNo.get().custNo());

        Optional<CustomerLookupAdapter.LookupResult> byExactName = adapter.lookupByName("恒大地产");
        assertTrue(byExactName.isPresent());
        assertEquals("C002", byExactName.get().custNo());

        Optional<CustomerLookupAdapter.LookupResult> byShortest = adapter.lookupByName("恒大");
        assertTrue(byShortest.isPresent());
        assertEquals("C002", byShortest.get().custNo());
    }

    @Test
    void relationAtlasAdapterReturnsEmptyWhenFallbackEnabledAndDelegatesWhenDisabled() {
        var relaService = mock(RelaAtlasService.class);

        var fallbackAdapter = new DefaultRelationAtlasAdapter(relaService, true);
        RelaAtlasReturnObject empty = fallbackAdapter.queryRelaData("C001");
        assertTrue(empty.getNodes().isEmpty());
        assertTrue(empty.getEdges().isEmpty());
        verifyNoInteractions(relaService);

        var liveAdapter = new DefaultRelationAtlasAdapter(relaService, false);
        var expected = RelaAtlasReturnObject.builder()
                .nodes(List.of(RelaAtlasNode.builder().custNo("C002").hopDistance(1).build()))
                .edges(List.of())
                .build();
        when(relaService.queryRelaData(any())).thenReturn(expected);

        RelaAtlasReturnObject actual = liveAdapter.queryRelaData(" C001 ");
        assertEquals(expected, actual);
        ArgumentCaptor<RelaAtlasQueryRequest> captor = ArgumentCaptor.forClass(RelaAtlasQueryRequest.class);
        verify(relaService).queryRelaData(captor.capture());
        assertEquals("C001", captor.getValue().getObjId());
    }

    private static BsgNewsCustProfileSnapshotEntity entity(String custNo, String custName) {
        var e = new BsgNewsCustProfileSnapshotEntity();
        e.setCustNo(custNo);
        e.setCustName(custName);
        return e;
    }
}
