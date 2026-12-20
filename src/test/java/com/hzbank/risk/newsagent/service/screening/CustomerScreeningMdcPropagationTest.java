package com.hzbank.risk.newsagent.service.screening;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.config.platform.ScreeningProperties;
import com.hzbank.risk.newsagent.dto.tripartite.newsupdown.NewsCustUpdownRelationItem;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobContext;
import com.hzbank.risk.newsagent.service.common.persistent.NewsCustUpdownRelationService;
import com.hzbank.risk.newsagent.service.common.persistent.RiskProfileSnapshotService;
import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.MDC;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerScreeningMdcPropagationTest {
    @Test
    void concurrentJobsKeepWorkerAndExternalCallContextsSeparate(@TempDir Path root) throws Exception {
        var barrier = new CyclicBarrier(2);
        var jobs = Executors.newFixedThreadPool(2);
        try {
            var one = jobs.submit(() -> runJob(root, "one", barrier));
            var two = jobs.submit(() -> runJob(root, "two", barrier));
            one.get(20, TimeUnit.SECONDS);
            two.get(20, TimeUnit.SECONDS);
        } finally {
            jobs.shutdownNow();
        }
    }

    private String runJob(Path root, String id, CyclicBarrier barrier) throws Exception {
        Path dir = Files.createDirectory(root.resolve(id));
        Files.writeString(dir.resolve("transmission_output.json"), """
                {"analysis_status":"完成","results":[{"formal_screening_allowed":true,
                  "affected_enterprises":[{"identification_status":"具名","name":"示例企业","impact_degree":"直接"}]}]}
                """);
        var ctx = mock(AsyncJobContext.class);
        when(ctx.taskWorkDir()).thenReturn(dir);
        when(ctx.jobId()).thenReturn(id);
        var observed = new ConcurrentHashMap<String, Map<String, String>>();
        doAnswer(call -> {
            if (Thread.currentThread().getName().startsWith("screening-worker-")) {
                observed.put("worker", MdcUtils.getCopyOfContextMap());
            }
            return null;
        }).when(ctx).reportProgress(anyString(), anyInt(), anyInt(), anyString());
        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName(anyString())).thenAnswer(call -> {
            String name = call.getArgument(0);
            if ("示例企业".equals(name)) {
                barrier.await(5, TimeUnit.SECONDS);
            }
            assertTrue(Thread.currentThread().getName().startsWith("screening-call-"));
            observed.put(name, MdcUtils.getCopyOfContextMap());
            return Optional.of(new CustomerLookupAdapter.LookupResult("C1", name));
        });
        var relations = mock(NewsCustUpdownRelationService.class);
        when(relations.queryByCustNos(anyList())).thenReturn(List.of(NewsCustUpdownRelationItem.builder()
                .custNo("C1").relatedCompanyName("关联企业").relationTypeName("供应商").build()));
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData("C1")).thenAnswer(call -> {
            assertTrue(Thread.currentThread().getName().startsWith("screening-call-"));
            observed.put("atlas", MdcUtils.getCopyOfContextMap());
            return null;
        });
        var service = new CustomerScreeningService(new ScreeningProperties(), new SandboxProperties(), lookup,
                mock(RiskProfileSnapshotService.class), relations, atlas, new ObjectMapper());
        try (var task = MdcScope.withTaskContext(null, null, id, "conv", "session-" + id, "run", id)) {
            var expected = MDC.getCopyOfContextMap();
            service.execute(ctx, null);
            for (String point : List.of("worker", "示例企业", "关联企业", "atlas")) {
                assertEquals(expected, observed.get(point), point);
            }
        }
        return id;
    }
}
