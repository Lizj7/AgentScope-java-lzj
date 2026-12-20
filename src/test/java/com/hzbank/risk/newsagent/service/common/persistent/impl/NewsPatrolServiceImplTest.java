package com.hzbank.risk.newsagent.service.common.persistent.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolCustomerItem;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolReportCreateRequest;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolCustomersMapper;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NewsPatrolServiceImplTest {

    @Test
    void savesOptionalFieldsAndTruncatesByUnicodeCodePoint() {
        var customers = mock(BsgNewsPatrolCustomersMapper.class);
        var snapshots = mock(BsgNewsCustProfileSnapshotMapper.class);
        var service = new NewsPatrolServiceImpl(mock(BsgNewsPatrolReportMapper.class), customers, snapshots, null, null);
        var items = List.of(
                new NewsPatrolCustomerItem("C1", "直接"),
                new NewsPatrolCustomerItem("C2", "间接", " 供应商 ", " 甲 → 乙 "),
                new NewsPatrolCustomerItem("C3", "传导", "  ", "\n"),
                new NewsPatrolCustomerItem("C4", "传导", "  " + "关".repeat(254) + "𠮷余", "链".repeat(999) + "𠮷余"));
        when(snapshots.batchQueryByCustNos(anyList())).thenReturn(items.stream().map(item -> {
            var snapshot = new BsgNewsCustProfileSnapshotEntity();
            snapshot.setCustNo(item.getCustomerCode());
            return snapshot;
        }).toList());
        service.saveData(NewsPatrolReportCreateRequest.builder()
                .warningDate(LocalDate.of(2026, 12, 20)).customers(items).build());

        ArgumentCaptor<List<BsgNewsPatrolCustomersEntity>> batch = ArgumentCaptor.captor();
        verify(customers).batchInsert(batch.capture());
        var rows = batch.getValue();
        assertEquals(4, rows.size());
        assertNull(rows.get(0).getRelationDesc());
        assertNull(rows.get(0).getConductionPath());
        assertEquals("供应商", rows.get(1).getRelationDesc());
        assertEquals("甲 → 乙", rows.get(1).getConductionPath());
        assertNull(rows.get(2).getRelationDesc());
        assertNull(rows.get(2).getConductionPath());
        assertEquals("关".repeat(254) + "𠮷", rows.get(3).getRelationDesc());
        assertEquals("链".repeat(999) + "𠮷", rows.get(3).getConductionPath());
    }

    @Test
    void mapsBothColumnsForBatchInsertAndEntityQueries() throws Exception {
        String resource = "mapper/platform/BsgNewsPatrolCustomersMapper.xml";
        String namespace = BsgNewsPatrolCustomersMapper.class.getName();
        var config = new MybatisConfiguration();
        try (var stream = Resources.getResourceAsStream(resource)) {
            new MybatisXMLMapperBuilder(stream, config, resource, config.getSqlFragments()).parse();
        }
        var sql = config.getMappedStatement(namespace + ".batchInsert")
                .getBoundSql(Map.of("list", List.of(new BsgNewsPatrolCustomersEntity())));
        assertTrue(sql.getSql().contains("relation_desc, conduction_path"));
        var columns = Set.of("RELATION_DESC", "CONDUCTION_PATH");
        // MyBatis-Plus 3.5.6 的 selectPage 是委托给 selectList 的接口默认方法。
        var result = config.getMappedStatement(namespace + ".selectList").getResultMaps().get(0);
        assertTrue(result.getMappedColumns().containsAll(columns));
    }
}
